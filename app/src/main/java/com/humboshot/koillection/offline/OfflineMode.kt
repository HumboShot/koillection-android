package com.humboshot.koillection.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.humboshot.koillection.MainApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * True while the screens show the offline copy because the server cannot be reached.
 * A request that gets an answer from the server makes it false again.
 */
object OfflineMode {
    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    fun markOffline() {
        _isOffline.value = true
    }

    fun markOnline() {
        _isOffline.value = false
    }
}

/** True when the device has a network that can reach the internet. */
fun hasNetwork(context: Context = MainApplication.applicationContext): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return true
    val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/** True when the request did not reach the server, for example without internet or after a time-out. */
fun Throwable.isNetworkError(): Boolean = generateSequence(this) { it.cause }.any { it is IOException }

/**
 * Runs the [online] request. When the server cannot be reached, returns the [offline] copy instead.
 * [offline] returns null when the copy does not have the data. Then the network error stays.
 *
 * Without a network the request does not start, because a request can wait a long time for its time-out.
 */
suspend fun <T> withOfflineFallback(
    offline: suspend () -> T?,
    isConnected: () -> Boolean = ::hasNetwork,
    mode: OfflineMode = OfflineMode,
    online: suspend () -> Result<T>,
): Result<T> {
    if (!isConnected()) {
        offlineCopy(offline)?.let {
            mode.markOffline()
            return Result.success(it)
        }
    }

    val result = online()
    val error = result.exceptionOrNull()
    if (error == null) {
        mode.markOnline()
        return result
    }
    if (error.isNetworkError()) {
        offlineCopy(offline)?.let {
            mode.markOffline()
            return Result.success(it)
        }
    }
    return result
}

/** A broken copy must not hide the network error, so a failure gives null. Cancellation still goes through. */
private suspend fun <T> offlineCopy(offline: suspend () -> T?): T? =
    try {
        offline()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
