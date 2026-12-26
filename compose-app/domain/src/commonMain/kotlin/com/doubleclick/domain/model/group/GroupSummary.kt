package com.doubleclick.domain.model.group

import kotlinx.serialization.Serializable

/** A row of the groups list (`GET groups`). */
@Serializable
data class GroupSummary(
    val id: Long = 0,
    val name: String = "",
    val imageUrl: String? = null,
    val postCount: Int = 0
)
