package com.doubleclick.marktinhome.chat.dto;

public record ConversationDto(long id, ChatUserDto otherUser, MessageDto lastMessage, int unreadCount,
                              String lastMessageAt) {
}
