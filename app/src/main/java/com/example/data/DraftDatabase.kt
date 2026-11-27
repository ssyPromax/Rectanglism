package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.CanvasDocument
import com.example.model.DraftSummary
import com.example.model.PipLayer
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey val id: String,
    val title: String,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val backgroundColor: Long,
    val backgroundImagePath: String?,
    val transparentBackground: Boolean,
    val layersJson: String,
    val layerCount: Int,
    val thumbnailPath: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Dao
interface DraftDao {
    @Query("SELECT * FROM drafts ORDER BY updatedAt DESC")
    fun observeAllDrafts(): Flow<List<DraftEntity>>

    @Query("SELECT * FROM drafts WHERE id = :id LIMIT 1")
    suspend fun getDraftById(id: String): DraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDraft(draft: DraftEntity)

    @Query("UPDATE drafts SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameDraft(id: String, title: String, updatedAt: Long)

    @Query("DELETE FROM drafts WHERE id = :id")
    suspend fun deleteDraftById(id: String)
}

@Database(entities = [DraftEntity::class], version = 1, exportSchema = false)
abstract class RectanglismDatabase : RoomDatabase() {
    abstract fun draftDao(): DraftDao

    companion object {
        @Volatile
        private var INSTANCE: RectanglismDatabase? = null

        fun getInstance(context: Context): RectanglismDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RectanglismDatabase::class.java,
                    "rectanglism_drafts.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class DraftRepository(private val draftDao: DraftDao) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val layerListAdapter = moshi.adapter<List<PipLayer>>(
        Types.newParameterizedType(List::class.java, PipLayer::class.java)
    )

    val allDraftSummaries: Flow<List<DraftSummary>> = draftDao.observeAllDrafts().map { list ->
        list.map { entity ->
            DraftSummary(
                id = entity.id,
                title = entity.title,
                canvasWidth = entity.canvasWidth,
                canvasHeight = entity.canvasHeight,
                layerCount = entity.layerCount,
                backgroundColor = entity.backgroundColor,
                thumbnailPath = entity.thumbnailPath,
                updatedAt = entity.updatedAt
            )
        }
    }

    suspend fun loadDocument(id: String): CanvasDocument? {
        val entity = draftDao.getDraftById(id) ?: return null
        val layers = try {
            layerListAdapter.fromJson(entity.layersJson).orEmpty()
        } catch (_: Throwable) {
            emptyList()
        }
        return CanvasDocument(
            id = entity.id,
            title = entity.title,
            canvasWidth = entity.canvasWidth,
            canvasHeight = entity.canvasHeight,
            backgroundColor = entity.backgroundColor,
            backgroundImagePath = entity.backgroundImagePath,
            transparentBackground = entity.transparentBackground,
            layers = layers,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt
        )
    }

    suspend fun saveDocument(doc: CanvasDocument, thumbnailPath: String?) {
        val json = layerListAdapter.toJson(doc.layers)
        val existingThumb = thumbnailPath ?: draftDao.getDraftById(doc.id)?.thumbnailPath
        draftDao.upsertDraft(
            DraftEntity(
                id = doc.id,
                title = doc.title,
                canvasWidth = doc.canvasWidth,
                canvasHeight = doc.canvasHeight,
                backgroundColor = doc.backgroundColor,
                backgroundImagePath = doc.backgroundImagePath,
                transparentBackground = doc.transparentBackground,
                layersJson = json,
                layerCount = doc.layers.size,
                thumbnailPath = existingThumb,
                createdAt = doc.createdAt,
                updatedAt = doc.updatedAt
            )
        )
    }

    suspend fun renameDraft(id: String, newTitle: String) {
        draftDao.renameDraft(id, newTitle, System.currentTimeMillis())
    }

    suspend fun duplicateDraft(id: String): CanvasDocument? {
        val original = loadDocument(id) ?: return null
        val now = System.currentTimeMillis()
        val copy = original.copy(
            id = java.util.UUID.randomUUID().toString(),
            title = "${original.title} 副本",
            createdAt = now,
            updatedAt = now
        )
        saveDocument(copy, thumbnailPath = null)
        return copy
    }

    suspend fun deleteDraft(id: String) {
        val entity = draftDao.getDraftById(id)
        entity?.thumbnailPath?.let { path ->
            runCatching { File(path).delete() }
        }
        draftDao.deleteDraftById(id)
    }
}
