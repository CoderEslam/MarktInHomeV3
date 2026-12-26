package com.doubleclick.marktinhome.groups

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
import kotlinx.coroutines.CompletableDeferred

/** Answers every call with the preset result (Loading first, like the real service) and records each request. */
class FakeGroupRepo : GroupRepo {

    // The groups list.
    var groupsResult: (query: String?, page: Int) -> RequestState<ApiPagedResponse<GroupSummary>> =
        { _, _ -> RequestState.Success(ApiPagedResponse()) }
    val groupsRequests = mutableListOf<Pair<String?, Int>>()

    override suspend fun getGroups(query: String?, page: Int, response: (RequestState<ApiPagedResponse<GroupSummary>>) -> Unit) {
        groupsRequests += query to page
        response(RequestState.Loading)
        response(groupsResult(query, page))
    }

    // One group.
    var groupResult: RequestState<ApiBaseResponse<Group>> = RequestState.Success(ApiBaseResponse(data = Group()))
    val groupRequests = mutableListOf<String>()
    val createGroupRequests = mutableListOf<GroupRequest>()
    val updateGroupRequests = mutableListOf<Pair<Long, GroupRequest>>()
    /** Holds the create / update answer until completed (one request in flight). */
    var writeGate: CompletableDeferred<Unit>? = null

    override suspend fun getGroup(id: String, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) {
        groupRequests += id
        response(RequestState.Loading)
        response(groupResult)
    }

    override suspend fun createGroup(request: GroupRequest, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) {
        createGroupRequests += request
        response(RequestState.Loading)
        writeGate?.await()
        response(groupResult)
    }

    override suspend fun updateGroup(id: Long, request: GroupRequest, response: (RequestState<ApiBaseResponse<Group>>) -> Unit) {
        updateGroupRequests += id to request
        response(RequestState.Loading)
        writeGate?.await()
        response(groupResult)
    }

    // The posts.
    var postsResult: (groupId: Long, page: Int) -> RequestState<ApiPagedResponse<Post>> =
        { _, _ -> RequestState.Success(ApiPagedResponse()) }
    val postsRequests = mutableListOf<Pair<Long, Int>>()

    override suspend fun getPosts(groupId: Long, page: Int, response: (RequestState<ApiPagedResponse<Post>>) -> Unit) {
        postsRequests += groupId to page
        response(RequestState.Loading)
        response(postsResult(groupId, page))
    }

    var postResult: RequestState<ApiBaseResponse<Post>> = RequestState.Success(ApiBaseResponse(data = Post()))
    val createPostRequests = mutableListOf<Pair<Long, PostRequest>>()
    val updatePostRequests = mutableListOf<Pair<Long, PostRequest>>()
    var deletePostResult: RequestState<ApiBaseResponse<Unit?>> = RequestState.Success(ApiBaseResponse())
    val deletePostRequests = mutableListOf<Long>()

    override suspend fun getPost(id: Long, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) {
        response(RequestState.Loading)
        response(postResult)
    }

    override suspend fun createPost(groupId: Long, request: PostRequest, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) {
        createPostRequests += groupId to request
        response(RequestState.Loading)
        writeGate?.await()
        response(postResult)
    }

    override suspend fun updatePost(id: Long, request: PostRequest, response: (RequestState<ApiBaseResponse<Post>>) -> Unit) {
        updatePostRequests += id to request
        response(RequestState.Loading)
        writeGate?.await()
        response(postResult)
    }

    override suspend fun deletePost(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        deletePostRequests += id
        response(RequestState.Loading)
        response(deletePostResult)
    }

    // Reactions: null is "removed". The answer may depend on the reaction asked for.
    var reactionResult: RequestState<ApiBaseResponse<ReactionSummary>> =
        RequestState.Success(ApiBaseResponse(data = ReactionSummary()))
    var reactionAnswer: (postId: Long, reaction: Reaction?) -> RequestState<ApiBaseResponse<ReactionSummary>> =
        { _, _ -> reactionResult }
    val reactionRequests = mutableListOf<Pair<Long, Reaction?>>()
    /** Holds every reaction answer until completed. */
    var reactionGate: CompletableDeferred<Unit>? = null

    override suspend fun react(postId: Long, reaction: Reaction, response: (RequestState<ApiBaseResponse<ReactionSummary>>) -> Unit) {
        reactionRequests += postId to reaction
        response(RequestState.Loading)
        reactionGate?.await()
        response(reactionAnswer(postId, reaction))
    }

    override suspend fun removeReaction(postId: Long, response: (RequestState<ApiBaseResponse<ReactionSummary>>) -> Unit) {
        reactionRequests += postId to null
        response(RequestState.Loading)
        reactionGate?.await()
        response(reactionAnswer(postId, null))
    }

    // Comments and replies.
    var commentsResult: (postId: Long, page: Int) -> RequestState<ApiPagedResponse<PostComment>> =
        { _, _ -> RequestState.Success(ApiPagedResponse()) }
    val commentsRequests = mutableListOf<Pair<Long, Int>>()
    var repliesResult: (commentId: Long, page: Int) -> RequestState<ApiPagedResponse<PostComment>> =
        { _, _ -> RequestState.Success(ApiPagedResponse()) }
    val repliesRequests = mutableListOf<Pair<Long, Int>>()
    /** Holds every comments page answer until completed. */
    var commentsGate: CompletableDeferred<Unit>? = null
    /** Holds every replies page answer until completed. */
    var repliesGate: CompletableDeferred<Unit>? = null

    override suspend fun getComments(postId: Long, page: Int, response: (RequestState<ApiPagedResponse<PostComment>>) -> Unit) {
        commentsRequests += postId to page
        response(RequestState.Loading)
        // Read when asked: the server's rows as they were then.
        val result = commentsResult(postId, page)
        commentsGate?.await()
        response(result)
    }

    override suspend fun getReplies(commentId: Long, page: Int, response: (RequestState<ApiPagedResponse<PostComment>>) -> Unit) {
        repliesRequests += commentId to page
        response(RequestState.Loading)
        repliesGate?.await()
        response(repliesResult(commentId, page))
    }

    var addCommentResult: RequestState<ApiBaseResponse<PostComment>> =
        RequestState.Success(ApiBaseResponse(data = PostComment()))
    val addCommentRequests = mutableListOf<Pair<Long, PostCommentRequest>>()
    var deleteCommentResult: RequestState<ApiBaseResponse<Unit?>> = RequestState.Success(ApiBaseResponse())
    val deleteCommentRequests = mutableListOf<Long>()
    /** Holds the add-comment answer until completed. */
    var addCommentGate: CompletableDeferred<Unit>? = null
    /** Holds the delete-comment answer until completed. */
    var deleteCommentGate: CompletableDeferred<Unit>? = null

    override suspend fun addComment(postId: Long, request: PostCommentRequest, response: (RequestState<ApiBaseResponse<PostComment>>) -> Unit) {
        addCommentRequests += postId to request
        response(RequestState.Loading)
        addCommentGate?.await()
        response(addCommentResult)
    }

    override suspend fun deleteComment(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        deleteCommentRequests += id
        response(RequestState.Loading)
        deleteCommentGate?.await()
        response(deleteCommentResult)
    }

    // Comment likes: true is "like", false "unlike".
    var commentLikeResult: RequestState<ApiBaseResponse<CommentLike>> =
        RequestState.Success(ApiBaseResponse(data = CommentLike()))
    /** The answer may depend on the choice sent (true: like). */
    var commentLikeAnswer: (id: Long, like: Boolean) -> RequestState<ApiBaseResponse<CommentLike>> = { _, _ -> commentLikeResult }
    val commentLikeRequests = mutableListOf<Pair<Long, Boolean>>()
    /** Holds every like / unlike answer until completed. */
    var commentLikeGate: CompletableDeferred<Unit>? = null

    override suspend fun likeComment(id: Long, response: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit) {
        commentLikeRequests += id to true
        response(RequestState.Loading)
        commentLikeGate?.await()
        response(commentLikeAnswer(id, true))
    }

    override suspend fun unlikeComment(id: Long, response: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit) {
        commentLikeRequests += id to false
        response(RequestState.Loading)
        commentLikeGate?.await()
        response(commentLikeAnswer(id, false))
    }
}
