package com.doubleclick.domain.model.user

import kotlinx.serialization.Serializable

/** A short reference to a person (author of a post, reviewer...). */
@Serializable
data class UserRef(
    val id: Long = 0,
    val name: String = "",
    val imageUrl: String? = null
)
