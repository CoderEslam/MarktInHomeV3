package com.doubleclick.data.repo

import com.doubleclick.data.remote.GroupApiService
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

class GroupRepoImpl(private val apiService: GroupApiService) : GroupRepo {

    override suspend fun getGroups(query: String?, page: Int, response: (RequestState<ApiPagedResponse<GroupSummary>>) -> Unit) =
        apiService.getGroups(query, page, response)

    override suspend fun getGroup(id: String, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) =
        apiService.getGroup(id, response)

    override suspend fun createGroup(request: GroupRequest, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) =
        apiService.createGroup(request, response)

    override suspend fun updateGroup(id: Long, request: GroupRequest, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) =
        apiService.updateGroup(id, request, response)

    override suspend fun getPosts(groupId: Long, page: Int, response: (RequestState<ApiPagedResponse<Post>>) -> Unit) =
        apiService.getPosts(groupId, page, response)

    override suspend fun getPost(id: Long, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) =
        apiService.getPost(id, response)

    override suspend fun createPost(groupId: Long, request: PostRequest, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) =
        apiService.createPost(groupId, request, response)

    override suspend fun updatePost(id: Long, request: PostRequest, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) =
        apiService.updatePost(id, request, response)

    override suspend fun deletePost(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.deletePost(id, response)

    override suspend fun react(postId: Long, reaction: Reaction, response: (RequestState<ApiBaseResponse<ReactionSummary>>) -> Unit) =
        apiService.react(postId, reaction, response)

    override suspend fun removeReaction(postId: Long, response: (RequestState<ApiBaseResponse<ReactionSummary>>) -> Unit) =
        apiService.removeReaction(postId, response)

    override suspend fun getComments(postId: Long, page: Int, response: (RequestState<ApiPagedResponse<PostComment>>) -> Unit) =
        apiService.getComments(postId, page, response)

    override suspend fun getReplies(commentId: Long, page: Int, response: (RequestState<ApiPagedResponse<PostComment>>) -> Unit) =
        apiService.getReplies(commentId, page, response)

    override suspend fun addComment(postId: Long, request: PostCommentRequest, response: (RequestState<ApiBaseResponse<PostComment>>) -> Unit) =
        apiService.addComment(postId, request, response)

    override suspend fun deleteComment(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.deleteComment(id, response)

    override suspend fun likeComment(id: Long, response: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit) =
        apiService.likeComment(id, response)

    override suspend fun unlikeComment(id: Long, response: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit) =
        apiService.unlikeComment(id, response)
}
