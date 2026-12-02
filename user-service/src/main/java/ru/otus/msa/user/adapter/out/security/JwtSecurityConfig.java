package ru.otus.msa.user.adapter.out.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

@Configuration(proxyBeanMethods = false)
public class JwtSecurityConfig {
    private static final int MIN_KEY_BYTES = 32;
    private static final Pattern UUID_PATTERN = Pattern.compile("[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}");

    @Bean
    @ConditionalOnProperty("auth.jwt.secret")
    public SecretKey jwtSigningKey(@Value("${auth.jwt.secret}") String encodedSecret) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(encodedSecret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("AUTH_JWT_SECRET must be Base64-encoded");
        }
        if (key.length < MIN_KEY_BYTES) {
            throw new IllegalArgumentException("AUTH_JWT_SECRET must decode to at least 32 bytes");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    public JwtDecoder jwtDecoder(Optional<SecretKey> jwtSigningKey) {
        if (jwtSigningKey.isEmpty()) {
            return token -> {
                throw new BadJwtException("JWT signing key is unavailable");
            };
        }

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey.get())
                .macAlgorithm(JwtTokenIssuer.ALGORITHM)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtIssuerValidator(JwtTokenIssuer.ISSUER),
                new JwtAudienceValidator(JwtTokenIssuer.AUDIENCE),
                new JwtTimestampValidator(Duration.ZERO),
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, Objects::nonNull),
                new JwtClaimValidator<String>(JwtClaimNames.SUB,
                        subject -> subject != null && UUID_PATTERN.matcher(subject).matches())));
        return decoder;
    }
}
