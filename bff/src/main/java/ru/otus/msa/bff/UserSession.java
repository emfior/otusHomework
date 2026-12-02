package ru.otus.msa.bff;

import java.time.Instant;

record UserSession(String accessToken, Instant expiresAt) {
    @Override
    public String toString() {
        return "UserSession[expiresAt=" + expiresAt + "]";
    }
}
