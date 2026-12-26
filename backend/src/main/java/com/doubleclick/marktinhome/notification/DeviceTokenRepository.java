package com.doubleclick.marktinhome.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

    List<DeviceToken> findByUserId(Long userId);

    /**
     * Atomic upsert by token (its only unique key besides the id); a token held by another user moves to this one.
     * The update's assignments run left to right, so platform's COALESCE reads the stored value.
     */
    @Transactional
    @Modifying
    @Query(value = "INSERT INTO device_tokens (user_id, token, platform, updated_at) "
            + "VALUES (?1, ?2, ?3, UTC_TIMESTAMP(6)) ON DUPLICATE KEY UPDATE user_id = VALUES(user_id), "
            + "platform = COALESCE(VALUES(platform), platform), updated_at = VALUES(updated_at)",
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
