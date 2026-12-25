package com.doubleclick.marktinhome.chat;

import jakarta.persistence.*;

import java.time.Instant;

/** One-to-one conversation; user_a_id is always the lower user id. */
@Entity
@Table(name = "conversations")
public class Conversation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_a_id")
    private Long userAId;
    @Column(name = "user_b_id")
    private Long userBId;
    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    protected Conversation() {}

    public Long getId() { return id; }
    public Long getUserAId() { return userAId; }
    public Long getUserBId() { return userBId; }
    public Instant getLastMessageAt() { return lastMessageAt; }

    public long otherThan(long userId) {
        return userAId == userId ? userBId : userAId;
    }

    public boolean isBetween(long one, long two) {
        return userAId == Math.min(one, two) && userBId == Math.max(one, two);
    }
}
