package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class ParentCategory(
    val id: Long = 0,
    val name: String = "",
    val imageUrl: String? = null,
    val sortOrder: Int = 0,
    val children: List<ChildCategory> = emptyList()
)
