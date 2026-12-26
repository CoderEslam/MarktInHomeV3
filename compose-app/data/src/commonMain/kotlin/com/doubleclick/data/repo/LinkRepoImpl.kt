package com.doubleclick.data.repo

import com.doubleclick.data.remote.LinkApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.link.ResolvedLink
import com.doubleclick.domain.repo.LinkRepo

class LinkRepoImpl(private val apiService: LinkApiService) : LinkRepo {

    override suspend fun resolve(kind: String, key: String, response: (RequestState<ApiBaseResponse<ResolvedLink>>) -> Unit) =
        apiService.resolve(kind, key, response)
}
