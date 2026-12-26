package com.doubleclick.marktinhome.dashboard

import com.doubleclick.data.remote.DashboardApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.dashboard.Dashboard
import com.doubleclick.marktinhome.contract.MockApi
import com.doubleclick.marktinhome.contract.states
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** `GET dashboard` as the Spring backend serves it (DashboardDto). */
class DashboardContractTest {

    private val months = (1..12).joinToString(",") { """{"month":$it,"orders":${it % 3},"sales":${it * 10}.5}""" }

    private val body = """
        {"status":"success","data":{"year":2026,"month":12,"years":[2025,2026],"totalSales":1234.5,"totalOrders":9,
        "yearSales":800.25,"yearOrders":5,"months":[$months],
        "days":[{"day":1,"orders":2,"sales":50.0},{"day":26,"orders":1,"sales":10.5}],
        "locations":[{"orderId":3,"latitude":30.04,"longitude":31.23,"address":null,"recipientName":"Ana"}]},"message":""}
    """.trimIndent()

    @Test
    fun dashboardSendsTzAndParses() = runTest {
        val api = MockApi(json = body)
        val seen = states<ApiBaseResponse<Dashboard>> { DashboardApiService(api.client).getDashboard(2026, 12, "Africa/Cairo", it) }

        assertEquals("GET", api.last.method)
        assertEquals("dashboard", api.last.path)
        assertEquals("year=2026&month=12&tz=Africa%2FCairo", api.last.query)
        assertEquals(RequestState.Loading, seen[0])
        val d = (seen.last() as RequestState.Success).data.data!!
        assertEquals(12, d.months.size)
        assertEquals(10.5, d.months[0].sales)
        assertEquals(listOf(2025, 2026), d.years)
        assertEquals(1234.5, d.totalSales)
        assertEquals(9, d.totalOrders)
        assertEquals(800.25, d.yearSales)
        assertEquals(5, d.yearOrders)
        assertEquals(listOf(1, 26), d.days.map { it.day })
        assertEquals(30.04, d.locations.single().latitude)
        assertNull(d.locations.single().address)
        assertEquals("Ana", d.locations.single().recipientName)
    }

    @Test
    fun noYearOrMonthSendsOnlyTz() = runTest {
        val api = MockApi(json = body)
        states<ApiBaseResponse<Dashboard>> { DashboardApiService(api.client).getDashboard(null, null, "UTC", it) }
        assertEquals("tz=UTC", api.last.query)
    }
}
