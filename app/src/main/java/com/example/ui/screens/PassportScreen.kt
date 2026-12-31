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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BandFitEval
import com.example.data.model.BrandFitEntry
import com.example.data.model.BreastShape
import com.example.data.model.CaptureMode
import com.example.data.model.CupFitEval
import com.example.data.model.FitScanRecord
import com.example.data.model.FrameAnatomy
import com.example.data.model.FullnessBalance
import com.example.data.model.HrtStage
import com.example.data.model.ProjectionLevel
import com.example.data.model.RootWidth
import com.example.data.model.SizingEngine
import com.example.data.model.SizingRegion
import com.example.data.model.UnitSystem
import com.example.data.model.UserFitProfile
import com.example.viewmodel.DataUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PassportSection(val label: String) {
    PASSPORT("Passport"),
    CONVERTER("Converter"),
    BRANDS("Brand Diary"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PassportScreen(
    profile: UserFitProfile,
    scansState: DataUiState<List<FitScanRecord>>,
    brandDiaryState: DataUiState<List<BrandFitEntry>>,
    onUpdateScanNoteAndPin: (String, String?, Boolean?) -> Unit,
    onDeleteScan: (String) -> Unit,
    onAddBrandEntry: (String, String, String, BandFitEval, CupFitEval, Int, String) -> Unit,
    onDeleteBrandEntry: (String) -> Unit,
    onStartNewScan: () -> Unit,
) {
    var activeSection by remember { mutableStateOf(PassportSection.PASSPORT) }
    var activeRegion by remember(profile.preferredRegion) {
        mutableStateOf(SizingRegion.fromRaw(profile.preferredRegion))
    }
    val unitSystem = UnitSystem.fromRaw(profile.unitSystem)

    var editingScan by remember { mutableStateOf<FitScanRecord?>(null) }
    var showAddBrandDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Personal Fit Passport",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        PassportSection.entries.forEachIndexed { index, section ->
                            SegmentedButton(
                                selected = activeSection == section,
                                onClick = { activeSection = section },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = PassportSection.entries.size
                                ),
                                modifier = Modifier.testTag("passport_tab_${section.name.lowercase()}")
                            ) {
                                Text(section.label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            when (activeSection) {
                PassportSection.PASSPORT -> {
                    when (scansState) {
                        is DataUiState.Loading -> {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }

                        is DataUiState.Error -> {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = scansState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }

                        is DataUiState.Success -> {
                            val scans = scansState.data
                            if (scans.isEmpty()) {
                                item {
                                    EmptyPassportCard(onStartNewScan = onStartNewScan)
                                }
                            } else {
                                val primaryScan = scans.first()
                                item {
                                    PrimaryPassportHeroCard(
                                        scan = primaryScan,
                                        selectedRegion = activeRegion,
                                        unitSystem = unitSystem,
                                        onRegionChange = { activeRegion = it }
                                    )
                                }

                                val activeHrtStage = HrtStage.fromRaw(profile.hrtStage)
                                val activeFrame = FrameAnatomy.fromRaw(profile.frameAnatomy)
                                if (activeHrtStage != HrtStage.NONE || activeFrame == FrameAnatomy.BROAD_TAPERED) {
                                    item {
                                        HrtJourneyPassportCard(
                                            hrtStage = activeHrtStage,
                                            frameAnatomy = activeFrame,
                                            scanCount = scans.size,
                                        )
                                    }
                                }

                                item {
                                    Text(
                                        text = "SCAN ARCHIVE (${scans.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                items(scans, key = { it.id }) { scan ->
                                    FitScanHistoryCard(
                                        scan = scan,
                                        region = activeRegion,
                                        unitSystem = unitSystem,
                                        onTogglePin = {
                                            onUpdateScanNoteAndPin(scan.id, null, !scan.pinned)
                                        },
                                        onEditNotes = { editingScan = scan },
                                        onDelete = { onDeleteScan(scan.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                PassportSection.CONVERTER -> {
                    item {
                        InteractiveSizeConverterCard()
                    }
                }

                PassportSection.BRANDS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Brand Fit Diary",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = "Track how brands run tight, true, or roomy on your silhouette",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = { showAddBrandDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("add_brand_entry_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Log Bra")
                            }
                        }
                    }

                    when (brandDiaryState) {
                        is DataUiState.Loading -> {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }

                        is DataUiState.Error -> {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = brandDiaryState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }

                        is DataUiState.Success -> {
                            val entries = brandDiaryState.data
                            if (entries.isEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(22.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Checkroom,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(36.dp)
                                            )
                                            Text(
                                                text = "No brand logs yet",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = "Record tried bras (e.g. Natori, Wacoal, Panache, Skims) so your AI Fit Concierge learns your exact brand preferences.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(entries, key = { it.id }) { entry ->
                                    BrandDiaryCard(
                                        entry = entry,
                                        onDelete = { onDeleteBrandEntry(entry.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingScan?.let { target ->
        var noteDraft by remember(target.id) { mutableStateOf(target.userNotes) }
        AlertDialog(
            onDismissRequest = { editingScan = null },
            title = { Text("Edit Fit Notes (${target.usSize})") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it.take(500) },
                    label = { Text("Personal notes") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_scan_notes_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateScanNoteAndPin(target.id, noteDraft, null)
                        editingScan = null
                    },
                    modifier = Modifier.testTag("confirm_edit_scan_notes_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingScan = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddBrandDialog) {
        val suggestedSize = (scansState as? DataUiState.Success)?.data?.firstOrNull()?.usSize ?: "34C"
        AddBrandDiaryDialog(
            defaultSize = suggestedSize,
            onDismiss = { showAddBrandDialog = false },
            onSubmit = { brand, style, size, bandFit, cupFit, rating, notes ->
                onAddBrandEntry(brand, style, size, bandFit, cupFit, rating, notes)
                showAddBrandDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrimaryPassportHeroCard(
    scan: FitScanRecord,
    selectedRegion: SizingRegion,
    unitSystem: UnitSystem,
    onRegionChange: (SizingRegion) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (scan.pinned) "PINNED FIT PASSPORT" else "LATEST FIT PASSPORT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Text(
                        text = "${scan.confidenceScore}% CONFIDENCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = scan.sizeForRegion(selectedRegion),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "${selectedRegion.displayName} Standard",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Band ${SizingEngine.formatMeasurement(scan.bandInches, scan.underbustCm, unitSystem)}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        text = "Bust ${SizingEngine.formatMeasurement(scan.bustInches, scan.overbustCm, unitSystem)}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            // Region Switcher
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SizingRegion.entries.forEach { reg ->
                    FilterChip(
                        selected = reg == selectedRegion,
                        onClick = { onRegionChange(reg) },
                        label = { Text("${reg.code} ${scan.sizeForRegion(reg)}") },
                    )
                }
            }

            // Sister Size Matrix
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SisterSizeColumn("Snugger Band", scan.sisterSizeDown)
                    SisterSizeColumn("Exact Match", scan.usSize, highlight = true)
                    SisterSizeColumn("Relaxed Band", scan.sisterSizeUp)
                }
            }

            // Silhouette Blueprint
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    BreastShape.fromRaw(scan.breastShape).displayName,
                    ProjectionLevel.fromRaw(scan.projectionLevel).displayName,
                    RootWidth.fromRaw(scan.rootWidth).displayName,
                    FullnessBalance.fromRaw(scan.fullnessBalance).displayName,
                ).forEach { badge ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Text(
                text = scan.aiSummary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HrtJourneyPassportCard(
    hrtStage: HrtStage,
    frameAnatomy: FrameAnatomy,
    scanCount: Int,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hrt_journey_passport_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (hrtStage != HrtStage.NONE) hrtStage.title else frameAnatomy.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Text(
                        text = "$scanCount ${if (scanCount == 1) "SCAN" else "SCANS"} LOGGED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = if (hrtStage != HrtStage.NONE) {
                    hrtStage.guidanceSummary
                } else {
                    "Calibrated for a broader/tapered chest wall so cup volume reflects true forward projection without top gaping."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (hrtStage.recommendedCuts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    hrtStage.recommendedCuts.forEach { cut ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                text = cut,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SisterSizeColumn(label: String, size: String, highlight: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = size,
            style = MaterialTheme.typography.titleLarge,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun FitScanHistoryCard(
    scan: FitScanRecord,
    region: SizingRegion,
    unitSystem: UnitSystem,
    onTogglePin: () -> Unit,
    onEditNotes: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateLabel = remember(scan.createdAt) {
        val date = scan.createdAt?.toDate() ?: Date()
        SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(date)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = scan.sizeForRegion(region),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = CaptureMode.fromRaw(scan.captureMode).displayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "$dateLabel · ${SizingEngine.formatMeasurement(scan.bandInches, scan.underbustCm, unitSystem)} / ${SizingEngine.formatMeasurement(scan.bustInches, scan.overbustCm, unitSystem)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            imageVector = if (scan.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.cd_pin_scan),
                            tint = if (scan.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onEditNotes) {
                        Icon(
                            imageVector = Icons.Filled.EditNote,
                            contentDescription = "Edit personal notes",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (scan.cvQualitySummary.isNotBlank()) {
                Text(
                    text = scan.cvQualitySummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            if (scan.userNotes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Note: ${scan.userNotes}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveSizeConverterCard() {
    var selectedBand by remember { mutableIntStateOf(34) }
    var selectedCupIdx by remember { mutableIntStateOf(4) } // D
    val converted = remember(selectedBand, selectedCupIdx) {
        SizingEngine.computeFromBandAndCup(selectedBand, selectedCupIdx)
    }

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
            Text(
                text = "International Size & Sister Matrix",
                style = MaterialTheme.typography.titleLarge,
            )

            Text("US BAND", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SizingEngine.supportedBands.forEach { band ->
                    FilterChip(
                        selected = selectedBand == band,
                        onClick = { selectedBand = band },
                        label = { Text("$band") },
                    )
                }
            }

            Text("US CUP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SizingEngine.supportedUsCups.take(10).forEachIndexed { idx, cup ->
                    FilterChip(
                        selected = selectedCupIdx == idx,
                        onClick = { selectedCupIdx = idx },
                        label = { Text(cup) },
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Conversion Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ConversionTile("US", converted.usSize, Modifier.weight(1f))
                    ConversionTile("UK", converted.ukSize, Modifier.weight(1f))
                    ConversionTile("EU", converted.euSize, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ConversionTile("FR", converted.frSize, Modifier.weight(1f))
                    ConversionTile("AU / NZ", converted.auSize, Modifier.weight(1f))
                    ConversionTile("JP", converted.jpSize, Modifier.weight(1f))
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    SisterSizeColumn("Sister Down", converted.sisterSizeDown)
                    SisterSizeColumn("Selected", converted.usSize, highlight = true)
                    SisterSizeColumn("Sister Up", converted.sisterSizeUp)
                }
            }
        }
    }
}

@Composable
private fun ConversionTile(region: String, size: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(region, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(size, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BrandDiaryCard(
    entry: BrandFitEntry,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${entry.brandName} · ${entry.sizeTried}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = entry.styleName,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = BandFitEval.fromRaw(entry.bandFit).displayName,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = CupFitEval.fromRaw(entry.cupFit).displayName,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Row {
                    repeat(5) { idx ->
                        Icon(
                            imageVector = if (idx < entry.comfortRating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (entry.notes.isNotBlank()) {
                Text(
                    text = entry.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyPassportCard(onStartNewScan: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Checkroom,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text("Your Fit Passport is Ready", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Run your first clothed CV + Gemini AI selfie scan to unlock international sizing, silhouette mapping, and sister size intelligence.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onStartNewScan,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_passport_start_scan_button")
            ) {
                Text("Start First Fit Scan")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddBrandDiaryDialog(
    defaultSize: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, BandFitEval, CupFitEval, Int, String) -> Unit,
) {
    var brandName by remember { mutableStateOf("") }
    var styleName by remember { mutableStateOf("") }
    var sizeTried by remember { mutableStateOf(defaultSize) }
    var bandFit by remember { mutableStateOf(BandFitEval.PERFECT) }
    var cupFit by remember { mutableStateOf(CupFitEval.PERFECT) }
    var rating by remember { mutableIntStateOf(5) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Brand Fit Experience") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = brandName,
                    onValueChange = { brandName = it.take(60) },
                    label = { Text("Brand (e.g. Wacoal, Natori, Panache)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("brand_name_input")
                )
                OutlinedTextField(
                    value = styleName,
                    onValueChange = { styleName = it.take(80) },
                    label = { Text("Style / Cut (e.g. Feathers Plunge)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("brand_style_input")
                )
                OutlinedTextField(
                    value = sizeTried,
                    onValueChange = { sizeTried = it.take(12) },
                    label = { Text("Size Tried (e.g. 32DD)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("brand_size_input")
                )
                Text("Band Fit", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BandFitEval.entries.forEach { eval ->
                        FilterChip(
                            selected = bandFit == eval,
                            onClick = { bandFit = eval },
                            label = { Text(eval.displayName.removePrefix("Band ")) },
                        )
                    }
                }
                Text("Cup Fit", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CupFitEval.entries.forEach { eval ->
                        FilterChip(
                            selected = cupFit == eval,
                            onClick = { cupFit = eval },
                            label = { Text(eval.displayName.removePrefix("Cup ")) },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Comfort:", style = MaterialTheme.typography.labelSmall)
                    (1..5).forEach { star ->
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Rate $star stars",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(400) },
                    label = { Text("Fit notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (brandName.isNotBlank() && styleName.isNotBlank() && sizeTried.trim().length >= 2) {
                        onSubmit(brandName, styleName, sizeTried, bandFit, cupFit, rating, notes)
                    }
                },
                enabled = brandName.isNotBlank() && styleName.isNotBlank() && sizeTried.trim().length >= 2,
                modifier = Modifier.testTag("confirm_add_brand_button")
            ) {
                Text("Save Log")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
