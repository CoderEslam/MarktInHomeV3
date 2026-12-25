package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class NamedRef(val id: Long = 0, val name: String = "")
