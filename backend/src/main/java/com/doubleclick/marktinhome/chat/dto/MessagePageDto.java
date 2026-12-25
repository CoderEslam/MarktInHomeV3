package com.doubleclick.marktinhome.chat.dto;

import java.util.List;

/** messages are always oldest first; hasMore refers to the direction that was paged. */
public record MessagePageDto(List<MessageDto> messages, boolean hasMore, Long otherLastReadMessageId) {
}
