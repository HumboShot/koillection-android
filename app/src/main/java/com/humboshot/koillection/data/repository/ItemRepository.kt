package com.humboshot.koillection.data.repository

import com.humboshot.koillection.api.core.ApiClient
import com.humboshot.koillection.api.services.ItemService
import com.humboshot.koillection.data.datum.Datum
import com.humboshot.koillection.data.item.Item
import com.humboshot.koillection.data.item.ItemWrite
import com.humboshot.koillection.offline.OfflineStore
import com.humboshot.koillection.offline.withOfflineFallback
import com.humboshot.koillection.data.tag.Tag
import okhttp3.MultipartBody

object ItemRepository {
    private val service: ItemService
        get() = ApiClient.getInstance().create(ItemService::class.java)

    suspend fun getItem(id: String): Result<Item> =
        withOfflineFallback(offline = { OfflineStore.item(id) }) { service.getItem(id) }

    suspend fun getData(id: String): Result<List<Datum>> =
        withOfflineFallback(offline = { OfflineStore.itemData(id) }) {
            getAllPages { page -> service.getData(id, page) }
                .map { data -> data.sortedBy { it.position ?: Int.MAX_VALUE } }
        }

    suspend fun getTags(id: String): Result<List<Tag>> =
        withOfflineFallback(offline = { OfflineStore.itemTags(id) }) {
            getAllPages { page -> service.getTags(id, page) }
        }

    suspend fun getRelatedItems(id: String): Result<List<Item>> =
        withOfflineFallback(offline = { OfflineStore.relatedItems() }) {
            getAllPages { page -> service.getRelatedItems(id, page) }
        }

    /** The first items whose name contains [query]. The server compares without case and accents. */
    suspend fun searchItems(query: String): Result<List<Item>> =
        withOfflineFallback(offline = { OfflineStore.searchItems(query) }) {
            getFirstPages(SEARCH_PAGES) { page -> service.getItems(page, name = query) }
        }

    suspend fun createItem(item: ItemWrite): Result<Item> = service.createItem(item)

    suspend fun updateItem(id: String, item: ItemWrite): Result<Item> = service.updateItem(id, item)

    suspend fun deleteItem(id: String): Result<Unit> = service.deleteItem(id)

    suspend fun uploadImage(id: String, file: MultipartBody.Part): Result<Item> = service.uploadImage(id, file)

    private const val SEARCH_PAGES = 5
}
