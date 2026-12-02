package ru.otus.msa.user.adapter.out.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnProperty("auth.jwt.secret")
public class JwtTokenIssuer {
    private static final String ISSUER = "user-service";
    private static final String AUDIENCE = "user-service-profile";
    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(15);
    private static final int MIN_KEY_BYTES = 32;

    private final JwtEncoder jwtEncoder;

    public JwtTokenIssuer(@Value("${auth.jwt.secret}") String encodedSecret) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(encodedSecret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("AUTH_JWT_SECRET must be Base64-encoded");
        }
        if (key.length < MIN_KEY_BYTES) {
            throw new IllegalArgumentException("AUTH_JWT_SECRET must decode to at least 32 bytes");
        }
        jwtEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    public Jwt issue(UUID userId) {
        Instant issuedAt = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .audience(List.of(AUDIENCE))
                .subject(userId.toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(TOKEN_LIFETIME))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims));
    }
}
