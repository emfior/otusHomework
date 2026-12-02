package ru.otus.msa.user.application;

import ru.otus.msa.user.adapter.in.http.dto.RegisterUserRequest;
import ru.otus.msa.user.adapter.in.http.dto.UserDto;
import ru.otus.msa.user.adapter.out.db.entity.User;

import java.util.Optional;
import java.util.UUID;

public interface UserService {
    Optional<User> getById(UUID id);

    UUID register(RegisterUserRequest request);

    Optional<User> update(UUID id, UserDto user);
}
