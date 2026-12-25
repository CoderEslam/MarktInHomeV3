package com.doubleclick.marktinhome.chat;

import jakarta.persistence.*;

import java.time.Instant;

/** Inserted only through {@link MessageRepository#insertUnlessDuplicate}, so a retried send can't duplicate. */
@Entity
@Table(name = "messages")
public class Message {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "legacy_id")
    private String legacyId;
    @Column(name = "conversation_id")
    private Long conversationId;
    @Column(name = "sender_id")
    private Long senderId;
    @Enumerated(EnumType.STRING)
    private MessageType type;
    private String body;
    @Column(name = "media_url")
    private String mediaUrl;
    @Column(name = "reply_to_id")
    private Long replyToId;
    @Column(name = "deleted_at")
    private Instant deletedAt;
    @Column(name = "created_at")
    private Instant createdAt;
    @Column(name = "client_id")
    private String clientId;

    protected Message() {}

    public Long getId() { return id; }
    public String getLegacyId() { return legacyId; }
    public Long getConversationId() { return conversationId; }
    public Long getSenderId() { return senderId; }
    public MessageType getType() { return type; }
    public String getBody() { return body; }
    public String getMediaUrl() { return mediaUrl; }
    public Long getReplyToId() { return replyToId; }
    public Instant getDeletedAt() { return deletedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public String getClientId() { return clientId; }

    public boolean isDeleted() {
        return deletedAt != null;
    }
}
