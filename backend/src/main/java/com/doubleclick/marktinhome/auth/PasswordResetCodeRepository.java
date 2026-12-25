package com.doubleclick.marktinhome.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {
    List<PasswordResetCode> findByUserIdAndUsedAtIsNull(Long userId);
}
