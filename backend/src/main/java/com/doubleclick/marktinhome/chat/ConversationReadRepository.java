package com.doubleclick.marktinhome.chat;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public interface ConversationReadRepository extends JpaRepository<ConversationRead, ConversationRead.Key> {

    /**
     * Moves the pointer forward only; returns 1 when it moved (including a first read), 0 when it was already
     * there or past.
     * <p>
     * Two statements, because one upsert can't say this: with the driver's default "found rows" counting,
     * ON DUPLICATE KEY UPDATE reports 1 both for an insert and for a row left as it was. So the row is first made
     * to exist (a new one holds NULL, which only this transaction can see), which also locks it, and then a
     * conditional UPDATE moves it: its count is the rows its WHERE matched, and a match always moves the pointer.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    default int advance(long conversationId, long userId, long messageId) {
        ensureRow(conversationId, userId);
        return moveForward(conversationId, userId, messageId);
    }

    /** Use {@link #advance}. Inserts an empty pointer unless one exists; either way the row is locked. */
    @Modifying
    @Query(value = "insert into conversation_reads (conversation_id, user_id, last_read_message_id) "
            + "values (?1, ?2, null) on duplicate key update user_id = user_id", nativeQuery = true)
    void ensureRow(long conversationId, long userId);

    /** Use {@link #advance}. */
    @Modifying
    @Query(value = "update conversation_reads set last_read_message_id = ?3 "
            + "where conversation_id = ?1 and user_id = ?2 "
            + "and (last_read_message_id is null or last_read_message_id < ?3)", nativeQuery = true)
    int moveForward(long conversationId, long userId, long messageId);
}
