package com.doubleclick.marktinhome.ui.user.screens.admin.ads

import com.doubleclick.domain.model.catalog.Ad

data class AdminAdsState(
    val ads: List<Ad> = emptyList(),
    /** The first load. */
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    /** The first load failed: the error view with Retry. Resource key or ServerMessage text. */
    val error: String = "",
    /** The id waiting for the "Delete?" answer. */
    val pendingDelete: Long? = null,
    /** The delete is in flight: further taps are ignored. */
    val isDeleting: Boolean = false,
    /** Resource key or ServerMessage text, shown with `getErrorMessage(isError = true)`. */
    val message: String = ""
)
