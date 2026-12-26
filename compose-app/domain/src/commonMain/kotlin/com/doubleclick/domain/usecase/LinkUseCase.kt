package com.doubleclick.domain.usecase

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.link.ResolvedLink
import com.doubleclick.domain.repo.LinkRepo

class LinkUseCase(private val repo: LinkRepo) {

    suspend fun resolve(kind: String, key: String, response: (RequestState<ApiBaseResponse<ResolvedLink>>) -> Unit) =
        repo.resolve(kind, key, response)
}
