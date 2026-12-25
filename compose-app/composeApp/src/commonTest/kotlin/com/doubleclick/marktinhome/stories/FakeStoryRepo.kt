package com.doubleclick.marktinhome.stories

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.story.Story
import com.doubleclick.domain.model.story.StoryUser
import com.doubleclick.domain.model.user.UserRef
import com.doubleclick.domain.repo.StoryRepo
import kotlinx.coroutines.CompletableDeferred

/**
 * Stories kept in memory: `create` adds to my entry, `delete` removes the story. A preset result
 * answers instead when set; a [gate] holds the answer back.
 */
class FakeStoryRepo(var users: List<StoryUser> = emptyList()) : StoryRepo {
    var getResult: RequestState<ApiBaseResponse<List<StoryUser>>>? = null
    var createResult: RequestState<ApiBaseResponse<Story>>? = null
    var deleteResult: RequestState<ApiBaseResponse<Unit?>>? = null
    var gets = 0
    val creates = mutableListOf<String>()
    val deletes = mutableListOf<Long>()
    var deleteGate: CompletableDeferred<Unit>? = null

    override suspend fun getStories(response: (RequestState<ApiBaseResponse<List<StoryUser>>>) -> Unit) {
        gets++
        response(RequestState.Loading)
        response(getResult ?: RequestState.Success(ApiBaseResponse(data = users)))
    }

    override suspend fun create(imageUrl: String, response: (RequestState<ApiBaseResponse<Story>>) -> Unit) {
        creates += imageUrl
        response(RequestState.Loading)
        createResult?.let { return response(it) }
        val story = Story(id = 100L + creates.size, imageUrl = imageUrl, createdAt = "2026-12-25T10:00:00.000Z")
        val mine = users.firstOrNull { it.mine } ?: StoryUser(user = UserRef(id = ME, name = "Me"), mine = true)
        users = listOf(mine.copy(stories = mine.stories + story)) + users.filterNot { it.mine }
        response(RequestState.Success(ApiBaseResponse(data = story)))
    }

    override suspend fun delete(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        deletes += id
        response(RequestState.Loading)
        deleteGate?.await()
        deleteResult?.let { return response(it) }
        users = users.map { user -> user.copy(stories = user.stories.filterNot { it.id == id }) }
            .filter { it.stories.isNotEmpty() }
        response(RequestState.Success(ApiBaseResponse(data = null)))
    }

    companion object {
        const val ME = 1L
        const val A = 2L
        const val B = 3L

        fun story(id: Long) = Story(id = id, imageUrl = "/files/s$id.jpg", createdAt = "2026-12-25T10:00:00.000Z")

        /** Me with stories 11 and 12, A with 21 and 22, B with 31: the backend's order, mine first. */
        fun sample() = listOf(
            StoryUser(UserRef(ME, "Me"), mine = true, stories = listOf(story(11), story(12))),
            StoryUser(UserRef(A, "Ana"), stories = listOf(story(21), story(22))),
            StoryUser(UserRef(B, "Bob"), stories = listOf(story(31)))
        )
    }
}
