package com.doubleclick.domain.model.cart

import kotlinx.serialization.Serializable

/** Body of `PUT cart/{itemId}`: [quantity] is 1..99 (0 is a 422; use remove instead). */
@Serializable
data class UpdateCartRequest(val quantity: Int)
