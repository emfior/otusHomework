package ru.otus.msa.user.application;

import org.springframework.data.domain.Page;
import ru.otus.msa.user.adapter.in.http.dto.RegisterUserRequest;
import ru.otus.msa.user.adapter.in.http.dto.UserDto;
import ru.otus.msa.user.adapter.out.db.entity.User;

import java.util.Optional;
import java.util.UUID;

public interface UserService {
    Page<User> getAll();

    Optional<User> getById(UUID id);

    User create(UserDto user);

    UUID register(RegisterUserRequest request);

    Optional<User> update(UUID id, UserDto user);

    User delete(UUID id);
}
