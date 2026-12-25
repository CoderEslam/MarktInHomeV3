package com.doubleclick.marktinhome.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

    List<DeviceToken> findByUserId(Long userId);

    /** Atomic upsert by token; a token held by another user moves to this one. */
    @Transactional
    @Modifying
    @Query(value = "INSERT INTO device_tokens (user_id, token, platform, updated_at) VALUES (?1, ?2, ?3, now()) "
            + "ON CONFLICT (token) DO UPDATE SET user_id = EXCLUDED.user_id, platform = COALESCE(EXCLUDED.platform, device_tokens.platform), updated_at = now()",
            nativeQuery = true)
    void upsert(long userId, String token, String platform);

    @Transactional
    @Modifying
    long deleteByTokenAndUserId(String token, Long userId);

    @Transactional
    @Modifying
    long deleteByTokenIn(Collection<String> tokens);

    @Transactional
    @Modifying
    @Query("delete from DeviceToken d where d.userId = ?1")
    int deleteAllOfUser(long userId);
}
