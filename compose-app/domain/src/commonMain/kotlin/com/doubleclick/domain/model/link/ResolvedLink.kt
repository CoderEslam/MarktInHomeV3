package com.doubleclick.domain.model.link

import kotlinx.serialization.Serializable

/** `GET links/{kind}/{key}`: what an old Firebase key points to now (kind is user, product, group or post). */
@Serializable
data class ResolvedLink(
    val kind: String,
    val id: Long
)
