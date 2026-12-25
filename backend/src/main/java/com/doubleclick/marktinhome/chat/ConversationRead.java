package com.doubleclick.marktinhome.chat;

import jakarta.persistence.*;

import java.io.Serializable;

/** A participant's read pointer; written only through {@link ConversationReadRepository#advance}. */
@Entity
@Table(name = "conversation_reads")
@IdClass(ConversationRead.Key.class)
public class ConversationRead {
    @Id
    @Column(name = "conversation_id")
    private Long conversationId;
    @Id
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "last_read_message_id")
    private Long lastReadMessageId;

    public record Key(Long conversationId, Long userId) implements Serializable {
    }

    protected ConversationRead() {}

    public Long getConversationId() { return conversationId; }
    public Long getUserId() { return userId; }
    public Long getLastReadMessageId() { return lastReadMessageId; }
}
