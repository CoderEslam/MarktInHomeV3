package com.doubleclick.domain.model.group

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A reaction to a [Post], in the picker's order; the names are the backend's. A value this app does
 * not know yet (a newer backend) is read as no reaction: the `myReaction` fields default to null, and
 * the client's `coerceInputValues` turns an unknown enum value into that default.
 */
@Serializable
enum class Reaction {
    @SerialName("LIKE") LIKE,
    @SerialName("LOVE") LOVE,
    @SerialName("HAHA") HAHA,
    @SerialName("WOW") WOW,
    @SerialName("SAD") SAD,
    @SerialName("ANGRY") ANGRY
}
