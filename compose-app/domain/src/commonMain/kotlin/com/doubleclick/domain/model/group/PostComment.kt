package com.doubleclick.domain.model.group

import com.doubleclick.domain.model.user.UserRef
import kotlinx.serialization.Serializable

/** A comment on a post, or a reply when [parentCommentId] is set (replies are one level deep). */
@Serializable
data class PostComment(
    val id: Long = 0,
    val postId: Long = 0,
    val parentCommentId: Long? = null,
    val user: UserRef = UserRef(),
    val body: String = "",
    /** `yyyy-MM-ddTHH:mm:ss.SSSZ`. */
    val createdAt: String = "",
    val likeCount: Int = 0,
    val likedByMe: Boolean = false,
    val replyCount: Int = 0,
    val canDelete: Boolean = false
)
