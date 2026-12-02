package ru.otus.msa.user.adapter.out.db.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.otus.msa.user.adapter.out.db.entity.UserCredentials;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserCredentialsRepository extends JpaRepository<UserCredentials, UUID> {
    @Transactional(readOnly = true)
    Optional<UserCredentials> findByUsername(String username);
}
