package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class TrademarkRequest(val name: String = "", val imageUrl: String? = null)
