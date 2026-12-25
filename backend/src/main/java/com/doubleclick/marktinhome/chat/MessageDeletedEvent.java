package com.doubleclick.marktinhome.chat;

/** Published the first time a message is deleted; listeners act after commit. */
public record MessageDeletedEvent(long messageId) {
}
