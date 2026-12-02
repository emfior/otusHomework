package ru.otus.msa.user.adapter.in.http;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.otus.msa.user.adapter.in.http.dto.UserDto;
import ru.otus.msa.user.adapter.out.db.entity.User;
import ru.otus.msa.user.application.UserService;

import java.util.UUID;

@Tag(name = "User profile")
@RestController
@RequestMapping(UserResource.PATH)
@RequiredArgsConstructor
public class UserResource {
    public static final String PATH = "/internal/users";

    private final UserService userService;

    @GetMapping("/{id}")
    public ResponseEntity<ProfileResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.of(userService.getById(id).map(ProfileResponse::from));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProfileResponse> update(@PathVariable UUID id, @Valid @RequestBody UserDto user) {
        return ResponseEntity.of(userService.update(id, user).map(ProfileResponse::from));
    }

    public record ProfileResponse(UUID id, String firstName, String lastName, Boolean gender, String email) {
        private static ProfileResponse from(User user) {
            return new ProfileResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getGender(), user.getEmail());
        }
    }
}
