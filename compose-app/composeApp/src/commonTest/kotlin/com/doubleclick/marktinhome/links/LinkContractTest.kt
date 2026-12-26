package com.doubleclick.marktinhome.links

import com.doubleclick.data.remote.LinkApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.link.ResolvedLink
import com.doubleclick.marktinhome.contract.MockApi
import com.doubleclick.marktinhome.contract.states
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** `GET links/{kind}/{key}` as the Spring backend serves it (LinkController). */
class LinkContractTest {

    @Test
    fun resolveReadsKindAndId() = runTest {
        val api = MockApi(json = """{"status":"success","data":{"kind":"group","id":7},"message":""}""")
        val seen = states<ApiBaseResponse<ResolvedLink>> { LinkApiService(api.client).resolve("group", "uidA:1650000000000", it) }

        assertEquals("GET", api.last.method)
        assertEquals("links/group/uidA:1650000000000", api.last.path)
        assertEquals(RequestState.Loading, seen[0])
        assertEquals(ResolvedLink("group", 7), (seen[1] as RequestState.Success).data.data)
    }

    @Test
    fun goneIs404() = runTest {
        val api = MockApi(
            HttpStatusCode.NotFound,
            """{"status":"error","data":null,"message":"This link doesn't point to anything in MarktInHome."}"""
        )
        val seen = states<ApiBaseResponse<ResolvedLink>> { LinkApiService(api.client).resolve("product", "-Nabc_12", it) }

        assertEquals("links/product/-Nabc_12", api.last.path)
        val error = assertIs<RequestState.Error>(seen[1])
        assertEquals(StatusCode.NotFound, error.code)
        assertEquals("This link doesn't point to anything in MarktInHome.", error.serverMessage)
    }
}
