package com.humboshot.koillection.auth

/** The signed-in user, as the HTTP layer sees it. */
interface Session {
    /** Base URL of the Koillection server, for example `https://collection.example.com/`. */
    val serverUrl: String?
    val username: String?
    val password: String?
    val token: String?

    /** True while the saved password waits for the fingerprint or the screen lock. Then [password] is null. */
    val isPasswordLocked: Boolean get() = false

    fun updateToken(token: String)

    fun signOut()
}
