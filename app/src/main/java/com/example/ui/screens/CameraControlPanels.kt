package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.GridStyle
import com.example.data.local.GuidedStageLabels
import com.example.data.local.UserPreferences
import kotlin.math.roundToInt

@Composable
fun CameraTopBar(
    title: String,
    isLocked: Boolean,
    isTorchOn: Boolean,
    hasFlash: Boolean,
    isGridOn: Boolean,
    onExit: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleTorch: () -> Unit,
    onToggleGridSheet: () -> Unit,
    onToggleMinimalMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xCC121419),
        tonalElevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onExit,
                modifier = Modifier.testTag("camera_exit_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Exit Camera",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = if (isLocked) "LOCKED · Tap paper to focus" else "Pinch, drag & rotate overlay",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLocked) MaterialTheme.colorScheme.primary else Color(0xFFB8BCC6)
                )
            }
            IconButton(
                onClick = onToggleLock,
                modifier = Modifier.testTag("camera_lock_button")
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = if (isLocked) "Unlock Overlay" else "Lock Overlay",
                    tint = if (isLocked) MaterialTheme.colorScheme.primary else Color.White
                )
            }
            if (hasFlash) {
                IconButton(
                    onClick = onToggleTorch,
                    modifier = Modifier.testTag("camera_torch_button")
                ) {
                    Icon(
                        imageVector = if (isTorchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        contentDescription = if (isTorchOn) "Turn Flashlight Off" else "Turn Flashlight On",
                        tint = if (isTorchOn) MaterialTheme.colorScheme.primary else Color.White
                    )
                }
            }
            IconButton(
                onClick = onToggleGridSheet,
                modifier = Modifier.testTag("camera_grid_toggle_button")
            ) {
                Icon(
                    imageVector = if (isGridOn) Icons.Filled.Grid4x4 else Icons.Filled.GridOff,
                    contentDescription = "Grid Controls",
                    tint = if (isGridOn) MaterialTheme.colorScheme.secondary else Color.White
                )
            }
            IconButton(
                onClick = onToggleMinimalMode,
                modifier = Modifier.testTag("camera_minimal_mode_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Fullscreen,
                    contentDescription = "Minimal Mode",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
fun CameraControlPanel(
    opacity: Float,
    scale: Float,
    rotation: Float,
    isVisible: Boolean,
    isMirrored: Boolean,
    useProcessed: Boolean,
    hasProcessed: Boolean,
    isGridOn: Boolean,
    isLocked: Boolean,
    showGuidedBar: Boolean,
    hasStages: Boolean,
    onOpacityChange: (Float) -> Unit,
    onScaleDelta: (Float) -> Unit,
    onRotationDelta: (Float) -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleMirror: () -> Unit,
    onToggleProcessed: () -> Unit,
    onToggleGrid: () -> Unit,
    onOpenGridConfig: () -> Unit,
    onToggleGuidedBar: () -> Unit,
    onReset: () -> Unit,
    onTriggerFocus: () -> Unit,
    onOpenEditor: () -> Unit,
    onSwitchImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color(0xD914161C),
        tonalElevation = 8.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Opacity slider row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = "Opacity",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Opacity",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Slider(
                    value = opacity,
                    onValueChange = onOpacityChange,
                    valueRange = 0f..1f,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("camera_opacity_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color(0xFF3A3E4A)
                    )
                )
                Text(
                    text = "${(opacity * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(38.dp)
                )
            }

            // Precision Zoom & Rotation micro-controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactStepperGroup(
                    label = "${(scale * 100).roundToInt()}%",
                    decIcon = Icons.Filled.Remove,
                    incIcon = Icons.Filled.Add,
                    decDesc = "Zoom Out",
                    incDesc = "Zoom In",
                    enabled = !isLocked,
                    onDec = { onScaleDelta(-0.08f) },
                    onInc = { onScaleDelta(0.08f) }
                )
                CompactStepperGroup(
                    label = "${rotation.roundToInt()}°",
                    decIcon = Icons.Filled.RotateLeft,
                    incIcon = Icons.Filled.RotateRight,
                    decDesc = "Rotate Left",
                    incDesc = "Rotate Right",
                    enabled = !isLocked,
                    onDec = { onRotationDelta(-5f) },
                    onInc = { onRotationDelta(5f) }
                )
            }

            // Scrollable Studio Action Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CameraToolPill(
                    icon = if (isVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    label = if (isVisible) "Hide" else "Show",
                    active = !isVisible,
                    testTag = "camera_visibility_button",
                    onClick = onToggleVisibility
                )
                CameraToolPill(
                    icon = Icons.Filled.Contrast,
                    label = if (useProcessed) "Outline" else "Original",
                    active = useProcessed,
                    enabled = hasProcessed || useProcessed,
                    testTag = "camera_outline_toggle",
                    onClick = if (hasProcessed) onToggleProcessed else onOpenEditor
                )
                CameraToolPill(
                    icon = Icons.Filled.Flip,
                    label = "Mirror",
                    active = isMirrored,
                    testTag = "camera_mirror_button",
                    onClick = onToggleMirror
                )
                CameraToolPill(
                    icon = if (isGridOn) Icons.Filled.Grid4x4 else Icons.Filled.GridOff,
                    label = "Grid",
                    active = isGridOn,
                    testTag = "camera_grid_button",
                    onClick = onToggleGrid
                )
                CameraToolPill(
                    icon = Icons.Filled.Tune,
                    label = "Grid Setup",
                    active = false,
                    onClick = onOpenGridConfig
                )
                CameraToolPill(
                    icon = Icons.Filled.Layers,
                    label = if (hasStages) "Stages" else "Guide",
                    active = showGuidedBar,
                    testTag = "camera_guided_button",
                    onClick = onToggleGuidedBar
                )
                CameraToolPill(
                    icon = Icons.Filled.CenterFocusStrong,
                    label = "Focus",
                    active = false,
                    onClick = onTriggerFocus
                )
                CameraToolPill(
                    icon = Icons.Filled.RestartAlt,
                    label = "Reset",
                    active = false,
                    testTag = "camera_reset_button",
                    onClick = onReset
                )
                CameraToolPill(
                    icon = Icons.Filled.AutoFixHigh,
                    label = "Editor",
                    active = false,
                    onClick = onOpenEditor
                )
                CameraToolPill(
                    icon = Icons.Filled.AutoAwesome,
                    label = "Image",
                    active = false,
                    onClick = onSwitchImage
                )
            }
        }
    }
}

@Composable
private fun CompactStepperGroup(
    label: String,
    decIcon: ImageVector,
    incIcon: ImageVector,
    decDesc: String,
    incDesc: String,
    enabled: Boolean,
    onDec: () -> Unit,
    onInc: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFF232630)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDec, enabled = enabled) {
                Icon(
                    imageVector = decIcon,
                    contentDescription = decDesc,
                    tint = if (enabled) Color.White else Color.Gray,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) Color.White else Color.Gray,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
            IconButton(onClick = onInc, enabled = enabled) {
                Icon(
                    imageVector = incIcon,
                    contentDescription = incDesc,
                    tint = if (enabled) Color.White else Color.Gray,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CameraToolPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean = true,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val bg = when {
        active -> MaterialTheme.colorScheme.primary
        else -> Color(0xFF252933)
    }
    val fg = when {
        active -> MaterialTheme.colorScheme.onPrimary
        enabled -> Color(0xFFECEAE4)
        else -> Color(0xFF7B7F8B)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
fun GuidedStagesBar(
    activeStageIndex: Int,
    stageCount: Int,
    isGenerating: Boolean,
    onSelectStage: (Int) -> Unit,
    onGenerateStages: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xE014171E),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (stageCount > 0) "Guided Mode · Same Alignment" else "Guided Drawing Stages",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Guided Bar",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (stageCount == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Split into 5 progressive tracing layers locally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFC5C7CE),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !isGenerating, onClick = onGenerateStages)
                    ) {
                        Text(
                            text = if (isGenerating) "Building…" else "Generate 5",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = activeStageIndex == -1,
                        onClick = { onSelectStage(-1) },
                        label = { Text("Full Ref", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            labelColor = Color.White
                        )
                    )
                    for (i in 0 until stageCount.coerceAtMost(GuidedStageLabels.size)) {
                        FilterChip(
                            selected = activeStageIndex == i,
                            onClick = { onSelectStage(i) },
                            label = {
                                Text(
                                    "${i + 1}. ${GuidedStageLabels[i]}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                labelColor = Color.White
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GridQuickConfigCard(
    prefs: UserPreferences,
    onToggleEnabled: (Boolean) -> Unit,
    onRowsChange: (Int) -> Unit,
    onColsChange: (Int) -> Unit,
    onThicknessChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onStyleChange: (GridStyle) -> Unit,
    onToggleCoords: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xEB15181F),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Drawing Grid System",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = prefs.gridEnabled,
                        onCheckedChange = onToggleEnabled
                    )
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Grid Settings",
                            tint = Color.White
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GridStyle.entries.forEach { style ->
                    FilterChip(
                        selected = prefs.gridStyle == style,
                        onClick = { onStyleChange(style) },
                        label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = Color(0xFF00243C),
                            labelColor = Color.White
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Rows: ${prefs.gridRows}", style = MaterialTheme.typography.labelMedium, color = Color.White)
                CompactStepperGroup(
                    label = "${prefs.gridRows}",
                    decIcon = Icons.Filled.Remove,
                    incIcon = Icons.Filled.Add,
                    decDesc = "Decrease Rows",
                    incDesc = "Increase Rows",
                    enabled = true,
                    onDec = { onRowsChange(prefs.gridRows - 1) },
                    onInc = { onRowsChange(prefs.gridRows + 1) }
                )
                Text("Cols: ${prefs.gridCols}", style = MaterialTheme.typography.labelMedium, color = Color.White)
                CompactStepperGroup(
                    label = "${prefs.gridCols}",
                    decIcon = Icons.Filled.Remove,
                    incIcon = Icons.Filled.Add,
                    decDesc = "Decrease Columns",
                    incDesc = "Increase Columns",
                    enabled = true,
                    onDec = { onColsChange(prefs.gridCols - 1) },
                    onInc = { onColsChange(prefs.gridCols + 1) }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Opacity", style = MaterialTheme.typography.labelSmall, color = Color(0xFFC5C7CE), modifier = Modifier.width(62.dp))
                Slider(
                    value = prefs.gridOpacity,
                    onValueChange = onOpacityChange,
                    valueRange = 0.1f..1.0f,
                    modifier = Modifier.weight(1f)
                )
                Text("${(prefs.gridOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Weight", style = MaterialTheme.typography.labelSmall, color = Color(0xFFC5C7CE), modifier = Modifier.width(62.dp))
                Slider(
                    value = prefs.gridThickness,
                    onValueChange = onThicknessChange,
                    valueRange = 0.5f..4.5f,
                    modifier = Modifier.weight(1f)
                )
                Text("${String.format("%.1f", prefs.gridThickness)}", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Coordinate Labels (A1, B2…)", style = MaterialTheme.typography.bodySmall, color = Color.White)
                Switch(checked = prefs.showGridCoordinates, onCheckedChange = onToggleCoords)
            }
        }
    }
}
