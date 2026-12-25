package com.doubleclick.marktinhome.chat;

/** Published only when a reader's pointer moved forward; listeners act after commit. */
public record ConversationReadEvent(long conversationId, long readerId, long lastMessageId) {
}
