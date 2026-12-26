package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class CategoryRequest(val name: String = "", val imageUrl: String? = null, val sortOrder: Int = 0)
