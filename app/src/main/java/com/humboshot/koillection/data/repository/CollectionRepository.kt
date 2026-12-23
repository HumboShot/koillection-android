package com.humboshot.koillection.data.repository

import com.humboshot.koillection.api.core.ApiClient
import com.humboshot.koillection.api.services.CollectionService
import com.humboshot.koillection.data.collection.CollectionWrite
import com.humboshot.koillection.data.collection.KCollection
import com.humboshot.koillection.data.datum.Datum
import com.humboshot.koillection.data.item.Item
import com.humboshot.koillection.offline.OfflineStore
import com.humboshot.koillection.offline.withOfflineFallback
import okhttp3.MultipartBody

object CollectionRepository {
    private val service: CollectionService
        get() = ApiClient.getInstance().create(CollectionService::class.java)

    /** `/api/collections` returns every collection, so keep only the ones without a parent. */
    suspend fun getRootCollections(): Result<List<KCollection>> =
        withOfflineFallback(offline = { OfflineStore.rootCollections() }) {
            getAllPages { page -> service.getCollections(page) }
                .map { collections -> collections.filter { it.parent == null } }
        }

    suspend fun getCollection(id: String): Result<KCollection> =
        withOfflineFallback(offline = { OfflineStore.collection(id) }) { service.getCollection(id) }

    suspend fun getChildren(id: String): Result<List<KCollection>> =
        withOfflineFallback(offline = { OfflineStore.children(id) }) {
            getAllPages { page -> service.getChildren(id, page) }
        }

    suspend fun getData(id: String): Result<List<Datum>> =
        withOfflineFallback(offline = { OfflineStore.collectionData(id) }) {
            getAllPages { page -> service.getData(id, page) }
                .map { data -> data.sortedBy { it.position ?: Int.MAX_VALUE } }
        }

    /** All items, because the app sorts them itself. The API has no sort option. */
    suspend fun getAllItems(id: String): Result<List<Item>> =
        withOfflineFallback(offline = { OfflineStore.collectionItems(id) }) {
            getAllPages(maxPages = 500) { page -> service.getItems(id, page) }
        }

    suspend fun createCollection(collection: CollectionWrite): Result<KCollection> =
        service.createCollection(collection)

    suspend fun updateCollection(id: String, collection: CollectionWrite): Result<KCollection> =
        service.updateCollection(id, collection)

    suspend fun deleteCollection(id: String): Result<Unit> = service.deleteCollection(id)

    suspend fun uploadImage(id: String, file: MultipartBody.Part): Result<KCollection> = service.uploadImage(id, file)
}
