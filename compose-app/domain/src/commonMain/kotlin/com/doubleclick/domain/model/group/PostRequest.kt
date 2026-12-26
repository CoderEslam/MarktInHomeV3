package com.doubleclick.domain.model.group

import kotlinx.serialization.Serializable

/** Body of `POST groups/{id}/posts` and `PUT posts/{id}`: text, media or both. */
@Serializable
data class PostRequest(
    val body: String? = null,
    val media: List<PostMedia> = emptyList()
)
