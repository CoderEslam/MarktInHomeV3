package com.doubleclick.marktinhome.contract

import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import kotlin.test.Test
import kotlin.test.assertEquals

class ErrorDisplayTest {

    private fun error(vararg fields: Pair<String, List<String>>, message: String = "msg") =
        RequestState.Error(message, StatusCode.UnProcessableEntity, fields.toMap())

    @Test
    fun noFieldErrorsKeepsTheMessage() {
        val display = error().toErrorDisplay(setOf("email"))
        assertEquals("msg", display.message)
        assertEquals(emptyMap(), display.fieldErrors)
    }

    @Test
    fun displayedFieldsGetTheirFirstMessageAndNoGeneralMessage() {
        val display = error("email" to listOf("first", "second"), "other" to listOf("x")).toErrorDisplay(setOf("email"))
        assertEquals(mapOf("email" to "first"), display.fieldErrors)
        assertEquals("", display.message)
    }

    @Test
    fun noDisplayedFieldMatchingFallsBackToTheFirstFieldMessage() {
        val display = error("email" to listOf("bad email")).toErrorDisplay(setOf("code", "password"))
        assertEquals(emptyMap(), display.fieldErrors)
        assertEquals("bad email", ServerMessage.unwrap(display.message))
    }
}
