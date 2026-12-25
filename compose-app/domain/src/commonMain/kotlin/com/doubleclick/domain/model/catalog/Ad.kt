package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class Ad(val id: Long = 0, val text: String? = null, val imageUrl: String? = null)
