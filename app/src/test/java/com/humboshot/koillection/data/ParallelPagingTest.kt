package com.humboshot.koillection.data

import com.humboshot.koillection.data.hydra.HydraCollection
import com.humboshot.koillection.data.hydra.HydraView
import com.humboshot.koillection.data.repository.getAllPagesParallel
import com.humboshot.koillection.data.repository.getFirstPages
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParallelPagingTest {
    /** A server list of [total] numbers with pages of [pageSize], like API Platform gives it. */
    private fun page(page: Int, total: Int, pageSize: Int = 3, lastPage: Int = (total + pageSize - 1) / pageSize) =
        HydraCollection(
            member = ((page - 1) * pageSize until minOf(page * pageSize, total)).toList(),
            totalItems = total,
            view = HydraView(next = if (page < lastPage) "/api/items?page=${page + 1}" else null),
        )

    @Test
    fun loadsAllPagesInOrder() = runTest {
        val result = getAllPagesParallel { page -> Result.success(page(page, total = 10)) }

        assertEquals((0 until 10).toList(), result.getOrThrow())
    }

    @Test
    fun singlePage_loadsOnce() = runTest {
        var calls = 0

        val result = getAllPagesParallel { page ->
            calls++
            Result.success(page(page, total = 2))
        }

        assertEquals(listOf(0, 1), result.getOrThrow())
        assertEquals(1, calls)
    }

    @Test
    fun failedPage_failsAll() = runTest {
        val error = RuntimeException("boom")

        val result = getAllPagesParallel { page -> if (page == 3) Result.failure(error) else Result.success(page(page, total = 10)) }

        assertEquals(error, result.exceptionOrNull())
    }

    @Test
    fun listThatGrows_loadsTheNewLastPages() = runTest {
        // Page 1 says 6 entries (2 pages), but 9 entries are there when the later pages load.
        val result = getAllPagesParallel { page ->
            Result.success(if (page == 1) page(1, total = 6, lastPage = 3) else page(page, total = 9))
        }

        assertEquals((0 until 9).toList(), result.getOrThrow())
    }

    @Test
    fun withoutTotal_loadsOneByOne() = runTest {
        val result = getAllPagesParallel { page -> Result.success(page(page, total = 7).copy(totalItems = null)) }

        assertEquals((0 until 7).toList(), result.getOrThrow())
    }

    @Test
    fun tooManyPages_fails() = runTest {
        val result = getAllPagesParallel(maxPages = 2) { page -> Result.success(page(page, total = 10)) }

        assertTrue(result.isFailure)
    }

    @Test
    fun firstPages_stopsWithoutError() = runTest {
        val result = getFirstPages(maxPages = 2) { page -> Result.success(page(page, total = 10)) }

        assertEquals((0 until 6).toList(), result.getOrThrow())
    }
}
