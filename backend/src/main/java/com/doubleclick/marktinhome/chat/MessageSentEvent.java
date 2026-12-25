package com.doubleclick.marktinhome.chat;

/** Published inside the send transaction; listeners act after commit. */
public record MessageSentEvent(long messageId) {
}
