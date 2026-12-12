package com.ponleu.service;

import com.ponleu.config.CamdxProperties;
import com.ponleu.enums.SourceCode;
import java.net.URI;
import java.net.http.HttpClient;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class CamdxOutboundClient {

    public static final String CLIENT_HEADER = "X-Camdx-Client";
    public static final String API_KEY_HEADER = "X-Api-Key";

    private final CamdxProperties.Outbound outbound;
    private final RestClient http;

    public CamdxOutboundClient(CamdxProperties properties) {
        this.outbound = properties.outbound();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(outbound.connectTimeout()).build());
        requestFactory.setReadTimeout(outbound.readTimeout());
        this.http = RestClient.builder().requestFactory(requestFactory).build();
    }

    public boolean enabled() {
        return outbound.enabled();
    }

    public String send(SourceCode target, byte[] body) {
        if (!outbound.enabled()) {
            throw new IllegalStateException("Sending to ministries is turned off: CAMDX_BASE_URL is not set");
        }
        String path = target == SourceCode.MLVT ? outbound.mlvtPath() : outbound.idpoorPath();
        URI uri = UriComponentsBuilder.fromUriString(outbound.baseUrl().strip()).path(path).build().toUri();
        String response = http.post()
                .uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .header(CLIENT_HEADER, outbound.clientId())
                .header(API_KEY_HEADER, outbound.apiKey())
                .body(body)
                .retrieve()
                .body(String.class);
        return response == null ? "" : response;
    }
}
