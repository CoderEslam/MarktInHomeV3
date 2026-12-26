package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

/** One color of a product being saved: [hex] is `#RRGGBB` (or null for a name-only color). */
@Serializable
data class ColorRequest(val name: String = "", val hex: String? = null)
