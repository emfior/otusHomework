package ru.otus.msa.user.adapter.out.db;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.otus.msa.user.adapter.in.http.dto.UserDto;
import ru.otus.msa.user.adapter.out.db.entity.User;
import ru.otus.msa.user.adapter.out.db.repository.UserRepository;
import ru.otus.msa.user.application.UserService;

import java.util.Optional;
import java.util.UUID;

@RequiredArgsConstructor
@Slf4j
@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    private final RegisterUserMapper registerUserMapper;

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
        User userEntity = registerUserMapper.map(createUserRequest);
        User savedUser = userRepository.save(userEntity);
        logAfterCommit("user_created", savedUser.getId(), "User created");
        return savedUser;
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

    private void logAfterCommit(String event, UUID userId, String message) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                log.atInfo().addKeyValue("event", event).addKeyValue("user_id", userId.toString()).log(message);
            }
        });
    }
}
