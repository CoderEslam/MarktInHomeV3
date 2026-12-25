package com.doubleclick.marktinhome.group.dto;

import com.doubleclick.marktinhome.catalog.dto.UserRef;

public record GroupDto(long id, String name, String details, String imageUrl, String coverUrl, UserRef owner,
                       String createdAt, int postCount, boolean isOwner, String shareUrl) {
}
