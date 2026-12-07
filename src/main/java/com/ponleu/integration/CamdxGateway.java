package com.ponleu.integration;

import com.ponleu.source.SourceSystem;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriBuilder;

@Component
public class CamdxGateway {

    public static final String TRANSACTION_HEADER = "X-Transaction-Id";
    public static final String CLIENT_HEADER = "X-Road-Client";
    public static final String API_KEY_HEADER = "X-Camdx-Api-Key";

    private final RestClient restClient;
    private final ExchangeLogWriter exchangeLogs;
    private final Validator validator;

    public CamdxGateway(RestClient.Builder builder, CamdxProperties properties, ExchangeLogWriter exchangeLogs, Validator validator) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        this.restClient = builder
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .defaultHeader(CLIENT_HEADER, properties.clientId())
                .defaultHeader(API_KEY_HEADER, properties.apiKey())
                .build();
        this.exchangeLogs = exchangeLogs;
        this.validator = validator;
    }

    public <T> Received<T> get(SourceSystem source, Long eventId, String service, Function<UriBuilder, URI> uri,
                               Class<T> type, ToIntFunction<T> recordCount) {
        String fallbackCorrelation = "PONLEU-" + UUID.randomUUID();
        long started = System.nanoTime();
        try {
            ResponseEntity<T> response = restClient.get().uri(uri).retrieve().toEntity(type);
            String transactionId = transactionId(response.getHeaders()).orElse(fallbackCorrelation);
            T body = response.getBody();
            if (body == null) {
                throw rejected(source, eventId, service, transactionId, started, response.getStatusCode().value(), "Empty response body");
            }
            Set<ConstraintViolation<T>> violations = validator.validate(body);
            if (!violations.isEmpty()) {
                String detail = violations.stream()
                        .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                        .sorted()
                        .collect(Collectors.joining(", "));
                throw rejected(source, eventId, service, transactionId, started, response.getStatusCode().value(), "Invalid payload: " + detail);
            }
            log(source, eventId, service, transactionId, started, response.getStatusCode().value(), ExchangeStatus.SUCCESS, recordCount.applyAsInt(body), null);
            return new Received<>(transactionId, body);
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            ExchangeStatus outcome = status == 401 || status == 403 ? ExchangeStatus.UNAUTHORIZED
                    : exception.getStatusCode().is4xxClientError() ? ExchangeStatus.CLIENT_ERROR : ExchangeStatus.SERVER_ERROR;
            String transactionId = Optional.ofNullable(exception.getResponseHeaders()).flatMap(CamdxGateway::transactionId).orElse(fallbackCorrelation);
            String message = service + " responded with HTTP " + status;
            log(source, eventId, service, transactionId, started, status, outcome, null, message);
            throw new CamdxException(message, exception);
        } catch (ResourceAccessException exception) {
            ExchangeStatus outcome = isTimeout(exception) ? ExchangeStatus.TIMEOUT : ExchangeStatus.UNREACHABLE;
            String message = service + " " + outcome.name().toLowerCase() + ": " + exception.getMessage();
            log(source, eventId, service, fallbackCorrelation, started, null, outcome, null, message);
            throw new CamdxException(message, exception);
        } catch (RestClientException exception) {
            throw rejected(source, eventId, service, fallbackCorrelation, started, null, "Unreadable response: " + exception.getMessage());
        }
    }

    private CamdxException rejected(SourceSystem source, Long eventId, String service, String transactionId, long started,
                                    Integer httpStatus, String reason) {
        String message = service + " rejected: " + reason;
        log(source, eventId, service, transactionId, started, httpStatus, ExchangeStatus.REJECTED, null, message);
        return new CamdxException(message);
    }

    private void log(SourceSystem source, Long eventId, String service, String correlationId, long started, Integer httpStatus,
                     ExchangeStatus status, Integer recordCount, String error) {
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;
        exchangeLogs.write(new ExchangeLog(source.getId(), eventId, correlationId, ExchangeDirection.OUTBOUND, service,
                httpStatus, elapsedMs, status, recordCount, error));
    }

    private static Optional<String> transactionId(HttpHeaders headers) {
        return Optional.ofNullable(headers.getFirst(TRANSACTION_HEADER)).filter(value -> !value.isBlank());
    }

    private static boolean isTimeout(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof HttpTimeoutException || cause instanceof SocketTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
