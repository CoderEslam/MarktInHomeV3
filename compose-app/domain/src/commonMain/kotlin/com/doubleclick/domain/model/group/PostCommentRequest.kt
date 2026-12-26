package com.doubleclick.domain.model.group

import kotlinx.serialization.Serializable

/** Body of `POST posts/{id}/comments`; a reply names the comment in [parentCommentId]. */
@Serializable
data class PostCommentRequest(
    val body: String,
    val parentCommentId: Long? = null
)
