package com.doubleclick.domain.usecase

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.group.CommentLike
import com.doubleclick.domain.model.group.Group
import com.doubleclick.domain.model.group.GroupRequest
import com.doubleclick.domain.model.group.GroupSummary
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.PostComment
import com.doubleclick.domain.model.group.PostCommentRequest
import com.doubleclick.domain.model.group.PostRequest
import com.doubleclick.domain.model.group.Reaction
import com.doubleclick.domain.model.group.ReactionSummary
import com.doubleclick.domain.repo.GroupRepo

class GroupUseCase(private val repo: GroupRepo) {

    suspend fun getGroups(query: String?, page: Int, response: (RequestState<ApiPagedResponse<GroupSummary>>) -> Unit) =
        repo.getGroups(query, page, response)

    suspend fun getGroup(id: String, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) =
        repo.getGroup(id, response)

    suspend fun createGroup(request: GroupRequest, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) =
        repo.createGroup(request, response)

    suspend fun updateGroup(id: Long, request: GroupRequest, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) =
        repo.updateGroup(id, request, response)

    suspend fun getPosts(groupId: Long, page: Int, response: (RequestState<ApiPagedResponse<Post>>) -> Unit) =
        repo.getPosts(groupId, page, response)

    suspend fun getPost(id: Long, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) =
        repo.getPost(id, response)

    suspend fun createPost(groupId: Long, request: PostRequest, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) =
        repo.createPost(groupId, request, response)

    suspend fun updatePost(id: Long, request: PostRequest, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) =
        repo.updatePost(id, request, response)

    suspend fun deletePost(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.deletePost(id, response)

    suspend fun react(postId: Long, reaction: Reaction, response: (RequestState<ApiBaseResponse<ReactionSummary>>) -> Unit) =
        repo.react(postId, reaction, response)

    suspend fun removeReaction(postId: Long, response: (RequestState<ApiBaseResponse<ReactionSummary>>) -> Unit) =
        repo.removeReaction(postId, response)

    suspend fun getComments(postId: Long, page: Int, response: (RequestState<ApiPagedResponse<PostComment>>) -> Unit) =
        repo.getComments(postId, page, response)

    suspend fun getReplies(commentId: Long, page: Int, response: (RequestState<ApiPagedResponse<PostComment>>) -> Unit) =
        repo.getReplies(commentId, page, response)

    suspend fun addComment(postId: Long, request: PostCommentRequest, response: (RequestState<ApiBaseResponse<PostComment>>) -> Unit) =
        repo.addComment(postId, request, response)

    suspend fun deleteComment(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.deleteComment(id, response)

    suspend fun likeComment(id: Long, response: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit) =
        repo.likeComment(id, response)

    suspend fun unlikeComment(id: Long, response: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit) =
        repo.unlikeComment(id, response)
}
