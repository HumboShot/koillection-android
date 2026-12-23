package com.humboshot.koillection.data.repository

import com.humboshot.koillection.data.hydra.HydraCollection
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger

/** A single loaded page plus whether the server reports another one after it. */
data class Page<T>(
    val members: List<T>,
    val hasNext: Boolean,
    val totalItems: Int? = null,
)

fun <T> HydraCollection<T>.toPage(): Page<T> = Page(member, view?.next != null, totalItems)

/**
 * Follows Hydra `view.next` links, starting at page 1, until the server reports no further page.
 * Fails as soon as any page fails, and when there are more than [maxPages] pages, so a cut list is never
 * shown as complete.
 */
suspend fun <T> getAllPages(
    maxPages: Int = 100,
    fetch: suspend (page: Int) -> Result<HydraCollection<T>>
): Result<List<T>> {
    val all = mutableListOf<T>()
    for (page in 1..maxPages) {
        val result = fetch(page).getOrElse { return Result.failure(it) }
        all += result.member
        if (result.view?.next == null) return Result.success(all)
    }
    return Result.failure(IllegalStateException("The list has more than $maxPages pages, so the app cannot show all of it."))
}

/** Like [getAllPages], but stops without an error after [maxPages] pages. For search results. */
suspend fun <T> getFirstPages(
    maxPages: Int,
    fetch: suspend (page: Int) -> Result<HydraCollection<T>>
): Result<List<T>> {
    val all = mutableListOf<T>()
    for (page in 1..maxPages) {
        val result = fetch(page).getOrElse { return Result.failure(it) }
        all += result.member
        if (result.view?.next == null) break
    }
    return Result.success(all)
}

/**
 * Like [getAllPages], but loads up to [concurrency] pages at the same time. The first page tells how many
 * pages there are. Use it for the long lists of the offline sync.
 *
 * When the list grows during the load, the pages after the expected last page load one by one.
 * A changed list can also move an entry to the next page, so callers must remove duplicates.
 */
suspend fun <T> getAllPagesParallel(
    concurrency: Int = 4,
    maxPages: Int = 10_000,
    onProgress: (loadedPages: Int, totalPages: Int) -> Unit = { _, _ -> },
    fetch: suspend (page: Int) -> Result<HydraCollection<T>>,
): Result<List<T>> = coroutineScope {
    val first = fetch(1).getOrElse { return@coroutineScope Result.failure(it) }
    val pageSize = first.member.size
    val total = first.totalItems
    if (first.view?.next == null) return@coroutineScope Result.success(first.member)
    if (total == null || pageSize == 0) {
        return@coroutineScope getAllPages(maxPages) { page -> fetch(page) }
    }

    val pageCount = (total + pageSize - 1) / pageSize
    if (pageCount > maxPages) {
        return@coroutineScope Result.failure(IllegalStateException("The list has more than $maxPages pages."))
    }
    onProgress(1, pageCount)

    val semaphore = Semaphore(concurrency)
    val loaded = AtomicInteger(1)
    val pages = (2..pageCount).map { page ->
        async {
            semaphore.withPermit { fetch(page) }.also { onProgress(loaded.incrementAndGet(), pageCount) }
        }
    }.awaitAll()
    pages.firstNotNullOfOrNull { it.exceptionOrNull() }?.let { return@coroutineScope Result.failure(it) }

    val all = first.member.toMutableList()
    pages.forEach { all += it.getOrThrow().member }

    var last = pages.lastOrNull()?.getOrThrow() ?: first
    var page = pageCount
    while (last.view?.next != null) {
        page++
        if (page > maxPages) {
            return@coroutineScope Result.failure(IllegalStateException("The list has more than $maxPages pages."))
        }
        last = fetch(page).getOrElse { return@coroutineScope Result.failure(it) }
        all += last.member
    }
    Result.success(all)
}
