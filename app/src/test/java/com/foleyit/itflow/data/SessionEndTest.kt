package com.foleyit.itflow.data

import com.foleyit.itflow.data.api.ApiService
import com.foleyit.itflow.data.api.endSessionOnServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy

class SessionEndTest {
    private fun service(calls: MutableList<String>, fail: String? = null) = Proxy.newProxyInstance(
        ApiService::class.java.classLoader, arrayOf(ApiService::class.java),
    ) { _, method, _ ->
        calls += method.name
        if (method.name == fail) throw java.io.IOException("offline")
        Unit
    } as ApiService

    @Test
    fun signingOutRevokesTheTokenOnTheServer() = runBlocking {
        val calls = mutableListOf<String>()
        endSessionOnServer(service(calls))
        assertEquals(listOf("registerFcmToken", "logout"), calls)
    }

    @Test
    fun aFailedPushCleanupStillRevokesTheToken() = runBlocking {
        val calls = mutableListOf<String>()
        endSessionOnServer(service(calls, fail = "registerFcmToken"))
        assertEquals(listOf("registerFcmToken", "logout"), calls)
    }
}
