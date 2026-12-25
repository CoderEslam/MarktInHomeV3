package com.doubleclick.marktinhome.chat;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {

    Optional<Message> findBySenderIdAndClientId(Long senderId, String clientId);

    @Query("select m.conversationId from Message m where m.id = ?1")
    Optional<Long> findConversationId(long messageId);

    /**
     * Inserts the message and returns its id, or nothing when this sender already used the client id
     * (a concurrent duplicate waits for the first insert to commit, then inserts nothing).
     */
    @Query(value = "insert into messages (conversation_id, sender_id, type, body, media_url, reply_to_id, client_id, created_at) "
            + "values (:conversationId, :senderId, :type, cast(:body as text), cast(:mediaUrl as varchar), "
            + "cast(:replyToId as bigint), cast(:clientId as varchar), :createdAt) "
            + "on conflict (sender_id, client_id) where client_id is not null do nothing returning id", nativeQuery = true)
    List<Long> insertUnlessDuplicate(long conversationId, long senderId, String type, String body, String mediaUrl,
                                     Long replyToId, String clientId, Instant createdAt);

    List<Message> findByConversationIdOrderByIdDesc(Long conversationId, Pageable pageable);

    List<Message> findByConversationIdAndIdLessThanOrderByIdDesc(Long conversationId, Long id, Pageable pageable);

    List<Message> findByConversationIdAndIdGreaterThanOrderByIdAsc(Long conversationId, Long id, Pageable pageable);

    /** The newest message of each given conversation, deleted ones included. */
    @Query("select m from Message m where m.id in "
            + "(select max(x.id) from Message x where x.conversationId in ?1 group by x.conversationId)")
    List<Message> findLastOf(Collection<Long> conversationIds);

    /** Rows of [conversation_id, unread count] for the reader; conversations with none are absent. */
    @Query(value = "select m.conversation_id, count(*) from messages m "
            + "left join conversation_reads r on r.conversation_id = m.conversation_id and r.user_id = ?2 "
            + "where m.conversation_id in ?1 and m.sender_id <> ?2 and m.deleted_at is null "
            + "and m.id > coalesce(r.last_read_message_id, 0) group by m.conversation_id", nativeQuery = true)
    List<Object[]> countUnread(Collection<Long> conversationIds, long readerId);

    /**
     * Returns 1 the first time only, so a repeated delete publishes nothing. Clears the persistence context so
     * nothing later in the request (after-commit listeners included) reads a stale, undeleted entity.
     */
    @Modifying(clearAutomatically = true)
    @Query("update Message m set m.deletedAt = ?2 where m.id = ?1 and m.deletedAt is null")
    int markDeleted(long id, Instant at);
}
