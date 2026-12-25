package com.doubleclick.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The backend's paged envelope: `data` is the list for this page, `meta` says where it sits. */
@Serializable
data class ApiPagedResponse<T>(
    val status: String = "",
    val data: List<T> = emptyList(),
    val message: String = "",
    val meta: PageMeta = PageMeta()
)

@Serializable
data class PageMeta(
    @SerialName("current_page") val currentPage: Int = 1,
    @SerialName("per_page") val perPage: Int = 20,
    val total: Int = 0,
    @SerialName("last_page") val lastPage: Int = 1
)
