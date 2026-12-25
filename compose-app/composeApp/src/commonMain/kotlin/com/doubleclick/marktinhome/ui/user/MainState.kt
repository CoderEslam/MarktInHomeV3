package com.doubleclick.marktinhome.ui.user

import com.doubleclick.domain.model.catalog.ParentCategory

data class MainState(
    val categories: List<ParentCategory> = emptyList()
)
