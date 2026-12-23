package com.humboshot.koillection.offline

import com.humboshot.koillection.data.collection.KCollection
import com.humboshot.koillection.data.item.Item
import com.humboshot.koillection.data.tag.Tag
import org.junit.Assert.assertEquals
import org.junit.Test

class ImagePlanTest {
    @Test
    fun light_usesSmallThumbnail() {
        assertEquals(listOf(ImageJob("s.jpg")), ImagePlan.light("s.jpg", "l.jpg", "o.jpg"))
    }

    @Test
    fun light_withoutSmallThumbnail_reducesLargeImageForTheListPath() {
        assertEquals(
            listOf(ImageJob("o.jpg", source = "l.jpg", maxSize = ImagePlan.LIGHT_SIZE)),
            ImagePlan.light(null, "l.jpg", "o.jpg")
        )
    }

    @Test
    fun light_withoutImage_hasNoJob() {
        assertEquals(emptyList<ImageJob>(), ImagePlan.light(null, null, null))
    }

    @Test
    fun full_keepsBothThumbnails() {
        assertEquals(listOf(ImageJob("l.jpg"), ImageJob("s.jpg")), ImagePlan.full("s.jpg", "l.jpg", "o.jpg"))
    }

    @Test
    fun full_withOnlyOriginal_reducesItOnce() {
        // The list and the detail screen both ask for the original, so one reduced file is enough.
        assertEquals(
            listOf(ImageJob("o.jpg", maxSize = ImagePlan.DETAIL_SIZE)),
            ImagePlan.full(null, null, "o.jpg")
        )
    }

    @Test
    fun full_withoutSmallThumbnail_addsReducedListImage() {
        assertEquals(
            listOf(ImageJob("l.jpg"), ImageJob("o.jpg", source = "l.jpg", maxSize = ImagePlan.LIST_SIZE)),
            ImagePlan.full(null, "l.jpg", "o.jpg")
        )
    }

    @Test
    fun snapshot_lightHasNoTagImages_andRemovesDuplicates() {
        val items = listOf(item("1", small = "same.jpg"), item("2", small = "same.jpg"))
        val tags = listOf(Tag(id = "t", label = "Tag", description = null, imageSmallThumbnail = "tag.jpg", category = null))

        val jobs = ImagePlan.forSnapshot(SyncMode.LIGHT, listOf(collection("c.jpg")), items, emptyList(), tags, user = null)

        assertEquals(listOf(ImageJob("c.jpg", maxSize = ImagePlan.LIGHT_SIZE), ImageJob("same.jpg")), jobs)
    }

    @Test
    fun snapshot_fullHasTagImages() {
        val tags = listOf(Tag(id = "t", label = "Tag", description = null, imageSmallThumbnail = "tag.jpg", category = null))

        val jobs = ImagePlan.forSnapshot(SyncMode.FULL, emptyList(), emptyList(), emptyList(), tags, user = null)

        assertEquals(listOf(ImageJob("tag.jpg")), jobs)
    }

    private fun item(id: String, small: String?) = Item(
        id = id,
        name = "Item $id",
        collection = "/api/collections/c",
        image = null,
        imageSmallThumbnail = small,
        imageLargeThumbnail = null,
        visibility = "public",
        createdAt = "2026-01-01T00:00:00+00:00",
        updatedAt = null,
    )

    private fun collection(image: String?) = KCollection(
        color = "#ffffff",
        createdAt = "2026-01-01T00:00:00+00:00",
        finalVisibility = "public",
        id = "c",
        image = image,
        itemsDefaultTemplate = null,
        owner = null,
        parent = null,
        parentVisibility = null,
        scrapedFromUrl = null,
        seenCounter = 0,
        title = "Collection",
        updatedAt = null,
        visibility = "public",
    )
}
