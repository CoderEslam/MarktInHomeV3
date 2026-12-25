package com.doubleclick.domain.model.chat

import kotlinx.serialization.Serializable

/** A shared contact: a CONTACT [Message] carries it as JSON in its body. */
@Serializable
data class ContactCard(
    val name: String = "",
    val phone: String = ""
)
