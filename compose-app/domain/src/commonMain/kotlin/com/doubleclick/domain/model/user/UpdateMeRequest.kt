package com.doubleclick.domain.model.user

import kotlinx.serialization.Serializable

/** Body of `PUT me`: the whole editable profile is sent every time. */
@Serializable
data class UpdateMeRequest(
    val name: String,
    val phone: String? = null,
    val address: String? = null,
    val imageUrl: String? = null
)
