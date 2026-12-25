package com.doubleclick.marktinhome.chat.dto;

import jakarta.validation.constraints.NotNull;

public record ReadRequest(@NotNull Long lastMessageId) {
}
