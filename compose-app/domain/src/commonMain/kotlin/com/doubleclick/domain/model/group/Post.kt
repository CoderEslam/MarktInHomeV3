package com.doubleclick.domain.model.group

import com.doubleclick.domain.model.user.UserRef
import kotlinx.serialization.Serializable

/**
 * One post of a group's feed. [body] is null on a post of media only; [myReaction] is null when I
 * have not reacted. [canEdit] and [canDelete] say what the server lets me do with it.
 */
@Serializable
data class Post(
    val id: Long = 0,
    val groupId: Long = 0,
    val author: UserRef = UserRef(),
    val body: String? = null,
    val media: List<PostMedia> = emptyList(),
    /** `yyyy-MM-ddTHH:mm:ss.SSSZ`. */
    val createdAt: String = "",
    val updatedAt: String = "",
    val edited: Boolean = false,
    val reactionCount: Int = 0,
    val myReaction: Reaction? = null,
    val commentCount: Int = 0,
    val canEdit: Boolean = false,
    val canDelete: Boolean = false,
    val shareUrl: String = ""
)
