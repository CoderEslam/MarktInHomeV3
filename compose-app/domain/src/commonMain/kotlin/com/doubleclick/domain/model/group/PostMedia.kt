package com.doubleclick.domain.model.group

import kotlinx.serialization.Serializable

/** One photo or video of a [Post]: 1 to 10 photos, or exactly one video. */
@Serializable
data class PostMedia(
    val url: String = "",
    val type: PostMediaType = PostMediaType.IMAGE
)
