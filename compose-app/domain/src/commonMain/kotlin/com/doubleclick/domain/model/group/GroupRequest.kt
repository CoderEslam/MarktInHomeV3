package com.doubleclick.domain.model.group

import kotlinx.serialization.Serializable

/** Body of `POST groups` and `PUT groups/{id}`: the whole group, unchanged URLs sent back as they are. */
@Serializable
data class GroupRequest(
    val name: String,
    val details: String,
    val imageUrl: String? = null,
    val coverUrl: String? = null
)
