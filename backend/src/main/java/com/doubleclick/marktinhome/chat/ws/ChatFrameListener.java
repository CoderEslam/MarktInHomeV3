package com.doubleclick.marktinhome.chat.ws;

import com.doubleclick.marktinhome.chat.ChatService;
import com.doubleclick.marktinhome.chat.ConversationReadEvent;
import com.doubleclick.marktinhome.chat.MessageDeletedEvent;
import com.doubleclick.marktinhome.chat.MessageSentEvent;
import com.doubleclick.marktinhome.chat.dto.MessageDto;
import com.doubleclick.marktinhome.security.TokenRevokedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Committed changes → live frames, to both participants' sockets (every device). Runs synchronously after commit:
 * sends are quick, the registry swallows socket errors, and anything else is caught here, so the request that
 * caused the event is never affected.
 */
@Component
public class ChatFrameListener {

    private static final Logger log = LoggerFactory.getLogger(ChatFrameListener.class);

    public record MessageFrame(String type, MessageDto message) {
    }

    public record DeletedFrame(String type, long conversationId, long messageId) {
    }

    public record ReadFrame(String type, long conversationId, long userId, long lastMessageId) {
    }

    private final ChatService chat;
    private final ChatSocketRegistry registry;

    public ChatFrameListener(ChatService chat, ChatSocketRegistry registry) {
        this.chat = chat;
        this.registry = registry;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSent(MessageSentEvent event) {
        try {
            chat.delivery(event.messageId()).ifPresent(d ->
                    toBoth(d.userAId(), d.userBId(), new MessageFrame("message", d.message())));
        } catch (Exception e) {
            log.warn("Message frame for message {} failed: {}", event.messageId(), e.getClass().getSimpleName());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDeleted(MessageDeletedEvent event) {
        try {
            chat.delivery(event.messageId()).ifPresent(d ->
                    toBoth(d.userAId(), d.userBId(), new DeletedFrame("deleted", d.conversationId(), event.messageId())));
        } catch (Exception e) {
            log.warn("Deleted frame for message {} failed: {}", event.messageId(), e.getClass().getSimpleName());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRead(ConversationReadEvent event) {
        try {
            chat.participants(event.conversationId()).ifPresent(p -> toBoth(p[0], p[1],
                    new ReadFrame("read", event.conversationId(), event.readerId(), event.lastMessageId())));
        } catch (Exception e) {
            log.warn("Read frame for conversation {} failed: {}", event.conversationId(), e.getClass().getSimpleName());
        }
    }

    /** Logout closes that device's socket; a password reset (all tokens) closes every socket of the user. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onTokenRevoked(TokenRevokedEvent event) {
        try {
            if (event.tokenHash() != null) {
                registry.closeForTokenHash(event.tokenHash());
            } else {
                registry.closeForUser(event.userId());
            }
        } catch (Exception e) {
            log.warn("Closing sockets of user {} failed: {}", event.userId(), e.getClass().getSimpleName());
        }
    }

    private void toBoth(long userA, long userB, Object frame) {
        registry.sendTo(userA, frame);
        registry.sendTo(userB, frame);
    }
}
