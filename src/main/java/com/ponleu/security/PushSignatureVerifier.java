package com.ponleu.security;

import com.ponleu.config.CamdxProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class PushSignatureVerifier {

    public static final String CLIENT_HEADER = "X-Camdx-Client";
    public static final String TIMESTAMP_HEADER = "X-Camdx-Timestamp";
    public static final String SIGNATURE_HEADER = "X-Camdx-Signature";

    private static final String SIGNATURE_PREFIX = "sha256=";
    private static final String ALGORITHM = "HmacSHA256";

    private final Map<String, CamdxProperties.Client> clients;
    private final Duration maxClockSkew;
    private final Clock clock;

    public PushSignatureVerifier(CamdxProperties properties, Clock clock) {
        this.clients = properties.clients().stream().collect(Collectors.toUnmodifiableMap(CamdxProperties.Client::clientId, Function.identity()));
        this.maxClockSkew = properties.pushMaxClockSkew();
        this.clock = clock;
    }

    public Optional<CamdxProperties.Client> client(String clientId) {
        return clientId == null ? Optional.empty() : Optional.ofNullable(clients.get(clientId));
    }

    public boolean verify(CamdxProperties.Client client, String timestamp, String signature, byte[] body) {
        if (timestamp == null || signature == null || !signature.startsWith(SIGNATURE_PREFIX)) {
            return false;
        }
        try {
            Instant signedAt = Instant.ofEpochSecond(Long.parseLong(timestamp));
            if (Duration.between(signedAt, clock.instant()).abs().compareTo(maxClockSkew) > 0) {
                return false;
            }
            byte[] provided = HexFormat.of().parseHex(signature.substring(SIGNATURE_PREFIX.length()));
            return MessageDigest.isEqual(sign(client.secret(), timestamp, body), provided);
        } catch (IllegalArgumentException | DateTimeException exception) {
            return false;
        }
    }

    public static String signatureHeader(String secret, String timestamp, byte[] body) {
        return SIGNATURE_PREFIX + HexFormat.of().formatHex(sign(secret, timestamp, body));
    }

    private static byte[] sign(String secret, String timestamp, byte[] body) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            mac.update(timestamp.getBytes(StandardCharsets.UTF_8));
            mac.update((byte) '.');
            return mac.doFinal(body);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", exception);
        }
    }
}
