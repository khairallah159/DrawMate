package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.DrawingEntity
import com.example.data.local.ImageMode
import com.example.data.local.UserPreferences
import com.example.image.ProcessingParams
import com.example.ui.components.GridOverlayCanvas
import com.example.ui.viewmodel.EditorUiState
import kotlin.math.roundToInt

@Composable
fun ImageEditorScreen(
    drawing: DrawingEntity?,
    editorState: EditorUiState,
    prefs: UserPreferences,
    onImportImage: () -> Unit,
    onUpdateParams: ((ProcessingParams) -> ProcessingParams) -> Unit,
    onResetParams: () -> Unit,
    onToggleCompare: () -> Unit,
    onToggleGridPreview: () -> Unit,
    onSaveProcessed: (Boolean) -> Unit,
    onGenerateStages: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (drawing == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Select an image to edit",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Convert photos to outlines, pencil sketches, or high-contrast tracing layers locally on your phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onImportImage) {
                    Text("Import Reference Image")
                }
            }
        }
        return
    }

    val params = editorState.params
    val displayBitmap = if (editorState.showOriginalCompare) {
        editorState.originalBitmap
    } else {
        editorState.previewBitmap ?: editorState.originalBitmap
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Image Editor",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = drawing.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onToggleGridPreview,
                modifier = Modifier.testTag("editor_grid_button")
            ) {
                Icon(
                    imageVector = if (editorState.showGridPreview) Icons.Filled.Grid4x4 else Icons.Filled.GridOff,
                    contentDescription = "Toggle Grid Preview",
                    tint = if (editorState.showGridPreview) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onToggleCompare,
                modifier = Modifier.testTag("editor_compare_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Compare,
                    contentDescription = "Compare Original vs Processed",
                    tint = if (editorState.showOriginalCompare) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onResetParams,
                modifier = Modifier.testTag("editor_reset_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.RestartAlt,
                    contentDescription = "Reset Adjustments",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Live Preview Stage (checkerboard dark backdrop so transparent BG removal is visible)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(276.dp)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF1E222A)),
            contentAlignment = Alignment.Center
        ) {
            if (displayBitmap != null) {
                Image(
                    bitmap = displayBitmap.asImageBitmap(),
                    contentDescription = drawing.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (editorState.showGridPreview) {
                GridOverlayCanvas(
                    rows = prefs.gridRows,
                    cols = prefs.gridCols,
                    thicknessDp = prefs.gridThickness,
                    opacity = prefs.gridOpacity,
                    style = prefs.gridStyle,
                    showCoordinates = prefs.showGridCoordinates,
                    lineColor = MaterialTheme.colorScheme.secondary
                )
            }
            if (editorState.isProcessing) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xBB101216)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text("Processing locally…", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xCC121419),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = if (editorState.showOriginalCompare) "ORIGINAL" else params.mode.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (editorState.showOriginalCompare) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Controls Scrollable Area
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mode Picker Chips
            Text("Image Mode", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImageMode.entries.forEach { mode ->
                    FilterChip(
                        selected = params.mode == mode,
                        onClick = { onUpdateParams { it.copy(mode = mode) } },
                        label = { Text(mode.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("editor_mode_${mode.name.lowercase()}")
                    )
                }
            }

            // Adjustment Sliders Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (params.mode != ImageMode.ORIGINAL && params.mode != ImageMode.GRAYSCALE) {
                        EditorSlider(
                            label = "Outline Threshold",
                            value = params.threshold,
                            range = 0.08f..0.90f,
                            displayValue = "${(params.threshold * 100).roundToInt()}%",
                            onValueChange = { v -> onUpdateParams { it.copy(threshold = v) } }
                        )
                    }
                    EditorSlider(
                        label = "Contrast",
                        value = params.contrast,
                        range = 0.4f..2.2f,
                        displayValue = "${(params.contrast * 100).roundToInt()}%",
                        onValueChange = { v -> onUpdateParams { it.copy(contrast = v) } }
                    )
                    EditorSlider(
                        label = "Brightness",
                        value = params.brightness,
                        range = -0.45f..0.45f,
                        displayValue = "${if (params.brightness >= 0) "+" else ""}${(params.brightness * 100).roundToInt()}",
                        onValueChange = { v -> onUpdateParams { it.copy(brightness = v) } }
                    )
                    EditorSlider(
                        label = "Saturation",
                        value = params.saturation,
                        range = 0f..2.0f,
                        displayValue = "${(params.saturation * 100).roundToInt()}%",
                        onValueChange = { v -> onUpdateParams { it.copy(saturation = v) } }
                    )
                    EditorSlider(
                        label = "Sharpness",
                        value = params.sharpness,
                        range = 0f..1.5f,
                        displayValue = "${(params.sharpness * 100).roundToInt()}%",
                        onValueChange = { v -> onUpdateParams { it.copy(sharpness = v) } }
                    )
                }
            }

            // Background Removal Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Remove Backdrop", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Makes plain paper or light studio backgrounds transparent for tracing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = params.removeBackground,
                            onCheckedChange = { checked ->
                                onUpdateParams { it.copy(removeBackground = checked) }
                            },
                            modifier = Modifier.testTag("editor_bg_remove_switch")
                        )
                    }
                    if (params.removeBackground) {
                        EditorSlider(
                            label = "BG Tolerance",
                            value = params.bgTolerance,
                            range = 0.04f..0.45f,
                            displayValue = "${(params.bgTolerance * 100).roundToInt()}%",
                            onValueChange = { v -> onUpdateParams { it.copy(bgTolerance = v) } }
                        )
                    }
                }
            }

            // Guided Drawing Stage Generator
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("5-Stage Guided Layers", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (drawing.guidedStages.isEmpty())
                                "Generate progressive tracing steps locally"
                            else
                                "${drawing.guidedStages.size} stages ready in Camera mode",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { onGenerateStages(drawing.id) },
                        enabled = !editorState.isGeneratingStages,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("editor_generate_stages_button")
                    ) {
                        Text(if (editorState.isGeneratingStages) "Working…" else "Generate")
                    }
                }
            }

            // Bottom Save Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onSaveProcessed(false) },
                    enabled = !editorState.isProcessing,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("editor_save_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save")
                }
                Button(
                    onClick = { onSaveProcessed(true) },
                    enabled = !editorState.isProcessing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("editor_save_trace_button")
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save & Trace")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(displayValue, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
