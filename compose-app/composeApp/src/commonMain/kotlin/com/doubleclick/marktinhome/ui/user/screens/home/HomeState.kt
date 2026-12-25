package com.doubleclick.marktinhome.ui.user.screens.home

import com.doubleclick.domain.model.catalog.Home

data class HomeState(
    val home: Home? = null,
    /** First load or Retry with nothing to show yet: the skeleton is drawn. */
    val isLoading: Boolean = false,
    /** Pull to refresh over data already on screen. */
    val isRefreshing: Boolean = false,
    /** A string-resource key or a ServerMessage-marked text; show it with getErrorMessage(true). */
    val error: String = ""
)
