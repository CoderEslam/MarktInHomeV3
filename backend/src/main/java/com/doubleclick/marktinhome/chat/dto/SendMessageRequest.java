package com.doubleclick.marktinhome.chat.dto;

import com.doubleclick.marktinhome.chat.MessageType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(
        @NotNull MessageType type,
        @Size(max = 4000) String body,
        @Size(max = 1024) String mediaUrl,
        Long replyToId,
        @Size(max = 64) String clientId) {
}
