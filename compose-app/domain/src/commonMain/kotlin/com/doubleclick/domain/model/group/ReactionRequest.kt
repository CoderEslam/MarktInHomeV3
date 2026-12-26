package com.doubleclick.domain.model.group

import kotlinx.serialization.Serializable

/** Body of `PUT posts/{id}/reaction`. */
@Serializable
data class ReactionRequest(val reaction: Reaction)
