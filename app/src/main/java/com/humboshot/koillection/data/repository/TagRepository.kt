package com.humboshot.koillection.data.repository

import com.humboshot.koillection.api.core.ApiClient
import com.humboshot.koillection.api.services.TagService
import com.humboshot.koillection.data.item.Item
import com.humboshot.koillection.data.tag.Tag
import com.humboshot.koillection.data.tag.TagCategory
import com.humboshot.koillection.data.tag.TagCategoryWrite
import com.humboshot.koillection.data.tag.TagWrite
import com.humboshot.koillection.offline.OfflineStore
import com.humboshot.koillection.offline.withOfflineFallback
import okhttp3.MultipartBody

object TagRepository {
    private val service: TagService
        get() = ApiClient.getInstance().create(TagService::class.java)

    suspend fun getTags(): Result<List<Tag>> =
        withOfflineFallback(offline = { OfflineStore.tags() }) {
            getAllPages { page -> service.getTags(page) }
                .map { tags -> tags.sortedBy { it.label.lowercase() } }
        }

    suspend fun getTag(id: String): Result<Tag> =
        withOfflineFallback(offline = { OfflineStore.tag(id) }) { service.getTag(id) }

    /** The offline copy gives all items on page 1. */
    suspend fun getTagItems(id: String, page: Int): Result<Page<Item>> =
        withOfflineFallback(
            offline = {
                if (page == 1) OfflineStore.tagItems(id)?.let { Page(it, hasNext = false, totalItems = it.size) }
                else Page(emptyList(), hasNext = false)
            }
        ) {
            service.getTagItems(id, page).map { it.toPage() }
        }

    suspend fun createTag(tag: TagWrite): Result<Tag> = service.createTag(tag)

    suspend fun updateTag(id: String, tag: TagWrite): Result<Tag> = service.updateTag(id, tag)

    suspend fun deleteTag(id: String): Result<Unit> = service.deleteTag(id)

    suspend fun uploadImage(id: String, file: MultipartBody.Part): Result<Tag> = service.uploadImage(id, file)

    suspend fun getCategories(): Result<List<TagCategory>> =
        withOfflineFallback(offline = { OfflineStore.categories() }) {
            getAllPages { page -> service.getCategories(page) }
                .map { categories -> categories.sortedBy { it.label.lowercase() } }
        }

    suspend fun getCategory(id: String): Result<TagCategory> =
        withOfflineFallback(offline = { OfflineStore.category(id) }) { service.getCategory(id) }

    suspend fun createCategory(category: TagCategoryWrite): Result<TagCategory> = service.createCategory(category)

    suspend fun updateCategory(id: String, category: TagCategoryWrite): Result<TagCategory> =
        service.updateCategory(id, category)

    suspend fun deleteCategory(id: String): Result<Unit> = service.deleteCategory(id)
}
