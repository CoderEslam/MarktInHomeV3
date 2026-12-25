package com.doubleclick.marktinhome.ui.user.screens.product.comments

import com.doubleclick.domain.model.catalog.Comment

const val COMMENT_MAX_LENGTH = 1000

data class CommentsState(
    val items: List<Comment> = emptyList(),
    val page: Int = 0,
    val lastPage: Int = 1,
    val total: Int = 0,
    // True from the start: the skeleton only shows when loading is true from the first composition.
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String = "",
    val loadMoreError: String = "",
    val body: String = "",
    val isSending: Boolean = false,
    val message: String = ""
) {
    val hasMore: Boolean get() = page in 1 until lastPage
    val canSend: Boolean get() = body.isNotBlank() && !isSending
}
