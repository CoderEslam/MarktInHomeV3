package com.doubleclick.domain.model.group

import kotlinx.serialization.Serializable

/** A post's reactions after I reacted or took mine back; [myReaction] is null when I have none. */
@Serializable
data class ReactionSummary(
    val reactionCount: Int = 0,
    val myReaction: Reaction? = null
)
