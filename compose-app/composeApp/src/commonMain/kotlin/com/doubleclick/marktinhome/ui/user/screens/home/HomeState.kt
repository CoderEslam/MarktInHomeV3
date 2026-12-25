package com.doubleclick.marktinhome.ui.user.screens.home

import com.doubleclick.domain.model.catalog.Home

data class HomeState(
    val home: Home? = null,
    /**
     * First load or Retry with nothing to show yet: the skeleton is drawn. True from the start:
     * Glint's AutoSkeleton only blocks out the content when it is loading from its first
     * composition (switching loading on later left the sample content visible).
     */
    val isLoading: Boolean = true,
    /** Pull to refresh over data already on screen. */
    val isRefreshing: Boolean = false,
    /** The load failed and there is nothing to show: the full error view. */
    val error: String = "",
    /** A refresh failed while the home is shown: kept on screen, the error is a snackbar. */
    val message: String = ""
)
