package com.doubleclick.domain.model.group

import kotlinx.serialization.Serializable

/**
 * One photo or video of a [Post]: 1 to 10 photos, or exactly one video. A type this app does not know
 * is read as [PostMediaType.UNKNOWN] (the default, with the client's `coerceInputValues`).
 */
@Serializable
data class PostMedia(
    val url: String = "",
    val type: PostMediaType = PostMediaType.UNKNOWN
)
