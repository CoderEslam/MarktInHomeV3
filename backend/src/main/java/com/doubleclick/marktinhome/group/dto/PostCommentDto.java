package com.doubleclick.marktinhome.group.dto;

import com.doubleclick.marktinhome.catalog.dto.UserRef;

public record PostCommentDto(long id, long postId, Long parentCommentId, UserRef user, String body, String createdAt,
                             int likeCount, boolean likedByMe, int replyCount, boolean canDelete) {
}
