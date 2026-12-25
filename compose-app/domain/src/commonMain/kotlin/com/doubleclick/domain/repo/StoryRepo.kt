package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.story.Story
import com.doubleclick.domain.model.story.StoryUser

interface StoryRepo {
    /** My stories and those of the people I chat with. */
    suspend fun getStories(response: (RequestState<ApiBaseResponse<List<StoryUser>>>) -> Unit)

    /** [imageUrl] is an upload's url. */
    suspend fun create(imageUrl: String, response: (RequestState<ApiBaseResponse<Story>>) -> Unit)

    suspend fun delete(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)
}
