package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class Rating(val avgRating: Double = 0.0, val ratingCount: Int = 0, val myRating: Int? = null)

@Serializable
data class RateRequest(val stars: Int)
