package ru.otus.msa.user.adapter.in.http.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.validator.constraints.CodePointLength;

@Getter
@Setter
public class LoginRequest {
    @NotNull
    @Pattern(regexp = "[A-Za-z0-9._-]{3,64}")
    private String username;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @NotNull
    @CodePointLength(min = 1, max = 128)
    private String password;
}
