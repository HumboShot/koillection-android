package com.humboshot.koillection.offline

import com.humboshot.koillection.data.collection.KCollection
import com.humboshot.koillection.data.datum.Datum
import com.humboshot.koillection.data.item.Item
import com.humboshot.koillection.data.tag.Tag
import com.humboshot.koillection.data.user.User

/**
 * One image file of the offline copy.
 *
 * @param path the image path that the screens ask for.
 * @param source the image path to download. It is not [path] when a thumbnail is missing.
 * @param maxSize null to keep the exact file, or the largest width and height of a reduced file.
 */
data class ImageJob(val path: String, val source: String = path, val maxSize: Int? = null)

/**
 * Which images each sync mode downloads. The paths match the paths that the screens ask for:
 * lists ask for `imageSmallThumbnail ?: image`, detail screens for `imageLargeThumbnail ?: image`.
 */
object ImagePlan {
    const val LIGHT_SIZE = 256
    const val LIST_SIZE = 512
    const val DETAIL_SIZE = 1024

    fun forSnapshot(
        mode: SyncMode,
        collections: List<KCollection>,
        items: List<Item>,
        data: List<Datum>,
        tags: List<Tag>,
        user: User?,
    ): List<ImageJob> {
        val jobs = buildList {
            val collectionSize = if (mode == SyncMode.FULL) LIST_SIZE else LIGHT_SIZE
            collections.forEach { collection -> collection.image?.let { add(ImageJob(it, maxSize = collectionSize)) } }
            user?.avatar?.let { add(ImageJob(it, maxSize = LIGHT_SIZE)) }
            when (mode) {
                SyncMode.LIGHT -> items.forEach { addAll(light(it.imageSmallThumbnail, it.imageLargeThumbnail, it.image)) }
                SyncMode.FULL -> {
                    items.forEach { addAll(full(it.imageSmallThumbnail, it.imageLargeThumbnail, it.image)) }
                    data.forEach { addAll(full(it.imageSmallThumbnail, it.imageLargeThumbnail, it.image)) }
                    tags.forEach { tag ->
                        val small = tag.imageSmallThumbnail
                        when {
                            small != null -> add(ImageJob(small))
                            tag.image != null -> add(ImageJob(tag.image, maxSize = LIGHT_SIZE))
                        }
                    }
                }
            }
        }
        // A path can be in more than one object. Keep the first job, which is the larger one for an item.
        return jobs.distinctBy { it.path to (it.maxSize == null) }
    }

    /** Only the image of the lists: the small thumbnail, or a reduced copy of a larger image. */
    fun light(small: String?, large: String?, original: String?): List<ImageJob> = when {
        small != null -> listOf(ImageJob(small))
        original != null -> listOf(ImageJob(original, source = large ?: original, maxSize = LIGHT_SIZE))
        else -> emptyList()
    }

    /** The image of the detail screen and the image of the lists. */
    fun full(small: String?, large: String?, original: String?): List<ImageJob> = buildList {
        when {
            large != null -> add(ImageJob(large))
            original != null -> add(ImageJob(original, maxSize = DETAIL_SIZE))
        }
        when {
            small != null -> add(ImageJob(small))
            // The list asks for the original. A reduced copy is already there when there is no large thumbnail.
            original != null && large != null -> add(ImageJob(original, source = large, maxSize = LIST_SIZE))
        }
    }
}
