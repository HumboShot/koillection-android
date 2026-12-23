package com.humboshot.koillection.offline

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction

/*
 * The offline copy. Each row keeps the API object as JSON, plus the columns that the queries need.
 * The copy is a cache that a new sync can fill again, so a schema change only needs a higher version:
 * the database then starts empty (see fallbackToDestructiveMigration).
 */

@Entity(tableName = "collections", indices = [Index("parentId")])
data class CollectionEntity(
    @PrimaryKey val id: String,
    val parentId: String?,
    val json: String,
)

@Entity(tableName = "items", indices = [Index("collectionId")])
data class ItemEntity(
    @PrimaryKey val id: String,
    val collectionId: String?,
    /** The name in lower case, for the search. */
    val searchName: String,
    val json: String,
)

@Entity(tableName = "data", indices = [Index("itemId"), Index("collectionId")])
data class DatumEntity(
    @PrimaryKey val id: String,
    val itemId: String?,
    val collectionId: String?,
    val json: String,
)

@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey val id: String,
    val json: String,
)

@Entity(tableName = "tag_categories")
data class TagCategoryEntity(
    @PrimaryKey val id: String,
    val json: String,
)

@Entity(tableName = "item_tags", primaryKeys = ["itemId", "tagId"], indices = [Index("tagId")])
data class ItemTagEntity(
    val itemId: String,
    val tagId: String,
)

/** One row only. It tells which account the copy belongs to, and when and how it was made. */
@Entity(tableName = "sync_info")
data class SyncInfoEntity(
    @PrimaryKey val key: Int = 0,
    val mode: String,
    val syncedAt: Long,
    val serverUrl: String,
    val username: String,
    val userJson: String?,
    val collectionCount: Int,
    val itemCount: Int,
)

/** Everything that one sync writes. */
class OfflineSnapshot(
    val info: SyncInfoEntity,
    val collections: List<CollectionEntity>,
    val items: List<ItemEntity>,
    val data: List<DatumEntity>,
    val tags: List<TagEntity>,
    val categories: List<TagCategoryEntity>,
    val itemTags: List<ItemTagEntity>,
)

@Dao
abstract class OfflineDao {
    @Query("SELECT * FROM sync_info WHERE `key` = 0")
    abstract suspend fun info(): SyncInfoEntity?

    @Query("SELECT json FROM collections WHERE parentId IS NULL")
    abstract suspend fun rootCollections(): List<String>

    @Query("SELECT json FROM collections WHERE id = :id")
    abstract suspend fun collection(id: String): String?

    @Query("SELECT json FROM collections WHERE parentId = :id")
    abstract suspend fun children(id: String): List<String>

    @Query("SELECT json FROM data WHERE collectionId = :id")
    abstract suspend fun collectionData(id: String): List<String>

    @Query("SELECT json FROM items WHERE collectionId = :id")
    abstract suspend fun collectionItems(id: String): List<String>

    @Query("SELECT json FROM items WHERE id = :id")
    abstract suspend fun item(id: String): String?

    @Query("SELECT json FROM data WHERE itemId = :id")
    abstract suspend fun itemData(id: String): List<String>

    @Query("SELECT tags.json FROM tags JOIN item_tags ON item_tags.tagId = tags.id WHERE item_tags.itemId = :id")
    abstract suspend fun itemTags(id: String): List<String>

    @Query("SELECT json FROM tags")
    abstract suspend fun tags(): List<String>

    @Query("SELECT json FROM tags WHERE id = :id")
    abstract suspend fun tag(id: String): String?

    @Query("SELECT items.json FROM items JOIN item_tags ON item_tags.itemId = items.id WHERE item_tags.tagId = :id")
    abstract suspend fun tagItems(id: String): List<String>

    @Query("SELECT json FROM tag_categories")
    abstract suspend fun categories(): List<String>

    @Query("SELECT json FROM tag_categories WHERE id = :id")
    abstract suspend fun category(id: String): String?

    /** [pattern] is a LIKE pattern in lower case, with `\` as the escape character. */
    @Query("SELECT json FROM items WHERE searchName LIKE :pattern ESCAPE '\\' ORDER BY searchName LIMIT :limit")
    abstract suspend fun searchItems(pattern: String, limit: Int): List<String>

    @Query("DELETE FROM sync_info")
    protected abstract suspend fun deleteInfo()

    @Query("DELETE FROM collections")
    protected abstract suspend fun deleteCollections()

    @Query("DELETE FROM items")
    protected abstract suspend fun deleteItems()

    @Query("DELETE FROM data")
    protected abstract suspend fun deleteData()

    @Query("DELETE FROM tags")
    protected abstract suspend fun deleteTags()

    @Query("DELETE FROM tag_categories")
    protected abstract suspend fun deleteCategories()

    @Query("DELETE FROM item_tags")
    protected abstract suspend fun deleteItemTags()

    @Insert
    protected abstract suspend fun insertInfo(info: SyncInfoEntity)

    @Insert
    protected abstract suspend fun insertCollections(rows: List<CollectionEntity>)

    @Insert
    protected abstract suspend fun insertItems(rows: List<ItemEntity>)

    @Insert
    protected abstract suspend fun insertData(rows: List<DatumEntity>)

    @Insert
    protected abstract suspend fun insertTags(rows: List<TagEntity>)

    @Insert
    protected abstract suspend fun insertCategories(rows: List<TagCategoryEntity>)

    @Insert
    protected abstract suspend fun insertItemTags(rows: List<ItemTagEntity>)

    @Transaction
    open suspend fun clear() {
        deleteInfo()
        deleteItemTags()
        deleteData()
        deleteItems()
        deleteCollections()
        deleteTags()
        deleteCategories()
    }

    /** Replaces the old copy in one transaction, so a reader sees either the old or the new copy. */
    @Transaction
    open suspend fun replace(snapshot: OfflineSnapshot) {
        clear()
        insertCollections(snapshot.collections)
        insertItems(snapshot.items)
        insertData(snapshot.data)
        insertTags(snapshot.tags)
        insertCategories(snapshot.categories)
        insertItemTags(snapshot.itemTags)
        insertInfo(snapshot.info)
    }
}

@Database(
    entities = [
        CollectionEntity::class,
        ItemEntity::class,
        DatumEntity::class,
        TagEntity::class,
        TagCategoryEntity::class,
        ItemTagEntity::class,
        SyncInfoEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class OfflineDatabase : RoomDatabase() {
    abstract fun dao(): OfflineDao

    companion object {
        const val NAME = "offline.db"

        @Volatile
        private var instance: OfflineDatabase? = null

        fun get(context: Context): OfflineDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, OfflineDatabase::class.java, NAME)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
