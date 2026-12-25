package com.doubleclick.marktinhome.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.time.Instant;
import java.util.Optional;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordResetCode> findFirstByUserIdAndUsedAtIsNullOrderByIdDesc(Long userId);

    @Modifying
    @Query("update PasswordResetCode c set c.usedAt = ?2 where c.userId = ?1 and c.usedAt is null")
    int invalidateAll(Long userId, Instant now);
}
