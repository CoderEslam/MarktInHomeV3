package com.doubleclick.marktinhome.security;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.time.Instant;
import java.util.Optional;

public interface AccessTokenRepository extends JpaRepository<AccessToken, Long> {
    @Query("select t from AccessToken t where t.tokenHash = ?1 and t.revokedAt is null and t.expiresAt > ?2")
    Optional<AccessToken> findActive(String tokenHash, Instant now);

    @Query("select t.userId from AccessToken t where t.tokenHash = ?1")
    Optional<Long> findUserIdByTokenHash(String tokenHash);

    @Modifying
    @Query("update AccessToken t set t.revokedAt = ?2 where t.tokenHash = ?1 and t.revokedAt is null")
    int revoke(String tokenHash, Instant now);

    @Modifying
    @Query("update AccessToken t set t.revokedAt = ?2 where t.userId = ?1 and t.revokedAt is null")
    int revokeAll(Long userId, Instant now);
}
