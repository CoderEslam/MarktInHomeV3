package com.doubleclick.marktinhome.ui.user.screens.chat.users

import com.doubleclick.domain.model.chat.ChatUser

data class ChatUsersState(
    /** The search text as typed; the list follows it after a short pause. */
    val query: String = "",
    val items: List<ChatUser> = emptyList(),
    val page: Int = 0,
    val lastPage: Int = 1,
    val total: Int = 0,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    /** The first page failed and there is nothing to show: the full error view. */
    val error: String = "",
    /** The next page failed: rows stay, the footer offers a retry. */
    val loadMoreError: String = ""
) {
    val hasMore: Boolean get() = page in 1 until lastPage
}
