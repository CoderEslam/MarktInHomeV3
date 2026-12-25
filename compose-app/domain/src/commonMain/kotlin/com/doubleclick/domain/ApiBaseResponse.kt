package com.doubleclick.domain

import kotlinx.serialization.Serializable

@Serializable
data class ApiBaseResponse<T>(
    val status: String = "",
    val data: T? = null,
    val message: String = ""
)