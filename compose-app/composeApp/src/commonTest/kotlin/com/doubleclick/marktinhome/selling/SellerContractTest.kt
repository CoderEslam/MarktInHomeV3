package com.doubleclick.marktinhome.selling

import com.doubleclick.data.remote.SellerApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.catalog.ColorRequest
import com.doubleclick.domain.model.catalog.MyProduct
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.ProductRequest
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.model.user.isAdmin
import com.doubleclick.marktinhome.contract.MockApi
import com.doubleclick.marktinhome.contract.states
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** The selling endpoints as the Spring backend serves them (SellerProductController). */
class SellerContractTest {

    private val detail = """
        {"status":"success","data":{"id":9,"name":"Lamp","descriptionHtml":"<b>Nice</b>","price":10.5,"lastPrice":12.0,
        "discount":12.5,"condition":"NEW","images":["/files/a.jpg"],"colors":[{"name":"Red","hex":"#FF0000"}],
        "sizes":["M"],"keywords":"lamp","trademark":null,"parentCategory":{"id":1,"name":"Home"},
        "childCategory":{"id":2,"name":"Lights"},"seller":{"id":2,"name":"Seller","imageUrl":null},
        "avgRating":0.0,"ratingCount":0,"myRating":null,"isFavorite":false,"shareUrl":"marktinhome://product/9"},"message":""}
    """.trimIndent()

    private val request = ProductRequest(
        name = "Lamp", descriptionHtml = "<b>Nice</b>", price = 10.5, lastPrice = 12.0, condition = "NEW",
        childCategoryId = 2, trademarkId = null, images = listOf("/files/a.jpg"),
        colors = listOf(ColorRequest("Red", "#FF0000")), sizes = listOf("M"), keywords = "lamp"
    )

    @Test
    fun createProductPostsTheRequestBody() = runTest {
        val api = MockApi(HttpStatusCode.Created, detail)
        val seen = states<ApiBaseResponse<ProductDetail>> { SellerApiService(api.client).createProduct(request, it) }

        assertEquals("POST", api.last.method)
        assertEquals("products", api.last.path)
        val body = Json.parseToJsonElement(api.last.body!!).jsonObject
        assertEquals(listOf(JsonPrimitive("/files/a.jpg")), body["images"]!!.jsonArray.toList())
        assertEquals(JsonPrimitive("#FF0000"), body["colors"]!!.jsonArray[0].jsonObject["hex"])
        assertEquals(JsonPrimitive(2), body["childCategoryId"])
        assertEquals(JsonNull, body["trademarkId"])
        assertEquals(JsonPrimitive(10.5), body["price"])
        assertEquals(RequestState.Loading, seen[0])
        val product = (seen[1] as RequestState.Success).data.data!!
        assertEquals(9L, product.id)
        assertEquals("#FF0000", product.colors.single().hex)
    }

    @Test
    fun updateProductPutsToTheId() = runTest {
        val api = MockApi(json = detail)
        states<ApiBaseResponse<ProductDetail>> { SellerApiService(api.client).updateProduct(9, request, it) }
        assertEquals("PUT", api.last.method)
        assertEquals("products/9", api.last.path)
    }

    @Test
    fun myProductsParsesMeta() = runTest {
        val api = MockApi(
            json = """{"status":"success","data":[{"id":9,"name":"Lamp","price":10.5,"lastPrice":12.0,"discount":12.5,
            "imageUrl":"/files/a.jpg","condition":"NEW","createdAt":"2026-12-26T00:00:00Z","updatedAt":"2026-12-26T01:00:00Z"},
            {"id":8,"name":"Old","price":1.0,"lastPrice":0.0,"discount":0.0,"imageUrl":null,"condition":"USED",
            "createdAt":"2026-12-25T00:00:00Z","updatedAt":"2026-12-25T00:00:00Z"}],"message":"",
            "meta":{"current_page":2,"per_page":20,"total":42,"last_page":3}}"""
        )
        val seen = states<ApiPagedResponse<MyProduct>> { SellerApiService(api.client).getMyProducts(2, 20, it) }

        assertEquals("GET", api.last.method)
        assertEquals("products/mine", api.last.path)
        assertEquals("page=2&perPage=20", api.last.query)
        val page = (seen.last() as RequestState.Success).data
        assertEquals(listOf(9L, 8L), page.data.map { it.id })
        assertEquals("/files/a.jpg", page.data[0].imageUrl)
        assertNull(page.data[1].imageUrl)
        assertEquals("2026-12-26T01:00:00Z", page.data[0].updatedAt)
        assertEquals(2, page.meta.currentPage)
        assertEquals(42, page.meta.total)
        assertEquals(3, page.meta.lastPage)
    }

    @Test
    fun deleteProductIsDelete() = runTest {
        val api = MockApi()
        val seen = states<ApiBaseResponse<Unit?>> { SellerApiService(api.client).deleteProduct(9, it) }
        assertEquals("DELETE", api.last.method)
        assertEquals("products/9", api.last.path)
        assertIs<RequestState.Success<*>>(seen.last())
    }

    @Test
    fun forbiddenIs403State() = runTest {
        val api = MockApi(HttpStatusCode.Forbidden, """{"status":"error","data":null,"message":"You are not allowed to do this."}""")
        val seen = states<ApiBaseResponse<Unit?>> { SellerApiService(api.client).deleteProduct(9, it) }
        val error = seen.last() as RequestState.Error
        assertEquals(StatusCode.Forbidden, error.code)
        assertEquals("You are not allowed to do this.", ServerMessage.unwrap(error.message))
        assertEquals("You are not allowed to do this.", error.serverMessage)
    }

    @Test
    fun userIsAdmin() {
        assertEquals(true, User(role = "ADMIN").isAdmin)
        assertEquals(false, User(role = "USER").isAdmin)
        assertEquals(false, User().isAdmin)
    }
}
