package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class AdRequest(val text: String? = null, val imageUrl: String = "")
