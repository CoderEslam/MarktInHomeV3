package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class HomeSection(
    val category: NamedRef = NamedRef(),
    val products: List<ProductSummary> = emptyList()
)
