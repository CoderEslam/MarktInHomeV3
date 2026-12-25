package com.doubleclick.marktinhome.ui.user

import com.doubleclick.domain.model.catalog.ParentCategory

data class MainState(
    val categories: List<ParentCategory> = emptyList(),
    /** The categories could not be loaded: the drawer shows it with a retry. */
    val error: String = ""
)
