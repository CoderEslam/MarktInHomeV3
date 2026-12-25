package com.doubleclick.marktinhome.group.dto;

import com.doubleclick.marktinhome.catalog.dto.UserRef;

import java.util.List;

public record PostDto(long id, long groupId, UserRef author, String body, List<PostMediaDto> media,
                      String createdAt, String updatedAt, boolean edited, int reactionCount, String myReaction,
                      int commentCount, boolean canEdit, boolean canDelete, String shareUrl) {
}
