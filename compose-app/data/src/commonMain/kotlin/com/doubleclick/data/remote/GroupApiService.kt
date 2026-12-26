package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.deleteApiResponseSync
import com.doubleclick.data.getApiResponseSync
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.data.putApiResponseSync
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
import com.doubleclick.domain.model.group.ReactionRequest
import com.doubleclick.domain.model.group.ReactionSummary
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter

private const val PER_PAGE = 20

class GroupApiService(private val client: HttpClient) {

    suspend fun getGroups(query: String?, page: Int, response: (RequestState<ApiPagedResponse<GroupSummary>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiPagedResponse<GroupSummary>>(Constants.GROUPS) {
            // parameter() skips nulls: no query means every group.
            parameter("query", query?.trim()?.ifEmpty { null })
            parameter("page", page)
            parameter("perPage", PER_PAGE)
        })
    }

    suspend fun getGroup(id: String, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<Group>>("${Constants.GROUPS}/$id"))
    }

    suspend fun createGroup(request: GroupRequest, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<GroupRequest, ApiBaseResponse<Group>>(Constants.GROUPS, request))
    }

    suspend fun updateGroup(id: Long, request: GroupRequest, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) {
        response(RequestState.Loading)
        response(client.putApiResponseSync<GroupRequest, ApiBaseResponse<Group>>("${Constants.GROUPS}/$id", request))
    }

    suspend fun getPosts(groupId: Long, page: Int, response: (RequestState<ApiPagedResponse<Post>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiPagedResponse<Post>>("${Constants.GROUPS}/$groupId/posts") {
            parameter("page", page)
            parameter("perPage", PER_PAGE)
        })
    }

    suspend fun getPost(id: Long, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<Post>>("${Constants.POSTS}/$id"))
    }

    suspend fun createPost(groupId: Long, request: PostRequest, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.postApiResponseSync<PostRequest, ApiBaseResponse<Post>>("${Constants.GROUPS}/$groupId/posts", request)
        )
    }

    suspend fun updatePost(id: Long, request: PostRequest, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) {
        response(RequestState.Loading)
        response(client.putApiResponseSync<PostRequest, ApiBaseResponse<Post>>("${Constants.POSTS}/$id", request))
    }

    suspend fun deletePost(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<Unit?>>("${Constants.POSTS}/$id"))
    }

    suspend fun react(postId: Long, reaction: Reaction, response: (RequestState<ApiBaseResponse<ReactionSummary>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.putApiResponseSync<ReactionRequest, ApiBaseResponse<ReactionSummary>>(
                "${Constants.POSTS}/$postId/reaction",
                ReactionRequest(reaction)
            )
        )
    }

    suspend fun removeReaction(postId: Long, response: (RequestState<ApiBaseResponse<ReactionSummary>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<ReactionSummary>>("${Constants.POSTS}/$postId/reaction"))
    }

    suspend fun getComments(postId: Long, page: Int, response: (RequestState<ApiPagedResponse<PostComment>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiPagedResponse<PostComment>>("${Constants.POSTS}/$postId/comments") {
            parameter("page", page)
            parameter("perPage", PER_PAGE)
        })
    }

    suspend fun getReplies(commentId: Long, page: Int, response: (RequestState<ApiPagedResponse<PostComment>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiPagedResponse<PostComment>>("${Constants.COMMENTS}/$commentId/replies") {
            parameter("page", page)
            parameter("perPage", PER_PAGE)
        })
    }

    suspend fun addComment(postId: Long, request: PostCommentRequest, response: (RequestState<ApiBaseResponse<PostComment>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.postApiResponseSync<PostCommentRequest, ApiBaseResponse<PostComment>>(
                "${Constants.POSTS}/$postId/comments",
                request
            )
        )
    }

    suspend fun deleteComment(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<Unit?>>("${Constants.COMMENTS}/$id"))
    }

    suspend fun likeComment(id: Long, response: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit) {
        response(RequestState.Loading)
        response(client.putApiResponseSync<ApiBaseResponse<CommentLike>>("${Constants.COMMENTS}/$id/like"))
    }

    suspend fun unlikeComment(id: Long, response: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<CommentLike>>("${Constants.COMMENTS}/$id/like"))
    }
}
