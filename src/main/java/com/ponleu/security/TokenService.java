package com.ponleu.security;

import com.ponleu.config.SecurityProperties;
import com.ponleu.entity.UserAccount;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class TokenService {

    static final String SESSION_CLAIM = "sid";
    private static final String ROLE_CLAIM = "role";
    private static final String USERNAME_CLAIM = "username";
    private static final String ISSUER = "ponleu";

    private final JwtEncoder encoder;
    private final SecurityProperties properties;
    private final Clock clock;

    public TokenService(JwtEncoder encoder, SecurityProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    public record AccessToken(String value, Instant expiresAt) {
    }

    public AccessToken issueAccessToken(UserAccount user, Long sessionId, Instant sessionEndsAt) {
        Instant issuedAt = clock.instant();
        Instant fullTerm = issuedAt.plus(properties.accessTokenTtl());
        Instant expiresAt = fullTerm.isBefore(sessionEndsAt) ? fullTerm : sessionEndsAt;
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.getId().toString())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim(USERNAME_CLAIM, user.getUsername())
                .claim(ROLE_CLAIM, user.getRole().name())
                .claim(SESSION_CLAIM, sessionId.toString())
                .build();
        return new AccessToken(encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue(), expiresAt);
    }
}
