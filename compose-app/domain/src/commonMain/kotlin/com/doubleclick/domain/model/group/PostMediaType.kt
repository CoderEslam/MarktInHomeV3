package com.doubleclick.domain.model.group

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a [PostMedia] is; the names are the backend's. */
@Serializable
enum class PostMediaType {
    @SerialName("IMAGE") IMAGE,
    @SerialName("VIDEO") VIDEO,

    /** A type this app does not know yet (a newer backend): unknown values are coerced to it, never sent. */
    @SerialName("UNKNOWN") UNKNOWN
}
