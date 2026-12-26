package com.doubleclick.marktinhome.chat;

import jakarta.persistence.EntityManager;
import org.hibernate.Session;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * Plain JDBC on the transaction's connection, because the answer is the statement's generated key, which a
 * Spring Data query can't return. On a duplicate (sender_id, client_id) the no-op update path generates no key,
 * so an empty result means "not inserted". (The update count can't tell: with the driver's default "found rows"
 * counting it is 1 for an insert and 1 for an unchanged duplicate.) A NULL client id never collides.
 */
class MessageInsertsImpl implements MessageInserts {

    private static final String SQL = "insert into messages "
            + "(conversation_id, sender_id, type, body, media_url, reply_to_id, client_id, created_at) "
            + "values (?, ?, ?, ?, ?, ?, ?, ?) on duplicate key update id = id";

    private final EntityManager em;

    MessageInsertsImpl(EntityManager em) {
        this.em = em;
    }

    @Override
    public Optional<Long> insertUnlessDuplicate(long conversationId, long senderId, String type, String body,
                                                String mediaUrl, Long replyToId, String clientId, Instant createdAt) {
        em.flush();
        return em.unwrap(Session.class).doReturningWork(c -> {
            try (PreparedStatement ps = c.prepareStatement(SQL, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, conversationId);
                ps.setLong(2, senderId);
                ps.setString(3, type);
                ps.setString(4, body);
                ps.setString(5, mediaUrl);
                if (replyToId == null) ps.setNull(6, Types.BIGINT);
                else ps.setLong(6, replyToId);
                ps.setString(7, clientId);
                // The column holds UTC wall-clock time, whatever the JVM's zone is.
                ps.setObject(8, LocalDateTime.ofInstant(createdAt, ZoneOffset.UTC));
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    return keys.next() ? Optional.of(keys.getLong(1)) : Optional.<Long>empty();
                }
            }
        });
    }
}
