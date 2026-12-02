package ru.otus.msa.user.adapter.out.db;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.otus.msa.user.adapter.in.http.dto.RegisterUserRequest;
import ru.otus.msa.user.adapter.in.http.dto.UserDto;
import ru.otus.msa.user.adapter.out.db.entity.User;
import ru.otus.msa.user.adapter.out.db.entity.UserCredentials;
import ru.otus.msa.user.adapter.out.db.repository.UserCredentialsRepository;
import ru.otus.msa.user.adapter.out.db.repository.UserRepository;
import ru.otus.msa.user.application.UserService;
import ru.otus.msa.user.application.UsernameAlreadyExistsException;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@RequiredArgsConstructor
@Slf4j
@Service
public class UserServiceImpl implements UserService {

    private static final String USERNAME_CONSTRAINT = "uk_user_credentials_username";

    private final UserRepository userRepository;

    private final UserCredentialsRepository userCredentialsRepository;

    private final RegisterUserMapper registerUserMapper;

    private final PasswordEncoder passwordEncoder;

    @Override
    public Page<User> getAll() {
        return new PageImpl<>(userRepository.findAll());
    }

    @Override
    public Optional<User> getById(UUID id) {
        return userRepository.findById(id);
    }

    @Override
    @Transactional
    public User create(UserDto createUserRequest) {
        return saveProfile(registerUserMapper.map(createUserRequest));
    }

    @Override
    @Transactional
    public UUID register(RegisterUserRequest request) {
        String username = request.getUsername().toLowerCase(Locale.ROOT);
        String passwordHash = passwordEncoder.encode(request.getPassword());
        User user = saveProfile(registerUserMapper.map(request));
        try {
            userCredentialsRepository.saveAndFlush(new UserCredentials(user, username, passwordHash));
        } catch (DataIntegrityViolationException exception) {
            if (isUsernameConflict(exception)) {
                throw new UsernameAlreadyExistsException();
            }
            throw exception;
        }
        return user.getId();
    }

    @Override
    @Transactional
    public Optional<User> update(UUID id, UserDto updateUserRequest) {
        return userRepository.findById(id).map(user -> {
            user.setFirstName(updateUserRequest.getFirstName());
            user.setLastName(updateUserRequest.getLastName());
            user.setEmail(updateUserRequest.getEmail());
            user.setGender(updateUserRequest.getGender());
            logAfterCommit("user_updated", id, "User updated");
            return user;
        });
    }

    @Override
    @Transactional
    public User delete(UUID id) {
        User user = userRepository.findById(id)
                .orElse(null);
        if (user != null) {
            userRepository.delete(user);
            logAfterCommit("user_deleted", id, "User deleted");
        }
        return user;
    }

    private User saveProfile(User user) {
        User savedUser = userRepository.save(user);
        logAfterCommit("user_created", savedUser.getId(), "User created");
        return savedUser;
    }

    private boolean isUsernameConflict(DataIntegrityViolationException exception) {
        if (!(exception.getCause() instanceof ConstraintViolationException violation)) {
            return false;
        }
        String constraintName = violation.getConstraintName();
        if (constraintName == null) {
            return false;
        }
        String name = constraintName.substring(constraintName.lastIndexOf('.') + 1).strip().toLowerCase(Locale.ROOT);
        return USERNAME_CONSTRAINT.equals(name) || name.startsWith(USERNAME_CONSTRAINT + "_index_");
    }

    private void logAfterCommit(String event, UUID userId, String message) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                log.atInfo().addKeyValue("event", event).addKeyValue("user_id", userId.toString()).log(message);
            }
        });
    }
}
