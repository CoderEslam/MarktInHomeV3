package com.doubleclick.domain.model.story

import kotlinx.serialization.Serializable

/** Body of `POST stories`: the url of an image already uploaded. */
@Serializable
data class CreateStoryRequest(
    val imageUrl: String
)
