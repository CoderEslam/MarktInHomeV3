package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.deleteApiResponseSync
import com.doubleclick.data.getApiResponseSync
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.story.CreateStoryRequest
import com.doubleclick.domain.model.story.Story
import com.doubleclick.domain.model.story.StoryUser
import io.ktor.client.HttpClient

class StoryApiService(private val client: HttpClient) {

    suspend fun getStories(response: (RequestState<ApiBaseResponse<List<StoryUser>>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<List<StoryUser>>>(Constants.STORIES))
    }

    suspend fun create(imageUrl: String, response: (RequestState<ApiBaseResponse<Story>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.postApiResponseSync<CreateStoryRequest, ApiBaseResponse<Story>>(Constants.STORIES, CreateStoryRequest(imageUrl))
        )
    }

    suspend fun delete(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<Unit?>>("${Constants.STORIES}/$id"))
    }
}
