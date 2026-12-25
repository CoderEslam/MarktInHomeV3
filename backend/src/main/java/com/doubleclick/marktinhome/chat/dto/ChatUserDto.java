package com.doubleclick.marktinhome.chat.dto;

import com.doubleclick.marktinhome.common.Timestamps;
import com.doubleclick.marktinhome.user.User;

public record ChatUserDto(long id, String name, String imageUrl, boolean online, String lastSeenAt) {
    public static ChatUserDto of(User u) {
        return new ChatUserDto(u.getId(), u.getName(), u.getImageUrl(), "ONLINE".equals(u.getStatus()),
                Timestamps.format(u.getLastSeenAt()));
    }
}
