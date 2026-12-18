package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.ImportImageSheet
import com.example.ui.navigation.DrawMateTab
import com.example.ui.screens.CameraDrawingScreen
import com.example.ui.screens.DrawingBookScreen
import com.example.ui.screens.DrawingDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageEditorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DrawMateTheme
import com.example.ui.viewmodel.DrawMateViewModel
import com.example.ui.viewmodel.DrawMateViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as DrawMateApplication
        val factory = DrawMateViewModelFactory(app.repository)

        setContent {
            val viewModel: DrawMateViewModel = viewModel(factory = factory)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val editorState by viewModel.editorState.collectAsStateWithLifecycle()
            val showImportSheet by viewModel.isImportSheetVisible.collectAsStateWithLifecycle()

            DrawMateTheme(themeMode = uiState.prefs.themeMode) {
                DrawMateAppRoot(
                    viewModel = viewModel,
                    uiState = uiState,
                    editorState = editorState,
                    showImportSheet = showImportSheet
                )
            }
        }
    }
}

@Composable
private fun DrawMateAppRoot(
    viewModel: DrawMateViewModel,
    uiState: com.example.ui.viewmodel.DrawMateUiState,
    editorState: com.example.ui.viewmodel.EditorUiState,
    showImportSheet: Boolean
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // 1. Zero-permission Android Photo Picker (JPG, PNG, WebP)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.importImage(it) }
    }

    // 2. Storage Access Framework File Manager
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importImage(it) }
    }

    // 3. Direct Camera Capture via FileProvider
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            viewModel.importImage(uri)
        }
        pendingCameraUri = null
    }

    val isCameraFullScreen = uiState.selectedTab == DrawMateTab.CAMERA

    if (isCameraFullScreen) {
        CameraDrawingScreen(
            drawing = uiState.activeDrawing,
            prefs = uiState.prefs,
            isGeneratingStages = editorState.isGeneratingStages,
            onExit = { viewModel.selectTab(DrawMateTab.HOME) },
            onImportImage = { viewModel.showImportSheet() },
            onOpenEditor = { viewModel.openInEditor(it) },
            onPersistOverlay = { d, opacity, scale, rotation, ox, oy, mirrored, processed, stageIdx ->
                viewModel.persistOverlayState(d, opacity, scale, rotation, ox, oy, mirrored, processed, stageIdx)
            },
            onGenerateStages = { viewModel.generateGuidedStagesForDrawing(it) },
            onSetGridEnabled = viewModel::setGridEnabled,
            onSetGridRows = viewModel::setGridRows,
            onSetGridCols = viewModel::setGridCols,
            onSetGridThickness = viewModel::setGridThickness,
            onSetGridOpacity = viewModel::setGridOpacity,
            onSetGridStyle = viewModel::setGridStyle,
            onSetShowGridCoords = viewModel::setShowGridCoordinates
        )
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    DrawMateTab.entries.forEach { tab ->
                        val selected = uiState.selectedTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (uiState.selectedTab) {
                    DrawMateTab.HOME -> HomeScreen(
                        state = uiState,
                        onOpenCamera = { viewModel.openInCamera(it) },
                        onOpenDrawing = { viewModel.openDrawingDetail(it) },
                        onOpenEditor = { viewModel.openInEditor(it) },
                        onNewDrawing = { viewModel.showImportSheet() },
                        onSeeAllBook = { viewModel.selectTab(DrawMateTab.BOOK) }
                    )

                    DrawMateTab.BOOK -> {
                        val detail = uiState.detailDrawing
                        if (detail != null) {
                            DrawingDetailScreen(
                                drawing = detail,
                                collections = uiState.collections,
                                onBack = { viewModel.closeDrawingDetail() },
                                onOpenCamera = { viewModel.openInCamera(it) },
                                onOpenEditor = { viewModel.openInEditor(it) },
                                onUpdateStatus = { d, s -> viewModel.updateDrawingStatus(d, s) },
                                onSaveDetails = { d, t, desc, notes, colId ->
                                    viewModel.updateDrawingDetails(d, t, desc, notes, colId)
                                },
                                onDelete = { viewModel.deleteDrawing(it) }
                            )
                        } else {
                            DrawingBookScreen(
                                state = uiState,
                                onOpenDrawing = { viewModel.openDrawingDetail(it) },
                                onTraceDrawing = { viewModel.openInCamera(it) },
                                onImportImage = { viewModel.showImportSheet() },
                                onCreateCollection = { name, desc -> viewModel.createCollection(name, desc) }
                            )
                        }
                    }

                    DrawMateTab.EDITOR -> ImageEditorScreen(
                        drawing = uiState.activeDrawing,
                        editorState = editorState,
                        prefs = uiState.prefs,
                        onImportImage = { viewModel.showImportSheet() },
                        onUpdateParams = { viewModel.updateEditorParams(it) },
                        onResetParams = { viewModel.resetEditorParams() },
                        onToggleCompare = { viewModel.toggleEditorCompare() },
                        onToggleGridPreview = { viewModel.toggleEditorGridPreview() },
                        onSaveProcessed = { openCam -> viewModel.saveProcessedDrawing(openCam) },
                        onGenerateStages = { viewModel.generateGuidedStagesForDrawing(it) }
                    )

                    DrawMateTab.CAMERA -> Unit

                    DrawMateTab.SETTINGS -> SettingsScreen(
                        prefs = uiState.prefs,
                        storageBytes = uiState.storageBytes,
                        onSetThemeMode = viewModel::setThemeMode,
                        onSetKeepScreenAwake = viewModel::setKeepScreenAwake,
                        onSetHapticsEnabled = viewModel::setHapticsEnabled,
                        onSetDefaultOpacity = viewModel::setDefaultOpacity,
                        onSetGridEnabled = viewModel::setGridEnabled,
                        onSetGridRows = viewModel::setGridRows,
                        onSetGridCols = viewModel::setGridCols,
                        onSetGridThickness = viewModel::setGridThickness,
                        onSetGridOpacity = viewModel::setGridOpacity,
                        onSetGridStyle = viewModel::setGridStyle,
                        onSetShowGridCoords = viewModel::setShowGridCoordinates,
                        onClearCache = viewModel::clearTempCache
                    )
                }
            }
        }
    }

    if (showImportSheet) {
        ImportImageSheet(
            onDismiss = { viewModel.hideImportSheet() },
            onPickGallery = {
                viewModel.hideImportSheet()
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickFile = {
                viewModel.hideImportSheet()
                filePickerLauncher.launch(arrayOf("image/*"))
            },
            onCaptureCamera = {
                viewModel.hideImportSheet()
                val (uri, _) = viewModel.createCameraCaptureUri()
                pendingCameraUri = uri
                takePictureLauncher.launch(uri)
            }
        )
    }
}
