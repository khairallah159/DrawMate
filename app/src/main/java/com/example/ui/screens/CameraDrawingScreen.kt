package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.local.DrawingEntity
import com.example.data.local.GridStyle
import com.example.data.local.UserPreferences
import com.example.ui.components.GridOverlayCanvas
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CameraDrawingScreen(
    drawing: DrawingEntity?,
    prefs: UserPreferences,
    isGeneratingStages: Boolean,
    onExit: () -> Unit,
    onImportImage: () -> Unit,
    onOpenEditor: (DrawingEntity) -> Unit,
    onPersistOverlay: (
        drawing: DrawingEntity,
        opacity: Float,
        scale: Float,
        rotation: Float,
        offsetX: Float,
        offsetY: Float,
        isMirrored: Boolean,
        useProcessed: Boolean,
        activeStageIndex: Int
    ) -> Unit,
    onGenerateStages: (Long) -> Unit,
    onSetGridEnabled: (Boolean) -> Unit,
    onSetGridRows: (Int) -> Unit,
    onSetGridCols: (Int) -> Unit,
    onSetGridThickness: (Float) -> Unit,
    onSetGridOpacity: (Float) -> Unit,
    onSetGridStyle: (GridStyle) -> Unit,
    onSetShowGridCoords: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current

    BackHandler(onBack = onExit)

    // Keep display awake while tracing on paper
    DisposableEffect(prefs.keepScreenAwake) {
        val previous = view.keepScreenOn
        view.keepScreenOn = prefs.keepScreenAwake
        onDispose { view.keepScreenOn = previous }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (!hasCameraPermission) {
        CameraPermissionGate(
            onGrantPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                )
            },
            onExit = onExit
        )
        return
    }

    // Live overlay state synced with active drawing ID
    val drawingId = drawing?.id ?: -1L
    var opacity by remember(drawingId) { mutableFloatStateOf(drawing?.overlayOpacity ?: prefs.defaultOpacity) }
    var scale by remember(drawingId) { mutableFloatStateOf(drawing?.overlayScale ?: 1f) }
    var rotation by remember(drawingId) { mutableFloatStateOf(drawing?.overlayRotation ?: 0f) }
    var offsetX by remember(drawingId) { mutableFloatStateOf(drawing?.overlayOffsetX ?: 0f) }
    var offsetY by remember(drawingId) { mutableFloatStateOf(drawing?.overlayOffsetY ?: 0f) }
    var isMirrored by remember(drawingId) { mutableStateOf(drawing?.isMirrored ?: false) }
    var useProcessed by remember(drawingId) { mutableStateOf(drawing?.useProcessedOverlay ?: false) }
    var activeStageIndex by remember(drawingId) { mutableIntStateOf(drawing?.activeStageIndex ?: -1) }

    var isLocked by remember { mutableStateOf(false) }
    var isOverlayVisible by remember { mutableStateOf(true) }
    var isMinimalMode by remember { mutableStateOf(false) }
    var showGridSheet by remember { mutableStateOf(false) }
    var showGuidedBar by remember { mutableStateOf(false) }

    var isTorchOn by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var focusIndicator by remember { mutableStateOf<Offset?>(null) }

    // Clear focus ring after brief animation
    LaunchedEffect(focusIndicator) {
        if (focusIndicator != null) {
            delay(950L)
            focusIndicator = null
        }
    }

    fun persistNow() {
        drawing?.let { d ->
            onPersistOverlay(
                d, opacity, scale, rotation, offsetX, offsetY,
                isMirrored, useProcessed, activeStageIndex
            )
        }
    }

    fun triggerAutofocus(point: Offset) {
        val pv = previewViewRef ?: return
        val cam = cameraRef ?: return
        val factory = pv.meteringPointFactory
        val meteringPoint = factory.createPoint(point.x, point.y)
        val action = FocusMeteringAction.Builder(meteringPoint, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        runCatching { cam.cameraControl.startFocusAndMetering(action) }
        focusIndicator = point
    }

    val stagePaths = drawing?.guidedStages.orEmpty()
    val processedExists = drawing?.processedPath?.let { File(it).exists() } == true
    val activeImagePath = remember(drawing, useProcessed, activeStageIndex, stagePaths) {
        when {
            drawing == null -> null
            activeStageIndex in stagePaths.indices && File(stagePaths[activeStageIndex]).exists() ->
                stagePaths[activeStageIndex]
            useProcessed && drawing.processedPath != null && File(drawing.processedPath).exists() ->
                drawing.processedPath
            else -> drawing.originalPath
        }
    }

    // Release torch & camera when leaving screen
    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraRef?.cameraControl?.enableTorch(false) }
            val providerFuture = ProcessCameraProvider.getInstance(context)
            runCatching {
                if (providerFuture.isDone) providerFuture.get().unbindAll()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Real live rear CameraX preview
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    previewViewRef = this

                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        runCatching {
                            val provider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = surfaceProvider
                            }
                            provider.unbindAll()
                            val camera = provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview
                            )
                            cameraRef = camera
                            hasFlash = camera.cameraInfo.hasFlashUnit()
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Reference Image Overlay Layer (independent transform controls)
        if (isOverlayVisible && activeImagePath != null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = File(activeImagePath),
                    contentDescription = drawing?.title ?: "Drawing Reference Overlay",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize(0.88f)
                        .graphicsLayer {
                            translationX = offsetX
                            translationY = offsetY
                            scaleX = if (isMirrored) -scale else scale
                            scaleY = scale
                            rotationZ = rotation
                            alpha = opacity.coerceIn(0f, 1f)
                        }
                )
            }
        }

        // 3. Matching Precision Grid Overlay Layer
        if (prefs.gridEnabled) {
            GridOverlayCanvas(
                rows = prefs.gridRows,
                cols = prefs.gridCols,
                thicknessDp = prefs.gridThickness,
                opacity = prefs.gridOpacity,
                style = prefs.gridStyle,
                showCoordinates = prefs.showGridCoordinates,
                lineColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 4. Unified Gesture Surface:
        //    - When unlocked: pinch-to-zoom, 2-finger rotate, drag-to-move overlay
        //    - Single tap anywhere triggers CameraX autofocus + exposure metering
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked) {
                    detectTapGestures { offset ->
                        triggerAutofocus(offset)
                    }
                }
                .pointerInput(isLocked, drawingId) {
                    if (!isLocked && drawing != null) {
                        detectTransformGestures { _, pan, zoom, gestureRotate ->
                            scale = (scale * zoom).coerceIn(0.25f, 5.0f)
                            rotation = (rotation + gestureRotate) % 360f
                            offsetX += pan.x
                            offsetY += pan.y
                            persistNow()
                        }
                    }
                }
        )

        // 5. Animated Autofocus Ring Feedback
        focusIndicator?.let { pos ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color(0xFFF2A93B),
                    radius = 30.dp.toPx(),
                    center = pos,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFFF2A93B).copy(alpha = 0.2f),
                    radius = 14.dp.toPx(),
                    center = pos
                )
            }
        }

        // 6. Empty Overlay Prompt if no drawing selected
        if (drawing == null && !isMinimalMode) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xDD15181F),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No Reference Selected",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Import a photo or illustration to begin tracing on paper.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBCED6),
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = onImportImage) {
                        Text("Import Image")
                    }
                }
            }
        }

        // 7. Minimal Mode Floating Controls (when distracted-free tracing mode is active)
        AnimatedVisibility(
            visible = isMinimalMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallFloatingActionButton(
                    onClick = { isMinimalMode = false },
                    containerColor = Color(0xCC16181D),
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Filled.FullscreenExit, contentDescription = "Exit Minimal Mode")
                }
                SmallFloatingActionButton(
                    onClick = {
                        isLocked = !isLocked
                        if (prefs.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    containerColor = if (isLocked) MaterialTheme.colorScheme.primary else Color(0xCC16181D),
                    contentColor = if (isLocked) MaterialTheme.colorScheme.onPrimary else Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        if (isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = "Toggle Lock"
                    )
                }
            }
        }

        // 8. Standard Studio Top Bar
        AnimatedVisibility(
            visible = !isMinimalMode,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            CameraTopBar(
                title = drawing?.title ?: "Live Camera Studio",
                isLocked = isLocked,
                isTorchOn = isTorchOn,
                hasFlash = hasFlash,
                isGridOn = prefs.gridEnabled,
                onExit = onExit,
                onToggleLock = {
                    isLocked = !isLocked
                    if (prefs.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onToggleTorch = {
                    val next = !isTorchOn
                    isTorchOn = next
                    runCatching { cameraRef?.cameraControl?.enableTorch(next) }
                },
                onToggleGridSheet = { showGridSheet = !showGridSheet; if (showGridSheet) showGuidedBar = false },
                onToggleMinimalMode = { isMinimalMode = true; showGridSheet = false }
            )
        }

        // 9. Bottom Dock: Optional Guided Bar, Optional Grid Drawer, and Floating Control Panel
        AnimatedVisibility(
            visible = !isMinimalMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(visible = showGridSheet) {
                    GridQuickConfigCard(
                        prefs = prefs,
                        onToggleEnabled = onSetGridEnabled,
                        onRowsChange = onSetGridRows,
                        onColsChange = onSetGridCols,
                        onThicknessChange = onSetGridThickness,
                        onOpacityChange = onSetGridOpacity,
                        onStyleChange = onSetGridStyle,
                        onToggleCoords = onSetShowGridCoords,
                        onClose = { showGridSheet = false }
                    )
                }

                AnimatedVisibility(visible = showGuidedBar && drawing != null) {
                    drawing?.let { d ->
                        GuidedStagesBar(
                            activeStageIndex = activeStageIndex,
                            stageCount = stagePaths.size,
                            isGenerating = isGeneratingStages,
                            onSelectStage = { idx ->
                                activeStageIndex = idx
                                persistNow()
                            },
                            onGenerateStages = { onGenerateStages(d.id) },
                            onClose = { showGuidedBar = false }
                        )
                    }
                }

                CameraControlPanel(
                    opacity = opacity,
                    scale = scale,
                    rotation = rotation,
                    isVisible = isOverlayVisible,
                    isMirrored = isMirrored,
                    useProcessed = useProcessed,
                    hasProcessed = processedExists,
                    isGridOn = prefs.gridEnabled,
                    isLocked = isLocked,
                    showGuidedBar = showGuidedBar,
                    hasStages = stagePaths.isNotEmpty(),
                    onOpacityChange = {
                        opacity = it
                        persistNow()
                    },
                    onScaleDelta = { delta ->
                        scale = (scale + delta).coerceIn(0.25f, 5.0f)
                        persistNow()
                    },
                    onRotationDelta = { delta ->
                        rotation = (rotation + delta) % 360f
                        persistNow()
                    },
                    onToggleVisibility = { isOverlayVisible = !isOverlayVisible },
                    onToggleMirror = {
                        isMirrored = !isMirrored
                        persistNow()
                    },
                    onToggleProcessed = {
                        useProcessed = !useProcessed
                        activeStageIndex = -1
                        persistNow()
                    },
                    onToggleGrid = { onSetGridEnabled(!prefs.gridEnabled) },
                    onOpenGridConfig = {
                        showGridSheet = !showGridSheet
                        if (showGridSheet) showGuidedBar = false
                    },
                    onToggleGuidedBar = {
                        showGuidedBar = !showGuidedBar
                        if (showGuidedBar) showGridSheet = false
                    },
                    onReset = {
                        scale = 1f
                        rotation = 0f
                        offsetX = 0f
                        offsetY = 0f
                        isMirrored = false
                        activeStageIndex = -1
                        persistNow()
                        if (prefs.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onTriggerFocus = {
                        val pv = previewViewRef
                        if (pv != null) {
                            triggerAutofocus(Offset(pv.width / 2f, pv.height / 2f))
                        }
                    },
                    onOpenEditor = {
                        drawing?.let { onOpenEditor(it) } ?: onImportImage()
                    },
                    onSwitchImage = onImportImage
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionGate(
    onGrantPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = "Camera Required",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Camera Access Needed",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "DrawMate uses your rear camera locally to display your physical paper underneath your reference image. Photos are never uploaded.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onGrantPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("grant_camera_permission_button")
                ) {
                    Text("Grant Camera Permission")
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open App Settings")
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Back to Home")
                }
            }
        }
    }
}
