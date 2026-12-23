package com.humboshot.koillection.data.repository

import com.humboshot.koillection.api.core.ApiClient
import com.humboshot.koillection.api.services.UserService
import com.humboshot.koillection.auth.AuthStore
import com.humboshot.koillection.offline.OfflineStore
import com.humboshot.koillection.offline.withOfflineFallback
import com.humboshot.koillection.data.user.User
import com.humboshot.koillection.data.user.currentUser

object UserRepository {
    private val service: UserService
        get() = ApiClient.getInstance().create(UserService::class.java)

    /** The user from the server, or from the offline copy when the server cannot be reached. */
    suspend fun getCurrentUser(): Result<User> =
        withOfflineFallback(offline = { OfflineStore.user() }) { fetchCurrentUser() }

    /** The user from the server only. */
    suspend fun fetchCurrentUser(): Result<User> =
        getAllPages { page -> service.getUsers(page) }
            .mapCatching { users -> checkNotNull(users.currentUser(AuthStore.username)) { "User not found" } }
}
