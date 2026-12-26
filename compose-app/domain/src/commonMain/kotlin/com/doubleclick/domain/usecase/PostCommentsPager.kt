package com.doubleclick.domain.usecase

import com.doubleclick.domain.model.group.PostComment

/** A post's top-level comments (`GET posts/{id}/comments`); the query is the post id. */
class PostCommentsPager(groupUseCase: GroupUseCase) : Pager<Long, PostComment>(
    idOf = { it.id },
    fetch = { postId, page, response -> groupUseCase.getComments(postId, page, response) }
)
