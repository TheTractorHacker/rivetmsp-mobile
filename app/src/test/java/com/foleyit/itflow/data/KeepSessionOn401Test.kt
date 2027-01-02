package com.foleyit.itflow.data

import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.ApiService
import org.junit.Assert.assertTrue
import org.junit.Test

/** A 401 from these calls means a wrong password or MFA code, not an expired session. */
class KeepSessionOn401Test {

    @Test
    fun passwordProtectedCallsDoNotSignOut() {
        for (name in listOf("updateProfile", "registerBiometricKey")) {
            val method = ApiService::class.java.methods.first { it.name == name }
            val headers = method.getAnnotation(retrofit2.http.Headers::class.java)?.value.orEmpty()
            assertTrue(name, headers.any { it.startsWith("${ApiClient.KEEP_SESSION_HEADER}:") })
        }
    }
}
