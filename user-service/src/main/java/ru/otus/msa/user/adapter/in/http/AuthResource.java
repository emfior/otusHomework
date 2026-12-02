package ru.otus.msa.user.adapter.in.http;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.otus.msa.user.adapter.in.http.dto.RegisterUserRequest;
import ru.otus.msa.user.application.UserService;
import ru.otus.msa.user.application.UsernameAlreadyExistsException;

import java.util.UUID;

@RestController
@RequestMapping("/internal/auth")
@RequiredArgsConstructor
public class AuthResource {
    private final UserService userService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@Valid @RequestBody RegisterUserRequest request) {
        return new RegistrationResponse(userService.register(request));
    }

    @ExceptionHandler(UsernameAlreadyExistsException.class)
    public ResponseEntity<Void> usernameAlreadyExists() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<Void> invalidRequest() {
        return ResponseEntity.badRequest().build();
    }

    public record RegistrationResponse(UUID id) {
    }
}
