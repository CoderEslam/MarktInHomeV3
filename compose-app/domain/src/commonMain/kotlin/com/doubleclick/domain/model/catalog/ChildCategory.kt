package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class ChildCategory(
    val id: Long = 0,
    val parentId: Long = 0,
    val name: String = "",
    val imageUrl: String? = null
)
