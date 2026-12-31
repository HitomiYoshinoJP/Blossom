package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BreastShape
import com.example.data.model.FitConcern
import com.example.data.model.FitScanRecord
import com.example.data.model.FrameAnatomy
import com.example.data.model.HrtStage
import com.example.data.model.ProjectionLevel
import com.example.data.model.SizingEngine
import com.example.data.model.SizingRegion
import com.example.data.model.UnitSystem
import com.example.data.model.UserFitProfile
import com.example.viewmodel.DataUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioHomeScreen(
    profileState: DataUiState<UserFitProfile>,
    scansState: DataUiState<List<FitScanRecord>>,
    onStartSelfieScan: () -> Unit,
    onOpenPassport: () -> Unit,
    onOpenConcierge: () -> Unit,
    onSaveCalibration: (Double, UnitSystem, SizingRegion, String, List<String>, FrameAnatomy, HrtStage) -> Unit,
) {
    val profile = (profileState as? DataUiState.Success)?.data ?: UserFitProfile()
    val scans = (scansState as? DataUiState.Success)?.data.orEmpty()
    val latestScan = scans.firstOrNull()

    var heightCm by remember { mutableDoubleStateOf(profile.heightCm) }
    var unitSystem by remember { mutableStateOf(UnitSystem.fromRaw(profile.unitSystem)) }
    var preferredRegion by remember { mutableStateOf(SizingRegion.fromRaw(profile.preferredRegion)) }
    var currentBraSize by remember { mutableStateOf(profile.currentBraSize) }
    var frameAnatomy by remember { mutableStateOf(FrameAnatomy.fromRaw(profile.frameAnatomy)) }
    var hrtStage by remember { mutableStateOf(HrtStage.fromRaw(profile.hrtStage)) }
    val selectedConcerns = remember { mutableStateListOf<String>() }

    LaunchedEffect(
        profile.heightCm,
        profile.unitSystem,
        profile.preferredRegion,
        profile.currentBraSize,
        profile.fitConcerns,
        profile.frameAnatomy,
        profile.hrtStage,
    ) {
        heightCm = profile.heightCm.coerceIn(135.0, 205.0)
        unitSystem = UnitSystem.fromRaw(profile.unitSystem)
        preferredRegion = SizingRegion.fromRaw(profile.preferredRegion)
        currentBraSize = profile.currentBraSize
        frameAnatomy = FrameAnatomy.fromRaw(profile.frameAnatomy)
        hrtStage = HrtStage.fromRaw(profile.hrtStage)
        selectedConcerns.clear()
        selectedConcerns.addAll(profile.fitConcerns)
    }

    val heroPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_atelier_hero_1798728163448)
    } else null

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 1. Editorial Hero & Primary Fit Passport Snapshot
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f)
                    ) {
                        AsyncImage(
                            model = R.drawable.img_atelier_hero_1798728163448,
                            contentDescription = stringResource(R.string.cd_hero_banner),
                            placeholder = heroPreview,
                            error = heroPreview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0x522B1B20),
                                            Color(0xDD2B1B20),
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0x45FAF6F2),
                                    border = BorderStroke(1.dp, Color(0x66FAF6F2)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = Color(0xFFFAF6F2),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "CLOTHED & EPHEMERAL",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFFAF6F2),
                                        )
                                    }
                                }
                                if (latestScan != null) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xFFD9B282),
                                    ) {
                                        Text(
                                            text = "${latestScan.confidenceScore}% CONFIDENCE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF2B1B20),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            if (latestScan != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Column {
                                        Text(
                                            text = "PRIMARY FIT PASSPORT (${preferredRegion.code})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFE8C8A0),
                                        )
                                        Text(
                                            text = latestScan.sizeForRegion(preferredRegion),
                                            style = MaterialTheme.typography.displayLarge,
                                            color = Color(0xFFFAF6F2),
                                        )
                                        Text(
                                            text = "${BreastShape.fromRaw(latestScan.breastShape).displayName} · ${ProjectionLevel.fromRaw(latestScan.projectionLevel).displayName} · Sisters ${latestScan.sisterSizeDown} / ${latestScan.sisterSizeUp}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFEEDDD6),
                                        )
                                    }
                                    Surface(
                                        onClick = onOpenPassport,
                                        shape = CircleShape,
                                        color = Color(0xFFFAF6F2),
                                        modifier = Modifier.testTag("home_open_passport_button")
                                    ) {
                                        Box(
                                            modifier = Modifier.size(48.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = "Open Fit Passport",
                                                tint = Color(0xFF2B1B20),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Column {
                                    Text(
                                        text = "Your Couture Fit Awaits",
                                        style = MaterialTheme.typography.displaySmall,
                                        color = Color(0xFFFAF6F2),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Wear a fitted tee, align with our live 33-point CV reticle, and let Gemini AI calculate your exact international size.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFEEDDD6),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Primary Studio Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onStartSelfieScan,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .testTag("home_start_selfie_scan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = "Launch Guided CV Selfie Scan",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = "Live pose lock · Horizon level · Dual-view AI",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onStartSelfieScan,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("home_import_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Import Photo",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenConcierge,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("home_ask_concierge_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "AI Fit Stylist",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // 3. Anthropometric Calibration Studio Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Biometric Scale Calibration",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = "Anchors computer vision proportions to real millimeters",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Height Slider + Unit Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "HEIGHT ANCHOR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = SizingEngine.formatHeight(heightCm, unitSystem),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                UnitSystem.entries.forEach { unit ->
                                    FilterChip(
                                        selected = unitSystem == unit,
                                        onClick = { unitSystem = unit },
                                        label = { Text(unit.label) },
                                        modifier = Modifier.testTag("unit_chip_${unit.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        Slider(
                            value = heightCm.toFloat(),
                            onValueChange = { heightCm = it.roundToInt().toDouble() },
                            valueRange = 140f..200f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("height_calibration_slider")
                        )

                        // Preferred Region Selector
                        Text(
                            text = "DEFAULT SIZING SYSTEM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SizingRegion.entries.forEach { region ->
                                FilterChip(
                                    selected = preferredRegion == region,
                                    onClick = { preferredRegion = region },
                                    label = { Text(region.code) },
                                    modifier = Modifier.testTag("region_chip_${region.code.lowercase()}")
                                )
                            }
                        }

                        // Inclusive Frame & Trans Female HRT Calibration
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "INCLUSIVE FRAME & HRT CALIBRATION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = "Tailored for cisgender women & transgender women on feminizing HRT. Prevents cup overestimation on broader/tapered ribcages and adapts cut advice to HRT growth stages.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FrameAnatomy.entries.forEach { frame ->
                                        FilterChip(
                                            selected = frameAnatomy == frame,
                                            onClick = { frameAnatomy = frame },
                                            label = { Text(frame.shortLabel, style = MaterialTheme.typography.bodySmall) },
                                            modifier = Modifier.testTag("frame_chip_${frame.name.lowercase()}")
                                        )
                                    }
                                }
                                Text(
                                    text = "HRT FIT JOURNEY (OPTIONAL)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HrtStage.entries.forEach { stage ->
                                        FilterChip(
                                            selected = hrtStage == stage,
                                            onClick = {
                                                hrtStage = stage
                                                if (stage != HrtStage.NONE && frameAnatomy == FrameAnatomy.STANDARD) {
                                                    frameAnatomy = FrameAnatomy.BROAD_TAPERED
                                                }
                                            },
                                            label = { Text(stage.chipLabel, style = MaterialTheme.typography.bodySmall) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            ),
                                            modifier = Modifier.testTag("hrt_stage_chip_${stage.name.lowercase()}")
                                        )
                                    }
                                }
                                if (hrtStage != HrtStage.NONE) {
                                    Text(
                                        text = hrtStage.guidanceSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        // Current Bra Size Input
                        OutlinedTextField(
                            value = currentBraSize,
                            onValueChange = { currentBraSize = it.take(16) },
                            label = { Text("Current bra size worn (optional, e.g. 34C)") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Filled.Straighten, contentDescription = null)
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("current_bra_size_input")
                        )

                        // Current Fit Concerns
                        Text(
                            text = "CURRENT FIT CONCERNS (HELPS AI CALIBRATE DELTA)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FitConcern.entries.forEach { concern ->
                                val isSelected = concern.name in selectedConcerns
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) selectedConcerns.remove(concern.name)
                                        else if (selectedConcerns.size < 8) selectedConcerns.add(concern.name)
                                    },
                                    label = { Text(concern.label, style = MaterialTheme.typography.bodySmall) },
                                    leadingIcon = if (isSelected) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    modifier = Modifier.testTag("concern_chip_${concern.name.lowercase()}")
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onSaveCalibration(
                                    heightCm,
                                    unitSystem,
                                    preferredRegion,
                                    currentBraSize,
                                    selectedConcerns.toList(),
                                    frameAnatomy,
                                    hrtStage,
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_calibration_button")
                        ) {
                            Text(
                                text = "Save Calibration Profile",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // 4. Privacy & Clothed Protocol Footer
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.privacy_clothed_badge),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }
    }
}
