package com.doubleclick.domain.model.group

import kotlinx.serialization.Serializable

/** A comment's likes after I liked it or took my like back. */
@Serializable
data class CommentLike(
    val likeCount: Int = 0,
    val likedByMe: Boolean = false
)
