package com.humboshot.koillection.offline

import com.humboshot.koillection.MainApplication
import com.humboshot.koillection.api.core.ApiClient
import com.humboshot.koillection.api.services.CollectionService
import com.humboshot.koillection.api.services.DatumService
import com.humboshot.koillection.api.services.ItemService
import com.humboshot.koillection.api.services.TagService
import com.humboshot.koillection.auth.AuthStore
import com.humboshot.koillection.data.datum.Datum
import com.humboshot.koillection.data.repository.UserRepository
import com.humboshot.koillection.data.repository.getAllPagesParallel
import com.humboshot.koillection.data.tag.Tag
import com.humboshot.koillection.data.tag.TagCategory
import com.humboshot.koillection.extension.buildUrl
import com.humboshot.koillection.extension.iriId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.cancellation.CancellationException

/**
 * Downloads the account into the offline copy. The new copy replaces the old copy only when all data
 * loaded, so a failed sync keeps the old copy. Images that are already on the device do not load again,
 * so a sync that stops in the middle continues faster the next time.
 */
object OfflineSync {
    private const val CONCURRENCY = 4

    sealed interface Status {
        data object Idle : Status

        /** The sync waits for a network. */
        data object Waiting : Status

        data class Running(val step: String, val done: Int = 0, val total: Int = 0) : Status

        data class Failed(val message: String) : Status
    }

    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()

    private val mutex = Mutex()

    /** True when the user stopped the sync. Otherwise a stop comes from the system, for example after its time limit. */
    @Volatile
    private var stoppedByUser = false

    fun markWaiting() {
        if (_status.value !is Status.Running) _status.value = Status.Waiting
    }

    fun markIdle() {
        if (_status.value !is Status.Running) _status.value = Status.Idle
    }

    /** Call it before the sync work is cancelled on purpose. */
    fun markStoppedByUser() {
        stoppedByUser = true
        markIdle()
    }

    suspend fun run(mode: SyncMode): Result<Unit> = mutex.withLock {
        stoppedByUser = false
        try {
            sync(mode)
            _status.value = Status.Idle
            Result.success(Unit)
        } catch (e: CancellationException) {
            _status.value = if (stoppedByUser) {
                Status.Idle
            } else {
                Status.Failed("The sync stopped before the end. The images that loaded stay, so the next sync is faster.")
            }
            throw e
        } catch (e: Exception) {
            val message = if (e.isNetworkError()) {
                "The server could not be reached. The old offline copy stays."
            } else {
                e.message ?: "The sync failed. The old offline copy stays."
            }
            _status.value = Status.Failed(message)
            Result.failure(e)
        }
    }

    /** Waits for a running sync to stop, then deletes the copy. Cancel the sync work first. */
    suspend fun clear() = mutex.withLock {
        OfflineStore.clear()
        _status.value = Status.Idle
    }

    private suspend fun sync(mode: SyncMode) = withContext(Dispatchers.IO) {
        OfflineImages.init(MainApplication.applicationContext)
        val serverUrl = checkNotNull(AuthStore.serverUrl) { "Log in to sync." }
        val username = checkNotNull(AuthStore.username) { "Log in to sync." }
        val retrofit = ApiClient.getInstance()
        val collectionService = retrofit.create(CollectionService::class.java)
        val itemService = retrofit.create(ItemService::class.java)

        step("Loading collections")
        val collections = getAllPagesParallel(CONCURRENCY, onProgress = progress("Loading collections")) {
            collectionService.getCollections(it)
        }.getOrThrow().distinctBy { it.id }

        step("Loading items")
        val items = getAllPagesParallel(CONCURRENCY, onProgress = progress("Loading items")) {
            itemService.getItems(it)
        }.getOrThrow().distinctBy { it.id }

        val user = UserRepository.fetchCurrentUser().getOrNull()

        var data = emptyList<Datum>()
        var tags = emptyList<Tag>()
        var categories = emptyList<TagCategory>()
        var itemTags = emptyList<ItemTagEntity>()
        if (mode == SyncMode.FULL) {
            val datumService = retrofit.create(DatumService::class.java)
            val tagService = retrofit.create(TagService::class.java)

            step("Loading item data")
            data = getAllPagesParallel(CONCURRENCY, onProgress = progress("Loading item data")) {
                datumService.getData(it)
            }.getOrThrow().distinctBy { it.id }

            step("Loading tags")
            tags = getAllPagesParallel(CONCURRENCY) { tagService.getTags(it) }.getOrThrow().distinctBy { it.id }
            categories = getAllPagesParallel(CONCURRENCY) { tagService.getCategories(it) }.getOrThrow().distinctBy { it.id }
            itemTags = loadItemTags(tagService, tags.map { it.id })
        }

        val images = ImagePlan.forSnapshot(mode, collections, items, data, tags, user)
        downloadImages(images)

        // The user can log out or change the account while the sync runs. Then the data is for nobody.
        check(AuthStore.serverUrl == serverUrl && AuthStore.username == username) { "The account changed during the sync." }

        step("Saving")
        val itemIds = items.mapTo(HashSet()) { it.id }
        OfflineStore.replace(
            OfflineSnapshot(
                info = SyncInfoEntity(
                    mode = mode.name,
                    syncedAt = System.currentTimeMillis(),
                    serverUrl = serverUrl,
                    username = username,
                    userJson = user?.let(OfflineStore.userAdapter::toJson),
                    collectionCount = collections.size,
                    itemCount = items.size,
                ),
                collections = collections.map {
                    CollectionEntity(it.id, it.parent?.iriId(), OfflineStore.collectionAdapter.toJson(it))
                },
                items = items.map {
                    ItemEntity(it.id, it.collection?.iriId(), searchText(it.name), OfflineStore.itemAdapter.toJson(it))
                },
                data = data.map {
                    DatumEntity(it.id, it.item?.iriId(), it.collection?.iriId(), OfflineStore.datumAdapter.toJson(it))
                },
                tags = tags.map { TagEntity(it.id, OfflineStore.tagAdapter.toJson(it)) },
                categories = categories.map { TagCategoryEntity(it.id, OfflineStore.categoryAdapter.toJson(it)) },
                // An item can be added to a tag during the sync. Keep only the links to items in the copy.
                itemTags = itemTags.filter { it.itemId in itemIds }.distinct(),
            )
        )
        OfflineImages.keepOnly(images)
        OfflineStore.refreshInfo()
    }

    /** The API has no tags in the item JSON, and there are fewer tags than items, so this asks each tag for its items. */
    private suspend fun loadItemTags(service: TagService, tagIds: List<String>): List<ItemTagEntity> = coroutineScope {
        val semaphore = Semaphore(CONCURRENCY)
        val done = AtomicInteger(0)
        step("Loading tagged items", 0, tagIds.size)
        tagIds.map { tagId ->
            async {
                semaphore.withPermit {
                    val items = getAllPagesParallel(1) { page -> service.getTagItems(tagId, page) }.getOrThrow()
                    step("Loading tagged items", done.incrementAndGet(), tagIds.size)
                    items.map { ItemTagEntity(itemId = it.id, tagId = tagId) }
                }
            }
        }.awaitAll().flatten()
    }

    private suspend fun downloadImages(jobs: List<ImageJob>) = coroutineScope {
        val missing = jobs.filterNot(OfflineImages::has)
        val semaphore = Semaphore(CONCURRENCY)
        val done = AtomicInteger(0)
        step("Downloading images", 0, missing.size)
        missing.map { job ->
            async {
                semaphore.withPermit { download(job) }
                step("Downloading images", done.incrementAndGet(), missing.size)
            }
        }.awaitAll()
    }

    /** A missing or broken image is skipped. A network error stops the sync. */
    private suspend fun download(job: ImageJob) {
        currentCoroutineContext().ensureActive()
        val request = Request.Builder().url(job.source.buildUrl()).build()
        val bytes = ApiClient.okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return
            response.body?.bytes()
        } ?: return
        runCatching { OfflineImages.write(job, bytes) }
    }

    private fun step(step: String, done: Int = 0, total: Int = 0) {
        _status.value = Status.Running(step, done, total)
    }

    private fun progress(step: String): (Int, Int) -> Unit = { done, total -> step(step, done, total) }
}
