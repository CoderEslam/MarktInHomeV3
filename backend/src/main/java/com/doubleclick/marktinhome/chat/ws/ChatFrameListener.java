package com.doubleclick.marktinhome.chat.ws;

import com.doubleclick.marktinhome.chat.ChatService;
import com.doubleclick.marktinhome.chat.ChatService.Participants;
import com.doubleclick.marktinhome.chat.ConversationReadEvent;
import com.doubleclick.marktinhome.chat.MessageDeletedEvent;
import com.doubleclick.marktinhome.chat.MessageSentEvent;
import com.doubleclick.marktinhome.chat.dto.MessageDto;
import com.doubleclick.marktinhome.security.TokenRevokedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Committed changes → live frames, to both participants' sockets (every device). Frame work runs after commit on
 * the single {@code socketExecutor} thread, which keeps event order and never holds up the request; the registry
 * swallows socket errors and anything else is caught here.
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

    @Async("socketExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSent(MessageSentEvent event) {
        try {
            chat.delivery(event.messageId()).ifPresent(d ->
                    toBoth(d.to(), new MessageFrame("message", d.message())));
        } catch (Exception e) {
            log.warn("Message frame for message {} failed: {}", event.messageId(), e.getClass().getSimpleName());
        }
    }

    @Async("socketExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDeleted(MessageDeletedEvent event) {
        try {
            chat.participantsOfMessage(event.messageId()).ifPresent(p ->
                    toBoth(p, new DeletedFrame("deleted", p.conversationId(), event.messageId())));
        } catch (Exception e) {
            log.warn("Deleted frame for message {} failed: {}", event.messageId(), e.getClass().getSimpleName());
        }
    }

    @Async("socketExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRead(ConversationReadEvent event) {
        try {
            chat.participants(event.conversationId()).ifPresent(p ->
                    toBoth(p, new ReadFrame("read", event.conversationId(), event.readerId(), event.lastMessageId())));
        } catch (Exception e) {
            log.warn("Read frame for conversation {} failed: {}", event.conversationId(), e.getClass().getSimpleName());
        }
    }

    /**
     * Logout closes that device's socket; a password reset (all tokens) closes every socket of the user.
     * Synchronous: no database work, and the socket is closed by the time the logout response is sent.
     */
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

    private void toBoth(Participants p, Object frame) {
        registry.sendTo(p.userAId(), frame);
        registry.sendTo(p.userBId(), frame);
    }
}
