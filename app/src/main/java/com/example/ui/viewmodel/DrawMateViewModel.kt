package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DrawingCollection
import com.example.data.local.DrawingEntity
import com.example.data.local.DrawingStatus
import com.example.data.local.GridStyle
import com.example.data.local.ImageMode
import com.example.data.local.UserPreferences
import com.example.data.repository.DrawingRepository
import com.example.image.ImageProcessor
import com.example.image.ProcessingParams
import com.example.ui.navigation.DrawMateTab
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditorUiState(
    val drawingId: Long? = null,
    val params: ProcessingParams = ProcessingParams(),
    val previewBitmap: Bitmap? = null,
    val originalBitmap: Bitmap? = null,
    val isProcessing: Boolean = false,
    val isGeneratingStages: Boolean = false,
    val showOriginalCompare: Boolean = false,
    val showGridPreview: Boolean = false,
    val statusMessage: String? = null
)

data class DrawMateUiState(
    val drawings: List<DrawingEntity> = emptyList(),
    val collections: List<DrawingCollection> = emptyList(),
    val prefs: UserPreferences = UserPreferences(),
    val selectedTab: DrawMateTab = DrawMateTab.HOME,
    val activeDrawingId: Long? = null,
    val detailDrawingId: Long? = null,
    val storageBytes: Long = 0L,
    val snackbarMessage: String? = null
) {
    val activeDrawing: DrawingEntity?
        get() = drawings.firstOrNull { it.id == activeDrawingId }
            ?: drawings.firstOrNull { it.id == prefs.lastDrawingId }
            ?: drawings.firstOrNull()

    val detailDrawing: DrawingEntity?
        get() = drawings.firstOrNull { it.id == detailDrawingId }

    val completedCount: Int get() = drawings.count { it.statusEnum == DrawingStatus.COMPLETED }
    val inProgressCount: Int get() = drawings.count { it.statusEnum == DrawingStatus.IN_PROGRESS }
    val notStartedCount: Int get() = drawings.count { it.statusEnum == DrawingStatus.NOT_STARTED }
}

class DrawMateViewModel(
    private val repository: DrawingRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(DrawMateTab.HOME)
    private val _activeDrawingId = MutableStateFlow<Long?>(null)
    private val _detailDrawingId = MutableStateFlow<Long?>(null)
    private val _storageBytes = MutableStateFlow(0L)
    private val _snackbarMessage = MutableStateFlow<String?>(null)

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _isImportSheetVisible = MutableStateFlow(false)
    val isImportSheetVisible: StateFlow<Boolean> = _isImportSheetVisible.asStateFlow()

    private var previewJob: Job? = null
    private var saveOverlayJob: Job? = null
    private var cachedSourcePath: String? = null
    private var cachedSourceBitmap: Bitmap? = null

    val uiState: StateFlow<DrawMateUiState> = combine(
        repository.allDrawings,
        repository.allCollections,
        repository.userPreferences,
        _selectedTab,
        combine(_activeDrawingId, _detailDrawingId, _storageBytes, _snackbarMessage) { a, d, s, m ->
            Quad(a, d, s, m)
        }
    ) { drawings, collections, prefs, tab, quad ->
        DrawMateUiState(
            drawings = drawings,
            collections = collections,
            prefs = prefs,
            selectedTab = tab,
            activeDrawingId = quad.first,
            detailDrawingId = quad.second,
            storageBytes = quad.third,
            snackbarMessage = quad.fourth
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DrawMateUiState()
    )

    init {
        viewModelScope.launch {
            repository.seedStarterLibraryIfNeeded()
            refreshStorageSize()
        }
    }

    fun selectTab(tab: DrawMateTab) {
        if (tab != DrawMateTab.BOOK) _detailDrawingId.value = null
        _selectedTab.value = tab
        if (tab == DrawMateTab.EDITOR) {
            uiState.value.activeDrawing?.let { loadIntoEditor(it) }
        }
        if (tab == DrawMateTab.SETTINGS) {
            refreshStorageSize()
        }
    }

    fun openDrawingDetail(drawing: DrawingEntity) {
        _activeDrawingId.value = drawing.id
        _detailDrawingId.value = drawing.id
        _selectedTab.value = DrawMateTab.BOOK
        viewModelScope.launch { repository.markOpened(drawing) }
    }

    fun closeDrawingDetail() {
        _detailDrawingId.value = null
    }

    fun openInCamera(drawing: DrawingEntity?) {
        drawing?.let {
            _activeDrawingId.value = it.id
            viewModelScope.launch { repository.markOpened(it) }
        }
        _detailDrawingId.value = null
        _selectedTab.value = DrawMateTab.CAMERA
    }

    fun openInEditor(drawing: DrawingEntity) {
        _activeDrawingId.value = drawing.id
        _detailDrawingId.value = null
        _selectedTab.value = DrawMateTab.EDITOR
        loadIntoEditor(drawing)
        viewModelScope.launch { repository.markOpened(drawing) }
    }

    fun showImportSheet() { _isImportSheetVisible.value = true }
    fun hideImportSheet() { _isImportSheetVisible.value = false }
    fun clearSnackbar() { _snackbarMessage.value = null }

    fun createCameraCaptureUri() = repository.storage.createCameraCaptureUri()

    fun importImage(uri: Uri, collectionId: Long? = null, openCameraAfter: Boolean = false) {
        viewModelScope.launch {
            _isImportSheetVisible.value = false
            val result = repository.importDrawingFromUri(uri, collectionId)
            result.onSuccess { drawing ->
                _activeDrawingId.value = drawing.id
                refreshStorageSize()
                if (openCameraAfter) {
                    _selectedTab.value = DrawMateTab.CAMERA
                } else {
                    _detailDrawingId.value = drawing.id
                    _selectedTab.value = DrawMateTab.BOOK
                }
                _snackbarMessage.value = "Imported \"${drawing.title}\" locally"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Unable to import image"
            }
        }
    }

    fun createCollection(name: String, description: String = "") {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createCollection(name, description)
            _snackbarMessage.value = "Collection \"$name\" created"
        }
    }

    fun deleteCollection(collection: DrawingCollection) {
        viewModelScope.launch {
            repository.deleteCollection(collection)
            _snackbarMessage.value = "Collection removed"
        }
    }

    fun updateDrawingDetails(
        drawing: DrawingEntity,
        title: String,
        description: String,
        notes: String,
        collectionId: Long?
    ) {
        viewModelScope.launch {
            repository.saveDrawing(
                drawing.copy(
                    title = title.trim().ifBlank { drawing.title },
                    description = description.trim(),
                    notes = notes.trim(),
                    collectionId = collectionId
                )
            )
            _snackbarMessage.value = "Drawing details saved"
        }
    }

    fun updateDrawingStatus(drawing: DrawingEntity, status: DrawingStatus) {
        viewModelScope.launch {
            repository.updateDrawingStatus(drawing, status)
            _snackbarMessage.value = "Marked as ${status.label}"
        }
    }

    fun deleteDrawing(drawing: DrawingEntity) {
        viewModelScope.launch {
            repository.deleteDrawing(drawing)
            if (_detailDrawingId.value == drawing.id) _detailDrawingId.value = null
            if (_activeDrawingId.value == drawing.id) _activeDrawingId.value = null
            refreshStorageSize()
            _snackbarMessage.value = "Deleted \"${drawing.title}\""
        }
    }

    /**
     * Debounced overlay state persistence so 60/120Hz gestures remain silky smooth.
     */
    fun persistOverlayState(
        drawing: DrawingEntity,
        opacity: Float = drawing.overlayOpacity,
        scale: Float = drawing.overlayScale,
        rotation: Float = drawing.overlayRotation,
        offsetX: Float = drawing.overlayOffsetX,
        offsetY: Float = drawing.overlayOffsetY,
        isMirrored: Boolean = drawing.isMirrored,
        useProcessed: Boolean = drawing.useProcessedOverlay,
        activeStageIndex: Int = drawing.activeStageIndex
    ) {
        saveOverlayJob?.cancel()
        saveOverlayJob = viewModelScope.launch {
            delay(250L)
            val latest = repository.getDrawingById(drawing.id) ?: return@launch
            repository.saveDrawing(
                latest.copy(
                    overlayOpacity = opacity.coerceIn(0f, 1f),
                    overlayScale = scale.coerceIn(0.25f, 5.0f),
                    overlayRotation = rotation,
                    overlayOffsetX = offsetX,
                    overlayOffsetY = offsetY,
                    isMirrored = isMirrored,
                    useProcessedOverlay = useProcessed,
                    activeStageIndex = activeStageIndex,
                    lastOpenedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun loadIntoEditor(drawing: DrawingEntity) {
        val params = ProcessingParams(
            mode = drawing.modeEnum,
            contrast = drawing.contrast,
            brightness = drawing.brightness,
            saturation = drawing.saturation,
            sharpness = drawing.sharpness,
            threshold = drawing.threshold,
            removeBackground = drawing.removeBackground,
            bgTolerance = drawing.bgTolerance
        )
        viewModelScope.launch {
            val bitmap = if (cachedSourcePath == drawing.originalPath && cachedSourceBitmap != null && !cachedSourceBitmap!!.isRecycled) {
                cachedSourceBitmap
            } else {
                repository.storage.loadBitmapForProcessing(drawing.originalPath, maxDimension = 760)?.also {
                    cachedSourcePath = drawing.originalPath
                    cachedSourceBitmap = it
                }
            }
            _editorState.update {
                it.copy(
                    drawingId = drawing.id,
                    params = params,
                    originalBitmap = bitmap,
                    showOriginalCompare = false,
                    statusMessage = null
                )
            }
            if (bitmap != null) scheduleEditorProcessing(bitmap, params)
        }
    }

    fun updateEditorParams(transform: (ProcessingParams) -> ProcessingParams) {
        val current = _editorState.value
        val updated = transform(current.params)
        _editorState.update { it.copy(params = updated, statusMessage = null) }
        current.originalBitmap?.let { src ->
            scheduleEditorProcessing(src, updated)
        }
    }

    fun resetEditorParams() {
        updateEditorParams { ProcessingParams(mode = it.mode) }
    }

    fun toggleEditorCompare() {
        _editorState.update { it.copy(showOriginalCompare = !it.showOriginalCompare) }
    }

    fun toggleEditorGridPreview() {
        _editorState.update { it.copy(showGridPreview = !it.showGridPreview) }
    }

    private fun scheduleEditorProcessing(source: Bitmap, params: ProcessingParams) {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            delay(110L)
            _editorState.update { it.copy(isProcessing = true) }
            val result = ImageProcessor.process(source, params)
            _editorState.update { state ->
                state.copy(
                    previewBitmap = result,
                    isProcessing = false
                )
            }
        }
    }

    fun saveProcessedDrawing(openCameraAfter: Boolean = false) {
        val state = _editorState.value
        val drawingId = state.drawingId ?: return
        val params = state.params
        viewModelScope.launch {
            _editorState.update { it.copy(isProcessing = true) }
            val latest = repository.getDrawingById(drawingId) ?: return@launch
            val highRes = repository.storage.loadBitmapForProcessing(latest.originalPath, maxDimension = 1280)
                ?: return@launch
            val processed = ImageProcessor.process(highRes, params)
            val savedPath = repository.storage.saveProcessedBitmap(drawingId, processed)
            processed.recycle()
            highRes.recycle()

            val updated = latest.copy(
                processedPath = savedPath,
                imageMode = params.mode.name,
                contrast = params.contrast,
                brightness = params.brightness,
                saturation = params.saturation,
                sharpness = params.sharpness,
                threshold = params.threshold,
                removeBackground = params.removeBackground,
                bgTolerance = params.bgTolerance,
                useProcessedOverlay = params.mode != ImageMode.ORIGINAL || params.removeBackground
            )
            repository.saveDrawing(updated)
            refreshStorageSize()
            _editorState.update { it.copy(isProcessing = false, statusMessage = "Saved locally") }
            _snackbarMessage.value = "Processed image saved for tracing"
            if (openCameraAfter) {
                openInCamera(updated)
            }
        }
    }

    fun generateGuidedStagesForDrawing(drawingId: Long) {
        viewModelScope.launch {
            _editorState.update { it.copy(isGeneratingStages = true) }
            val latest = repository.getDrawingById(drawingId) ?: run {
                _editorState.update { it.copy(isGeneratingStages = false) }
                return@launch
            }
            val src = repository.storage.loadBitmapForProcessing(latest.originalPath, maxDimension = 960) ?: run {
                _editorState.update { it.copy(isGeneratingStages = false) }
                return@launch
            }
            val bitmaps = ImageProcessor.generateGuidedStages(src, latest.threshold)
            val paths = bitmaps.mapIndexed { idx, bmp ->
                val p = repository.storage.saveStageBitmap(drawingId, idx, bmp)
                bmp.recycle()
                p
            }
            src.recycle()
            repository.saveDrawing(
                latest.copy(
                    stagePaths = paths.joinToString("|"),
                    activeStageIndex = 0
                )
            )
            refreshStorageSize()
            _editorState.update { it.copy(isGeneratingStages = false, statusMessage = "5 guided stages ready") }
            _snackbarMessage.value = "Generated 5 guided drawing stages"
        }
    }

    // Preferences Actions
    fun setThemeMode(mode: String) { viewModelScope.launch { repository.prefs.setThemeMode(mode) } }
    fun setKeepScreenAwake(enabled: Boolean) { viewModelScope.launch { repository.prefs.setKeepScreenAwake(enabled) } }
    fun setHapticsEnabled(enabled: Boolean) { viewModelScope.launch { repository.prefs.setHapticsEnabled(enabled) } }
    fun setDefaultOpacity(opacity: Float) { viewModelScope.launch { repository.prefs.setDefaultOpacity(opacity) } }
    fun setGridEnabled(enabled: Boolean) { viewModelScope.launch { repository.prefs.setGridEnabled(enabled) } }
    fun setGridRows(rows: Int) { viewModelScope.launch { repository.prefs.setGridRows(rows) } }
    fun setGridCols(cols: Int) { viewModelScope.launch { repository.prefs.setGridCols(cols) } }
    fun setGridThickness(thickness: Float) { viewModelScope.launch { repository.prefs.setGridThickness(thickness) } }
    fun setGridOpacity(opacity: Float) { viewModelScope.launch { repository.prefs.setGridOpacity(opacity) } }
    fun setGridStyle(style: GridStyle) { viewModelScope.launch { repository.prefs.setGridStyle(style) } }
    fun setShowGridCoordinates(show: Boolean) { viewModelScope.launch { repository.prefs.setShowGridCoordinates(show) } }

    fun clearTempCache() {
        viewModelScope.launch {
            val bytes = repository.storage.clearTempCache()
            refreshStorageSize()
            _snackbarMessage.value = if (bytes > 0) {
                "Cleared ${formatBytes(bytes)} temporary cache"
            } else {
                "Temporary cache is already clean"
            }
        }
    }

    private fun refreshStorageSize() {
        viewModelScope.launch {
            _storageBytes.value = repository.storage.getTotalStorageBytes()
        }
    }

    override fun onCleared() {
        super.onCleared()
        previewJob?.cancel()
        saveOverlayJob?.cancel()
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format("%.1f MB", mb)
}

class DrawMateViewModelFactory(
    private val repository: DrawingRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DrawMateViewModel::class.java)) {
            return DrawMateViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
