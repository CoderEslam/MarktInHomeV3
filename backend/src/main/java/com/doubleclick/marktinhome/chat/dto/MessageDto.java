package com.doubleclick.marktinhome.chat.dto;

/** A deleted message keeps its type, with body and mediaUrl null. */
public record MessageDto(long id, long conversationId, long senderId, String type, String body, String mediaUrl,
                         ReplyDto replyTo, boolean deleted, String createdAt, String clientId) {
}
