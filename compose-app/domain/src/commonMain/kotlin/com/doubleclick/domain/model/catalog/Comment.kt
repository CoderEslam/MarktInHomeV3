package com.doubleclick.domain.model.catalog

import com.doubleclick.domain.model.user.UserRef
import kotlinx.serialization.Serializable

@Serializable
data class Comment(
    val id: Long = 0,
    val body: String = "",
    val createdAt: String = "",
    val user: UserRef = UserRef()
)

@Serializable
data class CommentRequest(val body: String)
