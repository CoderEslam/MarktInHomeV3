package com.doubleclick.data.repo

import com.doubleclick.data.remote.StoryApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.story.Story
import com.doubleclick.domain.model.story.StoryUser
import com.doubleclick.domain.repo.StoryRepo

class StoryRepoImpl(private val apiService: StoryApiService) : StoryRepo {

    override suspend fun getStories(response: (RequestState<ApiBaseResponse<List<StoryUser>>>) -> Unit) =
        apiService.getStories(response)

    override suspend fun create(imageUrl: String, response: (RequestState<ApiBaseResponse<Story>>) -> Unit) =
        apiService.create(imageUrl, response)

    override suspend fun delete(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.delete(id, response)
}
