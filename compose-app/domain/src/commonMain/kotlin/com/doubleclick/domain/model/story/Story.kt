package com.doubleclick.domain.model.story

import kotlinx.serialization.Serializable

/** One story picture; it disappears at [expiresAt]. */
@Serializable
data class Story(
    val id: Long = 0,
    val imageUrl: String = "",
    val createdAt: String = "",
    val expiresAt: String = ""
)
