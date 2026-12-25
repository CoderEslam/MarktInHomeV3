package com.doubleclick.marktinhome.chat.dto;

public record ReplyDto(long id, long senderId, String type, String preview, boolean deleted) {
}
