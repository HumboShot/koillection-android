package com.humboshot.koillection.offline

import com.humboshot.koillection.MainApplication
import com.humboshot.koillection.api.core.ApiClient
import com.humboshot.koillection.auth.AuthStore
import com.humboshot.koillection.data.collection.KCollection
import com.humboshot.koillection.data.datum.Datum
import com.humboshot.koillection.data.item.Item
import com.humboshot.koillection.data.tag.Tag
import com.humboshot.koillection.data.tag.TagCategory
import com.humboshot.koillection.data.user.User
import com.squareup.moshi.JsonAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** A summary of the offline copy, for the settings and the offline banner. */
data class SyncInfo(
    val mode: SyncMode,
    val syncedAt: Long,
    val collectionCount: Int,
    val itemCount: Int,
    val sizeBytes: Long,
)

/**
 * Reads the offline copy. Each read gives null when the copy does not have that data, for example when
 * there is no copy, when it belongs to another account, or when a light copy has no tags.
 * A list that the copy has but that is empty gives an empty list.
 */
object OfflineStore {
    private val dao: OfflineDao get() = OfflineDatabase.get(MainApplication.applicationContext).dao()

    private val _info = MutableStateFlow<SyncInfo?>(null)

    /** Null when there is no offline copy for the logged-in account. */
    val info: StateFlow<SyncInfo?> = _info.asStateFlow()

    internal val collectionAdapter: JsonAdapter<KCollection> by lazy { ApiClient.moshi.adapter(KCollection::class.java) }
    internal val itemAdapter: JsonAdapter<Item> by lazy { ApiClient.moshi.adapter(Item::class.java) }
    internal val datumAdapter: JsonAdapter<Datum> by lazy { ApiClient.moshi.adapter(Datum::class.java) }
    internal val tagAdapter: JsonAdapter<Tag> by lazy { ApiClient.moshi.adapter(Tag::class.java) }
    internal val categoryAdapter: JsonAdapter<TagCategory> by lazy { ApiClient.moshi.adapter(TagCategory::class.java) }
    internal val userAdapter: JsonAdapter<User> by lazy { ApiClient.moshi.adapter(User::class.java) }

    /** Reads the summary again, for example after a sync or at the start of the app. */
    suspend fun refreshInfo() = withContext(Dispatchers.IO) {
        OfflineImages.init(MainApplication.applicationContext)
        val entity = usableInfo()
        _info.value = entity?.let {
            SyncInfo(
                mode = SyncMode.of(it.mode),
                syncedAt = it.syncedAt,
                collectionCount = it.collectionCount,
                itemCount = it.itemCount,
                sizeBytes = databaseSize() + OfflineImages.totalSize(),
            )
        }
    }

    suspend fun rootCollections(): List<KCollection>? = read { dao.rootCollections().map { collectionAdapter.decode(it) } }

    suspend fun collection(id: String): KCollection? = read { dao.collection(id)?.let { collectionAdapter.decode(it) } }

    suspend fun children(id: String): List<KCollection>? = read { dao.children(id).map { collectionAdapter.decode(it) } }

    suspend fun collectionData(id: String): List<Datum>? = read { mode ->
        if (mode == SyncMode.LIGHT) emptyList() else dao.collectionData(id).map { datumAdapter.decode(it) }.byPosition()
    }

    suspend fun collectionItems(id: String): List<Item>? = read { dao.collectionItems(id).map { itemAdapter.decode(it) } }

    suspend fun item(id: String): Item? = read { dao.item(id)?.let { itemAdapter.decode(it) } }

    suspend fun itemData(id: String): List<Datum>? = read { mode ->
        if (mode == SyncMode.LIGHT) emptyList() else dao.itemData(id).map { datumAdapter.decode(it) }.byPosition()
    }

    suspend fun itemTags(id: String): List<Tag>? = read { mode ->
        if (mode == SyncMode.LIGHT) emptyList() else dao.itemTags(id).map { tagAdapter.decode(it) }.sortedBy { it.label.lowercase() }
    }

    /** The copy does not keep related items. */
    suspend fun relatedItems(): List<Item>? = read { emptyList() }

    suspend fun tags(): List<Tag>? = readFull { dao.tags().map { tagAdapter.decode(it) }.sortedBy { it.label.lowercase() } }

    suspend fun tag(id: String): Tag? = readFull { dao.tag(id)?.let { tagAdapter.decode(it) } }

    suspend fun tagItems(id: String): List<Item>? = readFull { dao.tagItems(id).map { itemAdapter.decode(it) } }

    suspend fun categories(): List<TagCategory>? =
        readFull { dao.categories().map { categoryAdapter.decode(it) }.sortedBy { it.label.lowercase() } }

    suspend fun category(id: String): TagCategory? = readFull { dao.category(id)?.let { categoryAdapter.decode(it) } }

    suspend fun user(): User? = read { dao.info()?.userJson?.let { userAdapter.decode(it) } }

    suspend fun searchItems(query: String, limit: Int = 200): List<Item>? = read {
        dao.searchItems(likePattern(query), limit).map { itemAdapter.decode(it) }
    }

    suspend fun replace(snapshot: OfflineSnapshot) = withContext(Dispatchers.IO) {
        dao.replace(snapshot)
        refreshInfo()
    }

    /** Deletes the copy and its images. */
    suspend fun clear() = withContext(Dispatchers.IO) {
        OfflineImages.init(MainApplication.applicationContext)
        dao.clear()
        OfflineImages.clear()
        _info.value = null
    }

    /** Only the copy of the logged-in account on the same server is usable. */
    private suspend fun usableInfo(): SyncInfoEntity? {
        val info = dao.info() ?: return null
        return info.takeIf { it.serverUrl == AuthStore.serverUrl && it.username == AuthStore.username }
    }

    private suspend fun <T> read(block: suspend (SyncMode) -> T?): T? = withContext(Dispatchers.IO) {
        val info = usableInfo() ?: return@withContext null
        block(SyncMode.of(info.mode))
    }

    private suspend fun <T> readFull(block: suspend () -> T?): T? = read { mode -> if (mode == SyncMode.FULL) block() else null }

    private fun databaseSize(): Long {
        val file = MainApplication.applicationContext.getDatabasePath(OfflineDatabase.NAME)
        return listOf(file, File(file.path + "-wal"), File(file.path + "-shm")).sumOf { it.length() }
    }

    private fun List<Datum>.byPosition(): List<Datum> = sortedBy { it.position ?: Int.MAX_VALUE }

    private fun <T> JsonAdapter<T>.decode(json: String): T = checkNotNull(fromJson(json))
}

/** Lower-case text for the search column. */
fun searchText(text: String): String = text.lowercase(Locale.ROOT)

/** A LIKE pattern that finds [query] anywhere in a [searchText] value. `%`, `_` and `\` in the query stay literal. */
fun likePattern(query: String): String {
    val escaped = searchText(query.trim()).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    return "%$escaped%"
}
