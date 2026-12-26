package com.doubleclick.marktinhome.chat;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByUserAIdAndUserBId(Long userAId, Long userBId);

    /**
     * Creates the pair's conversation unless it exists and returns its id either way, so no read is needed after
     * it: the duplicate path sets LAST_INSERT_ID to the existing row's id. Concurrent first messages both succeed
     * (the loser waits for the winner's row, then takes its id). Under the driver's default "found rows" counting
     * the update count is 1 whether it inserted or not, so it is not returned.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    default long insertIfAbsent(long userAId, long userBId) {
        upsertPair(userAId, userBId);
        return lastInsertId();
    }

    /** Use {@link #insertIfAbsent}. */
    @Modifying
    @Query(value = "insert into conversations (user_a_id, user_b_id) values (?1, ?2) "
            + "on duplicate key update id = last_insert_id(id)", nativeQuery = true)
    void upsertPair(long userAId, long userBId);

    /** The session's LAST_INSERT_ID(): the id the previous insert on this connection set. */
    @Query(value = "select last_insert_id()", nativeQuery = true)
    long lastInsertId();

    /**
     * Moves last_message_at forward only. COALESCE first, since GREATEST returns NULL when any argument is NULL.
     * Clears the persistence context so a managed conversation never shows the old last_message_at.
     */
    @Modifying(clearAutomatically = true)
    @Query(value = "update conversations set last_message_at = greatest(coalesce(last_message_at, ?2), ?2) "
            + "where id = ?1", nativeQuery = true)
    int touch(long conversationId, Instant at);

    /** Everyone who has a conversation with the user. */
    @Query(value = "select case when user_a_id = ?1 then user_b_id else user_a_id end from conversations "
            + "where user_a_id = ?1 or user_b_id = ?1", nativeQuery = true)
    List<Long> findPartnerIds(long userId);

    @Query(value = "select c from Conversation c where (c.userAId = ?1 or c.userBId = ?1) "
            + "and c.lastMessageAt is not null order by c.lastMessageAt desc, c.id desc",
            countQuery = "select count(c) from Conversation c where (c.userAId = ?1 or c.userBId = ?1) "
                    + "and c.lastMessageAt is not null")
    Page<Conversation> findActiveFor(Long userId, Pageable pageable);

    /** Conversations holding at least one unread, non-deleted message from the other participant. */
    @Query(value = "select count(*) from conversations c "
            + "left join conversation_reads r on r.conversation_id = c.id and r.user_id = ?1 "
            + "where (c.user_a_id = ?1 or c.user_b_id = ?1) and exists (select 1 from messages m "
            + "where m.conversation_id = c.id and m.sender_id <> ?1 and m.deleted_at is null "
            + "and m.id > coalesce(r.last_read_message_id, 0))", nativeQuery = true)
    long countUnread(long userId);
}
