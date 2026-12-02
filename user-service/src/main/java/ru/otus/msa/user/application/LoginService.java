package ru.otus.msa.user.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import ru.otus.msa.user.adapter.out.db.entity.UserCredentials;
import ru.otus.msa.user.adapter.out.db.repository.UserCredentialsRepository;
import ru.otus.msa.user.adapter.out.security.JwtTokenIssuer;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@ConditionalOnProperty("auth.jwt.secret")
public class LoginService {
    private final UserCredentialsRepository credentialsRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenIssuer tokenIssuer;
    private final String fallbackPasswordHash;

    public LoginService(UserCredentialsRepository credentialsRepository, PasswordEncoder passwordEncoder,
                        JwtTokenIssuer tokenIssuer) {
        this.credentialsRepository = credentialsRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenIssuer = tokenIssuer;
        fallbackPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public Optional<Jwt> login(String username, String password) {
        Optional<UserCredentials> credentials = credentialsRepository.findByUsername(username.toLowerCase(Locale.ROOT));
        String passwordHash = credentials.map(UserCredentials::getPasswordHash).orElse(fallbackPasswordHash);
        if (!passwordEncoder.matches(password, passwordHash)) {
            return Optional.empty();
        }
        return credentials.map(UserCredentials::getUserId).map(tokenIssuer::issue);
    }
}
