package com.doubleclick.domain.model.upload

import kotlinx.serialization.Serializable

/** What `POST uploads` answers: the stored file, whose [url] (`/files/...`) goes into an `imageUrl`. */
@Serializable
data class Upload(
    val id: Long = 0,
    val url: String = "",
    val contentType: String = "",
    val sizeBytes: Long = 0
)
