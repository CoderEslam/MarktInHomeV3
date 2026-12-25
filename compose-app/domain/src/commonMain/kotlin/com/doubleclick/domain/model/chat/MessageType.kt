package com.doubleclick.domain.model.chat

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a [Message] carries; the names are the backend's. */
@Serializable
enum class MessageType {
    @SerialName("TEXT") TEXT,
    @SerialName("IMAGE") IMAGE,
    @SerialName("VIDEO") VIDEO,
    @SerialName("VOICE") VOICE,
    @SerialName("FILE") FILE,
    @SerialName("CONTACT") CONTACT,
    @SerialName("LOCATION") LOCATION,

    /** A type this app does not know yet (a newer backend): unknown values are coerced to it. */
    @SerialName("UNKNOWN") UNKNOWN
}
