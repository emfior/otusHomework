package ru.otus.msa.bff;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Component
class UserServiceClient {
    private static final String PROFILE_PATH = "/internal/users/{id}";

    private final RestClient client;

    UserServiceClient(RestClient.Builder builder, @Value("${user.service.url:http://localhost:8080}") String baseUrl) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        client = builder.baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultStatusHandler(status -> status.is3xxRedirection(), (request, response) -> {
                    throw new RestClientException("Unexpected redirect from user-service");
                })
                .build();
    }

    JsonNode register(JsonNode request) {
        return body(client.post()
                .uri("/internal/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve(), JsonNode.class);
    }

    UserSession login(JsonNode request) {
        Instant startedAt = Instant.now();
        LoginResponse response = body(client.post()
                .uri("/internal/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve(), LoginResponse.class);
        if (!StringUtils.hasText(response.accessToken()) || response.expiresIn() <= 0) {
            throw new RestClientException("Invalid login response from user-service");
        }
        return new UserSession(response.accessToken(), startedAt.plusSeconds(response.expiresIn()));
    }

    JsonNode getProfile(UUID id, String accessToken) {
        return body(client.get()
                .uri(PROFILE_PATH, id)
                .headers(headers -> headers.setBearerAuth(accessToken))
                .retrieve(), JsonNode.class);
    }

    JsonNode updateProfile(UUID id, String accessToken, JsonNode request) {
        return body(client.put()
                .uri(PROFILE_PATH, id)
                .headers(headers -> headers.setBearerAuth(accessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve(), JsonNode.class);
    }

    private <T> T body(RestClient.ResponseSpec response, Class<T> type) {
        T body = response.body(type);
        if (body == null) {
            throw new RestClientException("Empty response from user-service");
        }
        return body;
    }

    private record LoginResponse(String accessToken, long expiresIn) {
        @Override
        public String toString() {
            return "LoginResponse[expiresIn=" + expiresIn + "]";
        }
    }
}
