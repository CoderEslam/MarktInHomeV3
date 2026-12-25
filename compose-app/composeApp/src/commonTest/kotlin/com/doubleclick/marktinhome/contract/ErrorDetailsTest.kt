package com.doubleclick.marktinhome.contract

import com.doubleclick.data.remote.errorDetails
import kotlin.test.Test
import kotlin.test.assertEquals

class ErrorDetailsTest {

    @Test
    fun validationErrorsReadable() {
        val details = errorDetails(
            """{"status":"error","data":{"errors":{"email":["This email is already registered."]}},"message":"x"}"""
        )
        assertEquals("x", details.first)
        assertEquals(listOf("This email is already registered."), details.second["email"])
    }
}
