package com.doubleclick.marktinhome.chat;

import com.doubleclick.marktinhome.chat.ws.ChatSocketRegistry;
import com.doubleclick.marktinhome.notification.Push;
import com.doubleclick.marktinhome.notification.PushService;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

/** Pushes a new message to the recipient after commit, off the request thread, only when they have no open socket. */
@Component
public class ChatPushListener {

    private static final Logger log = LoggerFactory.getLogger(ChatPushListener.class);

    private final MessageRepository messages;
    private final ConversationRepository conversations;
    private final UserRepository users;
    private final ChatSocketRegistry sockets;
    private final PushService push;

    public ChatPushListener(MessageRepository messages, ConversationRepository conversations, UserRepository users,
                            ChatSocketRegistry sockets, PushService push) {
        this.messages = messages;
        this.conversations = conversations;
        this.users = users;
        this.sockets = sockets;
        this.push = push;
    }

    @Async("pushExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSent(MessageSentEvent event) {
        try {
            Message m = messages.findById(event.messageId()).orElse(null);
            if (m == null || m.isDeleted()) return; // deleted before the push went out: nothing to announce
            Conversation c = conversations.findById(m.getConversationId()).orElse(null);
            if (c == null) return;
            long recipient = c.otherThan(m.getSenderId());
            if (sockets.isOnline(recipient)) return; // the live frame reaches them
            String sender = users.findById(m.getSenderId()).map(User::getName)
                    .filter(n -> !n.isBlank()).orElse("Someone");
            push.sendToUser(recipient, new Push("CHAT", sender, MessagePreview.of(m),
                    Map.of("category", "CHAT", "action", "new_message",
                            "conversation_id", String.valueOf(c.getId()),
                            "sender_id", String.valueOf(m.getSenderId()),
                            "sender_name", sender,
                            "message_id", String.valueOf(m.getId())),
                    "chat"));
        } catch (Exception e) {
            log.warn("Chat push failed for message {}: {}", event.messageId(), e.getClass().getSimpleName());
        }
    }
}
