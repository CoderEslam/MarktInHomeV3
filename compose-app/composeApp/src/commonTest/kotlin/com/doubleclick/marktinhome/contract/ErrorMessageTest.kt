package com.doubleclick.marktinhome.contract

import com.doubleclick.data.remote.errorBodyMessage
import com.doubleclick.domain.ServerMessage
import com.doubleclick.marktinhome.core.extension.resolveErrorMessage
import kotlin.test.Test
import kotlin.test.assertEquals

class ErrorMessageTest {

    private val generic = "Something went wrong. Check your connection and try again."
    private val resources = mapOf("server_error_or_internet_connection_problem" to generic)

    private fun resolve(message: String, isError: Boolean = true) =
        message.resolveErrorMessage(isError, generic) { resources[it] }

    @Test
    fun genericKeyShowsGenericText() {
        assertEquals(generic, resolve("server_error_or_internet_connection_problem"))
    }

    @Test
    fun rawBodyNeverReachesTheUser() {
        assertEquals(generic, resolve("<html>502</html>"))
    }

    @Test
    fun serverMessageIsUnwrapped() {
        assertEquals("Email taken.", resolve(ServerMessage.wrap("Email taken.")))
    }

    @Test
    fun envelopeMessageOfANon422ReachesTheUser() {
        val conflict = errorBodyMessage(409, """{"status":"error","data":{},"message":"This order was already handled."}""")
        assertEquals("This order was already handled.", resolve(conflict))
        val unauthorized = errorBodyMessage(401, """{"status":"error","data":null,"message":"Email or password is incorrect."}""")
        assertEquals("Email or password is incorrect.", resolve(unauthorized))
    }

    @Test
    fun validationBodyOf422ShowsFieldText() {
        val body = """{"status":"error","data":{"errors":{"email":["This email is already registered."]}},"message":"x"}"""
        assertEquals("This email is already registered.", resolve(errorBodyMessage(422, body)))
    }
}
