package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DrawingStatus(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed")
}

enum class ImageMode(val label: String, val shortLabel: String) {
    ORIGINAL("Original", "Orig"),
    GRAYSCALE("Grayscale", "B&W"),
    BLACK_OUTLINES("Black Outlines", "Black"),
    WHITE_OUTLINES("White Outlines", "White"),
    PENCIL_SKETCH("Pencil Sketch", "Sketch"),
    SIMPLIFIED_OUTLINES("Simplified", "Simple")
}

enum class GridStyle(val label: String) {
    STANDARD("Square"),
    THIRDS("Thirds"),
    DIAGONAL("Diagonal"),
    DOTTED("Dots")
}

@Entity(tableName = "collections")
data class DrawingCollection(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "drawings")
data class DrawingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val notes: String = "",
    val collectionId: Long? = null,
    val status: String = DrawingStatus.NOT_STARTED.name,
    val originalPath: String,
    val processedPath: String? = null,
    val imageMode: String = ImageMode.ORIGINAL.name,
    val contrast: Float = 1.0f,
    val brightness: Float = 0.0f,
    val saturation: Float = 1.0f,
    val sharpness: Float = 0.0f,
    val threshold: Float = 0.42f,
    val removeBackground: Boolean = false,
    val bgTolerance: Float = 0.14f,
    // Saved camera overlay alignment & controls
    val overlayOpacity: Float = 0.55f,
    val overlayScale: Float = 1.0f,
    val overlayRotation: Float = 0.0f,
    val overlayOffsetX: Float = 0.0f,
    val overlayOffsetY: Float = 0.0f,
    val isMirrored: Boolean = false,
    val useProcessedOverlay: Boolean = false,
    // Guided drawing stage paths stored separated by '|'
    val stagePaths: String = "",
    val activeStageIndex: Int = -1,
    val dateAdded: Long = System.currentTimeMillis(),
    val dateStarted: Long? = null,
    val dateCompleted: Long? = null,
    val lastOpenedAt: Long = System.currentTimeMillis()
) {
    val statusEnum: DrawingStatus
        get() = runCatching { DrawingStatus.valueOf(status) }.getOrDefault(DrawingStatus.NOT_STARTED)

    val modeEnum: ImageMode
        get() = runCatching { ImageMode.valueOf(imageMode) }.getOrDefault(ImageMode.ORIGINAL)

    val guidedStages: List<String>
        get() = if (stagePaths.isBlank()) emptyList() else stagePaths.split("|").filter { it.isNotBlank() }

    val activeDisplayPath: String
        get() = processedPath?.takeIf { useProcessedOverlay && java.io.File(it).exists() } ?: originalPath
}

val GuidedStageLabels = listOf(
    "Basic Shapes",
    "Main Outlines",
    "Key Features",
    "Secondary Details",
    "Shading & Finish"
)
