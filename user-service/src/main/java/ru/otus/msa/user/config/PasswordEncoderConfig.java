package ru.otus.msa.user.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration(proxyBeanMethods = false)
public class PasswordEncoderConfig {
    @Bean
    public PasswordEncoder passwordEncoder() {
        int saltBytes = 16;
        int hashBytes = 32;
        int parallelism = 1;
        int memoryKiB = 19 * 1024;
        int iterations = 2;
        return new Argon2PasswordEncoder(saltBytes, hashBytes, parallelism, memoryKiB, iterations);
    }
}
