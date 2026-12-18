package com.example.data.repository

import android.net.Uri
import com.example.R
import com.example.data.local.AppPreferences
import com.example.data.local.DrawingCollection
import com.example.data.local.DrawingDao
import com.example.data.local.DrawingEntity
import com.example.data.local.DrawingStatus
import com.example.data.local.ImageMode
import com.example.data.local.ImageStorageManager
import com.example.data.local.UserPreferences
import com.example.image.ImageProcessor
import com.example.image.ProcessingParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class DrawingRepository(
    private val dao: DrawingDao,
    val storage: ImageStorageManager,
    val prefs: AppPreferences
) {
    val allDrawings: Flow<List<DrawingEntity>> = dao.observeAllDrawings()
    val allCollections: Flow<List<DrawingCollection>> = dao.observeAllCollections()
    val userPreferences: Flow<UserPreferences> = prefs.preferencesFlow

    fun observeDrawing(id: Long): Flow<DrawingEntity?> = dao.observeDrawing(id)

    suspend fun getDrawingById(id: Long): DrawingEntity? = dao.getDrawingById(id)

    suspend fun seedStarterLibraryIfNeeded() {
        val currentPrefs = prefs.preferencesFlow.first()
        if (currentPrefs.sampleSeeded || dao.getDrawingCount() > 0) return

        val wildlifeId = dao.insertCollection(
            DrawingCollection(name = "Wildlife Studies", description = "Feathers, textures & expressive eyes")
        )
        val botanicalId = dao.insertCollection(
            DrawingCollection(name = "Botanical Sketchbook", description = "Leaf silhouettes & organic contours")
        )

        val owlPath = storage.importFromDrawableRes(R.drawable.img_sample_owl_1797624227984, "starter_owl.jpg")
        val monsteraPath = storage.importFromDrawableRes(R.drawable.img_sample_botanical_1797624228779, "starter_monstera.jpg")

        val owlId = dao.insertDrawing(
            DrawingEntity(
                title = "Great Horned Owl",
                description = "Symmetrical portrait ideal for practicing fine plumage strokes",
                notes = "Start with the oval head mass, place eye centerlines early, build ear tufts last.",
                collectionId = wildlifeId,
                status = DrawingStatus.IN_PROGRESS.name,
                originalPath = owlPath,
                imageMode = ImageMode.BLACK_OUTLINES.name,
                threshold = 0.40f,
                overlayOpacity = 0.55f,
                dateStarted = System.currentTimeMillis() - 86_400_000L,
                lastOpenedAt = System.currentTimeMillis()
            )
        )

        val leafId = dao.insertDrawing(
            DrawingEntity(
                title = "Monstera Leaf Study",
                description = "Clean organic curves and negative-space fenestrations",
                notes = "Focus on the outer heart silhouette before blocking in each cutout.",
                collectionId = botanicalId,
                status = DrawingStatus.NOT_STARTED.name,
                originalPath = monsteraPath,
                imageMode = ImageMode.PENCIL_SKETCH.name,
                threshold = 0.44f,
                overlayOpacity = 0.60f,
                lastOpenedAt = System.currentTimeMillis() - 3_600_000L
            )
        )

        // Pre-generate outline preview for the owl so switching Orig/Outline works right away
        storage.loadBitmapForProcessing(owlPath, 800)?.let { src ->
            val proc = ImageProcessor.process(
                src,
                ProcessingParams(mode = ImageMode.WHITE_OUTLINES, threshold = 0.36f)
            )
            val savedPath = storage.saveProcessedBitmap(owlId, proc)
            proc.recycle()
            src.recycle()
            dao.getDrawingById(owlId)?.let { entity ->
                dao.updateDrawing(entity.copy(processedPath = savedPath))
            }
        }

        storage.loadBitmapForProcessing(monsteraPath, 800)?.let { src ->
            val proc = ImageProcessor.process(
                src,
                ProcessingParams(mode = ImageMode.BLACK_OUTLINES, threshold = 0.42f, removeBackground = true)
            )
            val savedPath = storage.saveProcessedBitmap(leafId, proc)
            proc.recycle()
            src.recycle()
            dao.getDrawingById(leafId)?.let { entity ->
                dao.updateDrawing(entity.copy(processedPath = savedPath))
            }
        }

        prefs.setLastDrawingId(owlId)
        prefs.markSampleSeeded()
    }

    suspend fun importDrawingFromUri(
        uri: Uri,
        collectionId: Long? = null,
        titleOverride: String? = null
    ): Result<DrawingEntity> {
        val imported = storage.importFromUri(uri).getOrElse { return Result.failure(it) }
        val defaultOpacity = prefs.preferencesFlow.first().defaultOpacity
        val entity = DrawingEntity(
            title = titleOverride?.trim()?.ifBlank { imported.suggestedTitle } ?: imported.suggestedTitle,
            collectionId = collectionId,
            originalPath = imported.path,
            overlayOpacity = defaultOpacity,
            dateAdded = System.currentTimeMillis(),
            lastOpenedAt = System.currentTimeMillis()
        )
        val id = dao.insertDrawing(entity)
        prefs.setLastDrawingId(id)
        return Result.success(entity.copy(id = id))
    }

    suspend fun saveDrawing(drawing: DrawingEntity) {
        dao.updateDrawing(drawing)
    }

    suspend fun updateDrawingStatus(drawing: DrawingEntity, newStatus: DrawingStatus) {
        val now = System.currentTimeMillis()
        val updated = drawing.copy(
            status = newStatus.name,
            dateStarted = when (newStatus) {
                DrawingStatus.NOT_STARTED -> drawing.dateStarted
                DrawingStatus.IN_PROGRESS -> drawing.dateStarted ?: now
                DrawingStatus.COMPLETED -> drawing.dateStarted ?: now
            },
            dateCompleted = when (newStatus) {
                DrawingStatus.COMPLETED -> now
                else -> null
            }
        )
        dao.updateDrawing(updated)
    }

    suspend fun markOpened(drawing: DrawingEntity) {
        prefs.setLastDrawingId(drawing.id)
        dao.updateDrawing(drawing.copy(lastOpenedAt = System.currentTimeMillis()))
    }

    suspend fun deleteDrawing(drawing: DrawingEntity) {
        storage.deleteDrawingFiles(drawing)
        dao.deleteDrawing(drawing)
    }

    suspend fun createCollection(name: String, description: String = ""): Long {
        return dao.insertCollection(DrawingCollection(name = name.trim(), description = description.trim()))
    }

    suspend fun deleteCollection(collection: DrawingCollection) {
        dao.clearCollectionFromDrawings(collection.id)
        dao.deleteCollection(collection)
    }
}
