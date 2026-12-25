package com.doubleclick.domain.usecase

import com.doubleclick.domain.model.chat.Conversation

/** My conversations (`GET conversations`); there is no filter, so the query is [Unit]. */
class ConversationsPager(chatUseCase: ChatUseCase) : Pager<Unit, Conversation>(
    idOf = { it.id },
    fetch = { _, page, response -> chatUseCase.getConversations(page, response) }
)
