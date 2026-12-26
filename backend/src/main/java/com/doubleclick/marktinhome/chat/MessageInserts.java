package com.doubleclick.marktinhome.chat;

import java.time.Instant;
import java.util.Optional;

/** The one way a message is inserted; implemented by {@link MessageInsertsImpl}, exposed on {@link MessageRepository}. */
public interface MessageInserts {

    /**
     * Inserts the message and returns its id, or nothing when this sender already used the client id (a concurrent
     * duplicate waits for the first insert to commit, then inserts nothing).
     */
    Optional<Long> insertUnlessDuplicate(long conversationId, long senderId, String type, String body, String mediaUrl,
                                         Long replyToId, String clientId, Instant createdAt);
}
