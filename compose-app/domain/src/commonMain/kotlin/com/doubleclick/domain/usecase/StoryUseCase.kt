package com.doubleclick.domain.usecase

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.story.Story
import com.doubleclick.domain.model.story.StoryUser
import com.doubleclick.domain.repo.StoryRepo

class StoryUseCase(private val repo: StoryRepo) {

    suspend fun getStories(response: (RequestState<ApiBaseResponse<List<StoryUser>>>) -> Unit) =
        repo.getStories(response)

    suspend fun create(imageUrl: String, response: (RequestState<ApiBaseResponse<Story>>) -> Unit) =
        repo.create(imageUrl, response)

    suspend fun delete(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.delete(id, response)
}
