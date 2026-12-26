package com.doubleclick.domain.model.group

import com.doubleclick.domain.model.user.UserRef
import kotlinx.serialization.Serializable

/**
 * One group (`GET groups/{id}`). [details] is null only on groups older than the rule that asks for
 * it; [isOwner] is whether I own it, and [shareUrl] is the link to share as text.
 */
@Serializable
data class Group(
    val id: Long = 0,
    val name: String = "",
    val details: String? = null,
    val imageUrl: String? = null,
    val coverUrl: String? = null,
    val owner: UserRef = UserRef(),
    /** `yyyy-MM-ddTHH:mm:ss.SSSZ`. */
    val createdAt: String = "",
    val postCount: Int = 0,
    val isOwner: Boolean = false,
    val shareUrl: String = ""
)
