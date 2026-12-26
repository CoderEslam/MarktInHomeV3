package com.doubleclick.marktinhome.admin

import com.doubleclick.data.remote.AdminCatalogApiService
import com.doubleclick.data.remote.CatalogApiService
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.catalog.AdRequest
import com.doubleclick.domain.model.catalog.CategoryRequest
import com.doubleclick.domain.model.catalog.ChildCategoryRequest
import com.doubleclick.domain.model.catalog.TrademarkRequest
import com.doubleclick.marktinhome.contract.MockApi
import com.doubleclick.marktinhome.contract.Sent
import com.doubleclick.marktinhome.contract.states
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/** The admin catalog endpoints as the Spring backend serves them (AdminCatalogController). */
class AdminContractTest {

    private fun api() = MockApi(json = """{"status":"success","data":{"id":5,"name":"X","text":"t","imageUrl":null},"message":""}""")

    private fun Sent.json() = Json.parseToJsonElement(body!!).jsonObject

    @Test
    fun adminPathsAndMethods() = runTest {
        val api = api()
        val s = AdminCatalogApiService(api.client)
        val ignore: (RequestState<*>) -> Unit = {}

        s.createCategory(CategoryRequest("Home", null, 3), ignore)
        assertEquals("POST admin/categories", api.last.method + " " + api.last.path)
        assertEquals(JsonPrimitive("Home"), api.last.json()["name"])
        assertEquals(JsonNull, api.last.json()["imageUrl"])
        assertEquals(JsonPrimitive(3), api.last.json()["sortOrder"])
        s.updateCategory(5, CategoryRequest("Home", "/files/c.jpg", 4), ignore)
        assertEquals("PUT admin/categories/5", api.last.method + " " + api.last.path)
        s.deleteCategory(5, ignore)
        assertEquals("DELETE admin/categories/5", api.last.method + " " + api.last.path)

        s.createChildCategory(ChildCategoryRequest(1, "Lights", null), ignore)
        assertEquals("POST admin/child-categories", api.last.method + " " + api.last.path)
        assertEquals(JsonPrimitive(1), api.last.json()["parentId"])
        s.updateChildCategory(5, ChildCategoryRequest(1, "Lights", null), ignore)
        assertEquals("PUT admin/child-categories/5", api.last.method + " " + api.last.path)
        s.deleteChildCategory(5, ignore)
        assertEquals("DELETE admin/child-categories/5", api.last.method + " " + api.last.path)

        s.createTrademark(TrademarkRequest("Brand", null), ignore)
        assertEquals("POST admin/trademarks", api.last.method + " " + api.last.path)
        s.updateTrademark(5, TrademarkRequest("Brand", "/files/b.jpg"), ignore)
        assertEquals("PUT admin/trademarks/5", api.last.method + " " + api.last.path)
        s.deleteTrademark(5, ignore)
        assertEquals("DELETE admin/trademarks/5", api.last.method + " " + api.last.path)

        s.createAd(AdRequest("Sale", "/files/a.jpg"), ignore)
        assertEquals("POST admin/ads", api.last.method + " " + api.last.path)
        assertEquals(JsonPrimitive("/files/a.jpg"), api.last.json()["imageUrl"])
        s.updateAd(5, AdRequest(null, "/files/a.jpg"), ignore)
        assertEquals("PUT admin/ads/5", api.last.method + " " + api.last.path)
        assertEquals(JsonNull, api.last.json()["text"])
        s.deleteAd(5, ignore)
        assertEquals("DELETE admin/ads/5", api.last.method + " " + api.last.path)
        assertEquals(12, api.sent.size)
    }

    @Test
    fun publicListsAreReadFromTheCatalogPaths() = runTest {
        val api = MockApi(json = """{"status":"success","data":[{"id":1,"name":"Brand","text":"Sale","imageUrl":"/files/a.jpg"}],"message":""}""")
        val catalog = CatalogApiService(api.client)
        val brands = states<com.doubleclick.domain.ApiBaseResponse<List<com.doubleclick.domain.model.catalog.Trademark>>> { catalog.getTrademarks(it) }
        assertEquals("GET trademarks", api.last.method + " " + api.last.path)
        assertEquals("Brand", (brands.last() as RequestState.Success).data.data!!.single().name)
        val ads = states<com.doubleclick.domain.ApiBaseResponse<List<com.doubleclick.domain.model.catalog.Ad>>> { catalog.getAds(it) }
        assertEquals("GET ads", api.last.method + " " + api.last.path)
        assertEquals("Sale", (ads.last() as RequestState.Success).data.data!!.single().text)
    }

    @Test
    fun forbiddenIs403State() = runTest {
        val api = MockApi(HttpStatusCode.Forbidden, """{"status":"error","data":null,"message":"Only admins can do this."}""")
        val seen = states<com.doubleclick.domain.ApiBaseResponse<Unit?>> { AdminCatalogApiService(api.client).deleteAd(1, it) }
        val error = seen.last() as RequestState.Error
        assertEquals(StatusCode.Forbidden, error.code)
        assertEquals("Only admins can do this.", ServerMessage.unwrap(error.message))
    }

    @Test
    fun inUseIs409WithTheServerMessage() = runTest {
        val api = MockApi(HttpStatusCode.Conflict, """{"status":"error","data":null,"message":"This category still has products."}""")
        val seen = states<com.doubleclick.domain.ApiBaseResponse<Unit?>> { AdminCatalogApiService(api.client).deleteCategory(1, it) }
        val error = seen.last() as RequestState.Error
        assertEquals(StatusCode.Conflict, error.code)
        assertEquals("This category still has products.", ServerMessage.unwrap(error.message))
    }
}
