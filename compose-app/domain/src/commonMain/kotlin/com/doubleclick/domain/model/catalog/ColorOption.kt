package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class ColorOption(val name: String = "", val hex: String? = null)
