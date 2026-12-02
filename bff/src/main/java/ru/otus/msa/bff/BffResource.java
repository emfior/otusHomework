package ru.otus.msa.bff;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
class BffResource {
    private final UserServiceClient userService;
    private final SecurityContextRepository securityContextRepository;
    private final SessionAuthenticationStrategy loginSessionStrategy;

    BffResource(UserServiceClient userService, SecurityContextRepository securityContextRepository,
                SessionAuthenticationStrategy loginSessionStrategy) {
        this.userService = userService;
        this.securityContextRepository = securityContextRepository;
        this.loginSessionStrategy = loginSessionStrategy;
    }

    @GetMapping("/auth/csrf")
    ResponseEntity<CsrfResponse> csrf(CsrfToken csrfToken) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new CsrfResponse(csrfToken.getToken()));
    }

    @PostMapping("/auth/register")
    ResponseEntity<JsonNode> register(@RequestBody JsonNode body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.register(body));
    }

    @PostMapping("/auth/login")
    ResponseEntity<Void> login(@RequestBody JsonNode body, HttpServletRequest request, HttpServletResponse response) {
        UserSession userSession = userService.login(body);
        var authentication = UsernamePasswordAuthenticationToken.authenticated(userSession, null, List.of());
        loginSessionStrategy.onAuthentication(authentication, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/users/{id}")
    JsonNode getProfile(@PathVariable UUID id, @AuthenticationPrincipal UserSession userSession) {
        return userService.getProfile(id, userSession.accessToken());
    }

    @PutMapping("/users/{id}")
    JsonNode updateProfile(@PathVariable UUID id, @AuthenticationPrincipal UserSession userSession,
                           @RequestBody JsonNode body) {
        return userService.updateProfile(id, userSession.accessToken(), body);
    }

    @ExceptionHandler(RestClientResponseException.class)
    ResponseEntity<Void> upstreamStatus(RestClientResponseException error) {
        return ResponseEntity.status(error.getStatusCode()).build();
    }

    @ExceptionHandler(RestClientException.class)
    ResponseEntity<Void> upstreamUnavailable() {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Void> invalidBody() {
        return ResponseEntity.badRequest().build();
    }

    record CsrfResponse(String token) {
    }
}
