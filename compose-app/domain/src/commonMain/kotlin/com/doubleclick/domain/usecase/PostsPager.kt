package com.doubleclick.domain.usecase

import com.doubleclick.domain.model.group.Post

/**
 * A group's feed (`GET groups/{id}/posts`); the query is the group id. The feed is paged by offset,
 * newest first, so a post created meanwhile shifts the pages: [Pager] drops the repeated rows by id.
 */
class PostsPager(groupUseCase: GroupUseCase) : Pager<Long, Post>(
    idOf = { it.id },
    fetch = { groupId, page, response -> groupUseCase.getPosts(groupId, page, response) }
)
