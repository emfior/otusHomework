package ru.otus.msa.user.adapter.out.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnProperty("auth.jwt.secret")
public class JwtTokenIssuer {
    static final String ISSUER = "user-service";
    static final String AUDIENCE = "user-service-profile";
    static final MacAlgorithm ALGORITHM = MacAlgorithm.HS256;
    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(15);

    private final JwtEncoder jwtEncoder;

    public JwtTokenIssuer(SecretKey jwtSigningKey) {
        jwtEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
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
        JwsHeader header = JwsHeader.with(ALGORITHM).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims));
    }
}
