package com.doubleclick.marktinhome.contract

import com.doubleclick.data.json
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Contract tests between the Compose client and the Spring backend envelope. */
class ApiContractTest {

    @Serializable
    private data class UserRef(val id: Long = 0, val name: String = "")

    private val json = json()

    @Test
    fun decodesEnvelope() {
        val body = """{"status":"success","data":{"id":1,"name":"A"},"message":""}"""
        val decoded = json.decodeFromString(ApiBaseResponse.serializer(UserRef.serializer()), body)
        assertNotNull(decoded.data)
        assertEquals("A", decoded.data?.name)
    }

    @Test
    fun decodesPagedMeta() {
        val body = """{"status":"success","data":[{"id":1}],"message":"","meta":{"current_page":2,"per_page":20,"total":41,"last_page":3}}"""
        val decoded = json.decodeFromString(ApiPagedResponse.serializer(UserRef.serializer()), body)
        assertEquals(3, decoded.meta.lastPage)
        assertEquals(2, decoded.meta.currentPage)
        assertEquals(1, decoded.data.size)
    }
}
