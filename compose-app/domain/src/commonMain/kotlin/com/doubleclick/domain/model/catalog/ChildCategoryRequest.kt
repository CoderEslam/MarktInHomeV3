package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class ChildCategoryRequest(val parentId: Long = 0, val name: String = "", val imageUrl: String? = null)
