package com.foleyit.itflow.data.api

/** Stops pushes to this phone and revokes its token. Best effort: signing out must work offline too. */
suspend fun endSessionOnServer(service: ApiService) {
    runCatching { service.registerFcmToken(FcmTokenRequest("")) }
    runCatching { service.logout() }
}
