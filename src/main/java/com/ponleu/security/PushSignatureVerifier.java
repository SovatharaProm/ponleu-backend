package com.ponleu.security;

import com.ponleu.config.CamdxProperties;
import com.ponleu.enums.SourceCode;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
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

    private final CamdxProperties.Push push;
    private final Clock clock;

    public PushSignatureVerifier(CamdxProperties properties, Clock clock) {
        this.push = properties.push();
        this.clock = clock;
    }

    public Optional<SourceCode> verify(String clientId, String timestamp, String signature, byte[] body) {
        if (!push.mosvyClientId().equals(clientId) || timestamp == null || signature == null || !signature.startsWith(SIGNATURE_PREFIX)) {
            return Optional.empty();
        }
        try {
            Instant signedAt = Instant.ofEpochSecond(Long.parseLong(timestamp));
            if (Duration.between(signedAt, clock.instant()).abs().compareTo(push.maxClockSkew()) > 0) {
                return Optional.empty();
            }
            byte[] provided = HexFormat.of().parseHex(signature.substring(SIGNATURE_PREFIX.length()));
            return MessageDigest.isEqual(sign(push.mosvySecret(), timestamp, body), provided) ? Optional.of(SourceCode.MOSVY) : Optional.empty();
        } catch (IllegalArgumentException | DateTimeException exception) {
            return Optional.empty();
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
