package com.doubleclick.domain.usecase

import com.doubleclick.domain.model.chat.ChatUser

/** People to chat with (`GET users`) for one search text; "" lists everyone. */
class ChatUsersPager(chatUseCase: ChatUseCase) : Pager<String, ChatUser>(
    idOf = { it.id },
    fetch = { query, page, response -> chatUseCase.getUsers(query, page, response) }
)
