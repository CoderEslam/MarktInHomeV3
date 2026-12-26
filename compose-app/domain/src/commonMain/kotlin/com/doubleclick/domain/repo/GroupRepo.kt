package com.doubleclick.domain.repo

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

/** Groups, their posts, reactions and comments. Only [getGroup] takes an old Firebase key too; every other id is numeric. */
interface GroupRepo {
    /** Every group when [query] is null or blank; otherwise the groups whose name matches. */
    suspend fun getGroups(query: String?, page: Int, response: (RequestState<ApiPagedResponse<GroupSummary>>) -> Unit)

    /** [id] is the numeric id or an old Firebase key. */
    suspend fun getGroup(id: String, response: (RequestState<ApiBaseResponse<Group>>) -> Unit)

    suspend fun createGroup(request: GroupRequest, response: (RequestState<ApiBaseResponse<Group>>) -> Unit)

    /** Only the owner. */
    suspend fun updateGroup(id: Long, request: GroupRequest, response: (RequestState<ApiBaseResponse<Group>>) -> Unit)

    /** The group's feed, the newest first. */
    suspend fun getPosts(groupId: Long, page: Int, response: (RequestState<ApiPagedResponse<Post>>) -> Unit)

    suspend fun getPost(id: Long, response: (RequestState<ApiBaseResponse<Post>>) -> Unit)

    suspend fun createPost(groupId: Long, request: PostRequest, response: (RequestState<ApiBaseResponse<Post>>) -> Unit)

    /** Only the author. */
    suspend fun updatePost(id: Long, request: PostRequest, response: (RequestState<ApiBaseResponse<Post>>) -> Unit)

    /** The author or the group's owner. */
    suspend fun deletePost(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)

    /** Sets my reaction, replacing the one I had. */
    suspend fun react(postId: Long, reaction: Reaction, response: (RequestState<ApiBaseResponse<ReactionSummary>>) -> Unit)

    suspend fun removeReaction(postId: Long, response: (RequestState<ApiBaseResponse<ReactionSummary>>) -> Unit)

    /** The post's top-level comments, the oldest first. */
    suspend fun getComments(postId: Long, page: Int, response: (RequestState<ApiPagedResponse<PostComment>>) -> Unit)

    suspend fun getReplies(commentId: Long, page: Int, response: (RequestState<ApiPagedResponse<PostComment>>) -> Unit)

    /** A comment, or a reply when the request names its parent. */
    suspend fun addComment(postId: Long, request: PostCommentRequest, response: (RequestState<ApiBaseResponse<PostComment>>) -> Unit)

    suspend fun deleteComment(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)

    suspend fun likeComment(id: Long, response: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit)

    suspend fun unlikeComment(id: Long, response: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit)
}
