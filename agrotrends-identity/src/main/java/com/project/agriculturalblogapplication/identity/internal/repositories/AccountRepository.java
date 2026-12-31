package com.project.agriculturalblogapplication.identity.internal.repositories;

import com.project.agriculturalblogapplication.identity.internal.entities.Account;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    boolean existsByEmail(String email);

    boolean existsByMobileNumber(String mobileNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Account> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Account> findByGoogleSubject(String googleSubject);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Account> findByEmailTokenHash(String emailTokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Account> findByMobileNumber(String mobileNumber);
}
