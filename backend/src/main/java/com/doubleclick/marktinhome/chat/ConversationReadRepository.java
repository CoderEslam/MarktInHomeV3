package com.doubleclick.marktinhome.chat;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ConversationReadRepository extends JpaRepository<ConversationRead, ConversationRead.Key> {

    /** Moves the pointer forward only (GREATEST); returns 1 when it moved, 0 when it was already there or past. */
    @Modifying
    @Query(value = "insert into conversation_reads (conversation_id, user_id, last_read_message_id) values (?1, ?2, ?3) "
            + "on conflict (conversation_id, user_id) do update "
            + "set last_read_message_id = greatest(conversation_reads.last_read_message_id, excluded.last_read_message_id) "
            + "where conversation_reads.last_read_message_id is null "
            + "or conversation_reads.last_read_message_id < excluded.last_read_message_id", nativeQuery = true)
    int advance(long conversationId, long userId, long messageId);
}
