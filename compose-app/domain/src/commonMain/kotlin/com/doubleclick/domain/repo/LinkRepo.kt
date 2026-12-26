package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.link.ResolvedLink

interface LinkRepo {
    /** Resolves an old Firebase [key] of [kind] to the new numeric id; a 404 means it points to nothing. */
    suspend fun resolve(kind: String, key: String, response: (RequestState<ApiBaseResponse<ResolvedLink>>) -> Unit)
}
