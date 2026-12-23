package com.humboshot.koillection.offline

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.net.UnknownHostException

class OfflineFallbackTest {
    // ResultCall wraps a network error like this.
    private val networkError = RuntimeException("No internet connection", UnknownHostException("example.com"))
    private val httpError = Exception("Error: 404 \n Message: Not Found")

    @Before
    fun setUp() = OfflineMode.markOnline()

    @Test
    fun serverAnswers_givesServerDataAndOnline() = runTest {
        OfflineMode.markOffline()

        val result = withOfflineFallback(offline = { "copy" }, isConnected = { true }) { Result.success("server") }

        assertEquals("server", result.getOrNull())
        assertFalse(OfflineMode.isOffline.value)
    }

    @Test
    fun networkError_givesCopyAndOffline() = runTest {
        val result = withOfflineFallback(offline = { "copy" }, isConnected = { true }) { Result.failure(networkError) }

        assertEquals("copy", result.getOrNull())
        assertTrue(OfflineMode.isOffline.value)
    }

    @Test
    fun networkErrorWithoutCopy_keepsError() = runTest {
        val result = withOfflineFallback(offline = { null as String? }, isConnected = { true }) { Result.failure(networkError) }

        assertEquals(networkError, result.exceptionOrNull())
        assertFalse(OfflineMode.isOffline.value)
    }

    @Test
    fun httpError_doesNotUseCopy() = runTest {
        val result = withOfflineFallback(offline = { "copy" }, isConnected = { true }) { Result.failure(httpError) }

        assertEquals(httpError, result.exceptionOrNull())
        assertFalse(OfflineMode.isOffline.value)
    }

    @Test
    fun brokenCopy_keepsNetworkError() = runTest {
        val result = withOfflineFallback(offline = { error("bad JSON") }, isConnected = { true }) {
            Result.failure<String>(networkError)
        }

        assertEquals(networkError, result.exceptionOrNull())
    }

    @Test
    fun noNetwork_givesCopyWithoutRequest() = runTest {
        var requested = false

        val result = withOfflineFallback(offline = { "copy" }, isConnected = { false }) {
            requested = true
            Result.success("server")
        }

        assertEquals("copy", result.getOrNull())
        assertFalse(requested)
        assertTrue(OfflineMode.isOffline.value)
    }

    @Test
    fun noNetworkWithoutCopy_stillTriesServer() = runTest {
        val result = withOfflineFallback(offline = { null as String? }, isConnected = { false }) { Result.success("server") }

        assertEquals("server", result.getOrNull())
    }

    @Test
    fun isNetworkError_looksAtCauses() {
        assertTrue(networkError.isNetworkError())
        assertTrue(IOException("timeout").isNetworkError())
        assertFalse(httpError.isNetworkError())
    }
}
