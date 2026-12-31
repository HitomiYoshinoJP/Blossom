package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BreastShape
import com.example.data.model.FitScanRecord
import com.example.data.model.FullnessBalance
import com.example.data.model.ProjectionLevel
import com.example.data.model.RootWidth
import com.example.data.model.SizingEngine
import com.example.data.model.SizingRegion
import com.example.data.model.UnitSystem
import com.example.data.model.UserFitProfile
import com.example.ui.theme.TelemetryAmber
import com.example.ui.theme.TelemetrySage
import com.example.viewmodel.AnalysisUiState
import com.example.viewmodel.CaptureSlot
import com.example.viewmodel.ScanSessionState
import com.example.vision.ComputerVisionAnalyzer
import com.example.vision.DeviceTiltState
import com.example.vision.LivePoseOverlay
import com.example.vision.observeDeviceTilt
import com.google.mlkit.vision.common.InputImage
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlinx.coroutines.delay
import kotlin.math.abs

private const val CAM_TAG = "SelfieScanStudio"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelfieScanScreen(
    scanSession: ScanSessionState,
    profile: UserFitProfile,
    onSelectSlot: (CaptureSlot) -> Unit,
    onBitmapCaptured: (Bitmap, CaptureSlot, Float, Boolean) -> Unit,
    onPhotoPicked: (android.net.Uri, CaptureSlot) -> Unit,
    onClearSlot: (CaptureSlot) -> Unit,
    onRunAnalysis: (Double?, Double?) -> Unit,
    onSaveToPassport: () -> Unit,
    onResetSession: () -> Unit,
    onOpenPassport: () -> Unit,
) {
    val context = LocalContext.current
    val tiltFlow = remember(context) { observeDeviceTilt(context) }
    val tiltState by tiltFlow.collectAsStateWithLifecycle(initialValue = DeviceTiltState())

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraPermissionRequested by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var timerEnabled by remember { mutableStateOf(true) }
    var countdownSeconds by remember { mutableIntStateOf(0) }
    var showPoseGuideDialog by remember { mutableStateOf(false) }
    var showTapeCalibration by remember { mutableStateOf(false) }
    var tapeBandText by remember { mutableStateOf("") }
    var tapeBustText by remember { mutableStateOf("") }
    var liveOverlay by remember { mutableStateOf(LivePoseOverlay()) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraBindError by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        cameraPermissionRequested = true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPhotoPicked(uri, scanSession.activeSlot)
        }
    }

    val triggerCapture: () -> Unit = {
        val capture = imageCaptureRef
        if (capture != null) {
            val executor = ContextCompat.getMainExecutor(context)
            capture.takePicture(
                executor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val rotation = image.imageInfo.rotationDegrees
                        val bmp = imageProxyToBitmap(image)
                        image.close()
                        if (bmp != null) {
                            val normalized = ComputerVisionAnalyzer.normalizeEphemeralBitmap(
                                source = bmp,
                                rotationDegrees = rotation,
                                mirrorHorizontal = useFrontCamera,
                                maxDimension = 1024,
                            )
                            onBitmapCaptured(normalized, scanSession.activeSlot, tiltState.pitchDegrees, false)
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Log.e(CAM_TAG, "Image capture failed", exception)
                        cameraBindError = "Capture failed: ${exception.localizedMessage ?: "camera error"}"
                    }
                }
            )
        }
    }

    LaunchedEffect(countdownSeconds) {
        if (countdownSeconds > 0) {
            delay(1000L)
            if (countdownSeconds == 1) {
                countdownSeconds = 0
                triggerCapture()
            } else {
                countdownSeconds -= 1
            }
        }
    }

    val preferredRegion = SizingRegion.fromRaw(profile.preferredRegion)
    val unitSystem = UnitSystem.fromRaw(profile.unitSystem)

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
            // Header + Clothed Guide Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Computer Vision Studio",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = "Wear a fitted tee · Capture front + optional 45° side profile",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { showPoseGuideDialog = true },
                        modifier = Modifier.testTag("pose_guide_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HelpOutline,
                            contentDescription = "Open clothed pose alignment guide",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // Show Result Panel prominently if Gemini AI finished!
            val analysisState = scanSession.analysisState
            if (analysisState is AnalysisUiState.ResultReady) {
                item {
                    FitResultRevealCard(
                        scan = analysisState.scan,
                        saved = analysisState.savedToPassport,
                        preferredRegion = preferredRegion,
                        unitSystem = unitSystem,
                        onSave = onSaveToPassport,
                        onOpenPassport = onOpenPassport,
                        onNewScan = onResetSession,
                    )
                }
            } else {
                // Slot Selector: Front View / Side Profile
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CaptureSlotPill(
                            label = "1. Front Selfie",
                            captured = scanSession.frontBitmap != null,
                            selected = scanSession.activeSlot == CaptureSlot.FRONT,
                            onClick = { onSelectSlot(CaptureSlot.FRONT) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("slot_front_button")
                        )
                        CaptureSlotPill(
                            label = "2. Side Profile (Opt.)",
                            captured = scanSession.sideBitmap != null,
                            selected = scanSession.activeSlot == CaptureSlot.SIDE,
                            onClick = { onSelectSlot(CaptureSlot.SIDE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("slot_side_button")
                        )
                    }
                }

                // Live CameraX + ML Kit Pose HUD OR Permission/Picker Fallback Card
                item {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        color = Color(0xFF1A1216),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 4f)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (hasCameraPermission && cameraBindError == null) {
                                LiveCameraXPreview(
                                    useFrontCamera = useFrontCamera,
                                    onImageCaptureReady = { imageCaptureRef = it },
                                    onLivePoseUpdated = { liveOverlay = it },
                                    onCameraError = { cameraBindError = it },
                                )
                                BiometricHudOverlay(
                                    overlay = liveOverlay,
                                    tilt = tiltState,
                                    activeSlot = scanSession.activeSlot,
                                )
                                // Top Telemetry Strip inside viewfinder
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                        .align(Alignment.TopCenter),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xAA181114),
                                        border = BorderStroke(
                                            1.dp,
                                            if (liveOverlay.isFramingOptimal) TelemetrySage else Color(0xFFE0BC8E)
                                        )
                                    ) {
                                        Text(
                                            text = if (liveOverlay.poseDetected) {
                                                "${liveOverlay.landmarkCount}/33 PTS · ${liveOverlay.framingScore}%"
                                            } else {
                                                "CV SEEKING POSE"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFFAF6F2),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xAA181114),
                                        border = BorderStroke(
                                            1.dp,
                                            if (tiltState.isLevel) TelemetrySage else TelemetryAmber
                                        )
                                    ) {
                                        Text(
                                            text = "${tiltState.statusLabel} (${String.format("%.1f°", abs(tiltState.pitchDegrees))})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFFAF6F2),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                // Countdown Overlay
                                if (countdownSeconds > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0x66181114)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$countdownSeconds",
                                            style = MaterialTheme.typography.displayLarge,
                                            color = Color(0xFFFAF6F2),
                                        )
                                    }
                                }

                                // Bottom Camera Controls inside viewfinder
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .background(Color(0xB3181114))
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = liveOverlay.orientationLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFEEDDD6),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { timerEnabled = !timerEnabled },
                                            modifier = Modifier.testTag("toggle_timer_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Timer,
                                                contentDescription = "Toggle 3-second self timer",
                                                tint = if (timerEnabled) Color(0xFFE0BC8E) else Color(0x99FAF6F2),
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }

                                        // Shutter Button (>= 48dp)
                                        Surface(
                                            onClick = {
                                                if (countdownSeconds > 0) {
                                                    countdownSeconds = 0
                                                } else if (timerEnabled) {
                                                    countdownSeconds = 3
                                                } else {
                                                    triggerCapture()
                                                }
                                            },
                                            shape = CircleShape,
                                            color = Color(0xFFFAF6F2),
                                            border = BorderStroke(3.dp, Color(0xFFE0BC8E)),
                                            modifier = Modifier
                                                .size(64.dp)
                                                .testTag("capture_shutter_button")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.CameraAlt,
                                                    contentDescription = stringResource(R.string.cd_capture_shutter),
                                                    tint = Color(0xFF2B1B20),
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { useFrontCamera = !useFrontCamera },
                                            modifier = Modifier.testTag("switch_camera_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Cameraswitch,
                                                contentDescription = stringResource(R.string.cd_switch_camera),
                                                tint = Color(0xFFFAF6F2),
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Camera permission not granted or unavailable: clean guided setup card
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x33E0BC8E)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CameraAlt,
                                            contentDescription = null,
                                            tint = Color(0xFFE0BC8E),
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        text = if (cameraBindError != null) {
                                            "Live Camera Unavailable"
                                        } else {
                                            "Enable Guided CV Camera"
                                        },
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color(0xFFFAF6F2),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = cameraBindError
                                            ?: "Grant camera access for real-time 33-point skeletal pose locking & horizon leveling, or select a clothed photo privately via the Android Photo Picker.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFD8C9C3),
                                    )
                                    Spacer(Modifier.height(20.dp))
                                    if (!hasCameraPermission) {
                                        Button(
                                            onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("grant_camera_permission_button")
                                        ) {
                                            Text(
                                                text = if (cameraPermissionRequested) "Retry Camera Permission" else "Allow Camera Access",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, Color(0xFFE0BC8E)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("fallback_photo_picker_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PhotoLibrary,
                                            contentDescription = null,
                                            tint = Color(0xFFE0BC8E),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Pick Clothed Photo (No Permission)",
                                            color = Color(0xFFFAF6F2),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Always-available Zero-Permission Photo Picker + Optional Hybrid Tape toggle row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pick_photo_slot_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (scanSession.activeSlot == CaptureSlot.FRONT) "Pick Front" else "Pick Side",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        OutlinedButton(
                            onClick = { showTapeCalibration = !showTapeCalibration },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("toggle_hybrid_tape_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Straighten,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (showTapeCalibration) "Hide Tape" else "Hybrid Tape",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                // Optional Hybrid Tape Measurement Input
                if (showTapeCalibration) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Optional Tape Anchor (Hybrid Precision)",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Combine optional snug underbust & full bust inches with your selfie for studio-grade precision.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = tapeBandText,
                                        onValueChange = { tapeBandText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                                        label = { Text("Underbust (in)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tape_band_input")
                                    )
                                    OutlinedTextField(
                                        value = tapeBustText,
                                        onValueChange = { tapeBustText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                                        label = { Text("Full Bust (in)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tape_bust_input")
                                    )
                                }
                            }
                        }
                    }
                }

                // Captured Ephemeral Thumbnails + On-Device CV Telemetry Preview
                if (scanSession.frontBitmap != null || scanSession.sideBitmap != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Ephemeral In-Memory Captures & CV Telemetry",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    scanSession.frontBitmap?.let { bmp ->
                                        EphemeralCaptureThumbnail(
                                            bitmap = bmp,
                                            title = "Front View",
                                            cvSummary = scanSession.frontCv?.summaryText ?: "CV Ready",
                                            onClear = { onClearSlot(CaptureSlot.FRONT) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    scanSession.sideBitmap?.let { bmp ->
                                        EphemeralCaptureThumbnail(
                                            bitmap = bmp,
                                            title = "Side Profile",
                                            cvSummary = scanSession.sideCv?.summaryText ?: "CV Ready",
                                            onClear = { onClearSlot(CaptureSlot.SIDE) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Status / Error Feedback & Primary Run Gemini AI CTA
                item {
                    when (analysisState) {
                        is AnalysisUiState.RunningCv -> {
                            AnalysisProgressBanner(stage = analysisState.stage)
                        }
                        is AnalysisUiState.RunningAi -> {
                            AnalysisProgressBanner(stage = analysisState.stage)
                        }
                        is AnalysisUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = analysisState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                        else -> Unit
                    }

                    val parsedBand = tapeBandText.toDoubleOrNull()
                    val parsedBust = tapeBustText.toDoubleOrNull()
                    val canAnalyze = (scanSession.frontBitmap != null || scanSession.sideBitmap != null ||
                        (parsedBand != null && parsedBust != null)) &&
                        analysisState !is AnalysisUiState.RunningAi &&
                        analysisState !is AnalysisUiState.RunningCv

                    Spacer(Modifier.height(8.dp))

                    Button(
                        onClick = { onRunAnalysis(parsedBand, parsedBust) },
                        enabled = canAnalyze,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("run_ai_analysis_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Analyze Fit with Gemini AI",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }

    // Clothed Pose Alignment Guide Dialog
    if (showPoseGuideDialog) {
        val posePreview = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_pose_guide_1798728164729)
        } else null
        AlertDialog(
            onDismissRequest = { showPoseGuideDialog = false },
            title = {
                Text(
                    text = "Clothed Capture Guide",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AsyncImage(
                        model = R.drawable.img_pose_guide_1798728164729,
                        contentDescription = stringResource(R.string.cd_pose_guide),
                        placeholder = posePreview,
                        error = posePreview,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Text(
                        text = "• Wear a fitted t-shirt or athletic top over an unpadded or lightly lined bra.\n• Hold the phone vertically at chest height until the horizon indicator turns green.\n• Adding an optional 45° side profile helps AI measure projection depth.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPoseGuideDialog = false }) {
                    Text("Got it")
                }
            }
        )
    }
}

@Composable
private fun CaptureSlotPill(
    label: String,
    captured: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        leadingIcon = if (captured) {
            {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = TelemetrySage,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else null,
        modifier = modifier.height(48.dp)
    )
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
private fun LiveCameraXPreview(
    useFrontCamera: Boolean,
    onImageCaptureReady: (ImageCapture) -> Unit,
    onLivePoseUpdated: (LivePoseOverlay) -> Unit,
    onCameraError: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val poseDetector = remember { ComputerVisionAnalyzer.createStreamDetector() }

    DisposableEffect(Unit) {
        onDispose {
            poseDetector.close()
            analysisExecutor.shutdown()
        }
    }

    LaunchedEffect(useFrontCamera, lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                onImageCaptureReady(imageCapture)

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                var lastAnalyzedMs = 0L
                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    val now = System.currentTimeMillis()
                    if (now - lastAnalyzedMs < 140L) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    lastAnalyzedMs = now
                    val mediaImage = imageProxy.image
                    if (mediaImage != null) {
                        val rotation = imageProxy.imageInfo.rotationDegrees
                        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)
                        val uprightW = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
                        val uprightH = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
                        poseDetector.process(inputImage)
                            .addOnSuccessListener { pose ->
                                val overlay = ComputerVisionAnalyzer.extractLiveOverlay(
                                    pose = pose,
                                    imageWidth = uprightW,
                                    imageHeight = uprightH,
                                    mirrorX = useFrontCamera,
                                )
                                onLivePoseUpdated(overlay)
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    } else {
                        imageProxy.close()
                    }
                }

                val preferredSelector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val resolvedSelector = when {
                    cameraProvider.hasCamera(preferredSelector) -> preferredSelector
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> {
                        onCameraError("No camera hardware detected on this device. Use Photo Picker below.")
                        return@addListener
                    }
                }

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    resolvedSelector,
                    preview,
                    imageCapture,
                    imageAnalysis,
                )
            } catch (e: Exception) {
                Log.e(CAM_TAG, "Failed to bind CameraX", e)
                onCameraError("Camera preview unavailable. You can still pick a clothed photo below.")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun BiometricHudOverlay(
    overlay: LivePoseOverlay,
    tilt: DeviceTiltState,
    activeSlot: CaptureSlot,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val accent = if (overlay.isFramingOptimal && tilt.isLevel) Color(0xFF7CE2A8) else Color(0xFFE5C29F)
        val dashed = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)

        // Vertical plumb line & upper torso alignment guide
        drawLine(
            color = accent.copy(alpha = 0.45f),
            start = Offset(w * 0.5f, h * 0.14f),
            end = Offset(w * 0.5f, h * 0.78f),
            strokeWidth = 2f,
            pathEffect = dashed
        )

        // Shoulder & underbust architectural brackets
        val bracketW = if (activeSlot == CaptureSlot.FRONT) w * 0.56f else w * 0.36f
        val leftX = (w - bracketW) / 2f
        val rightX = leftX + bracketW
        val shoulderGuideY = h * 0.30f
        val underbustGuideY = h * 0.56f

        drawLine(
            color = accent.copy(alpha = 0.55f),
            start = Offset(leftX, shoulderGuideY),
            end = Offset(rightX, shoulderGuideY),
            strokeWidth = 2.5f,
            pathEffect = dashed
        )
        drawLine(
            color = accent.copy(alpha = 0.65f),
            start = Offset(leftX + bracketW * 0.12f, underbustGuideY),
            end = Offset(rightX - bracketW * 0.12f, underbustGuideY),
            strokeWidth = 2.5f,
            pathEffect = dashed
        )

        // Horizon level bubble indicator at center
        val rollOffsetY = (tilt.rollDegrees.coerceIn(-15f, 15f) / 15f) * 28f
        drawLine(
            color = if (tilt.isLevel) Color(0xFF7CE2A8) else Color(0xFFF0B46B),
            start = Offset(w * 0.42f, h * 0.45f - rollOffsetY),
            end = Offset(w * 0.58f, h * 0.45f + rollOffsetY),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )

        // Live ML Kit skeletal overlay points & connections
        fun pt(p: com.example.vision.NormalizedPoint?) = p?.let { Offset(it.x * w, it.y * h) }
        val ls = pt(overlay.leftShoulder)
        val rs = pt(overlay.rightShoulder)
        val lh = pt(overlay.leftHip)
        val rh = pt(overlay.rightHip)

        if (ls != null && rs != null) {
            drawLine(color = accent, start = ls, end = rs, strokeWidth = 4f, cap = StrokeCap.Round)
            drawCircle(color = accent, radius = 8f, center = ls)
            drawCircle(color = accent, radius = 8f, center = rs)
        }
        if (ls != null && lh != null) {
            drawLine(color = accent.copy(alpha = 0.8f), start = ls, end = lh, strokeWidth = 3f)
            drawCircle(color = accent, radius = 6f, center = lh)
        }
        if (rs != null && rh != null) {
            drawLine(color = accent.copy(alpha = 0.8f), start = rs, end = rh, strokeWidth = 3f)
            drawCircle(color = accent, radius = 6f, center = rh)
        }
        if (lh != null && rh != null) {
            drawLine(color = accent.copy(alpha = 0.7f), start = lh, end = rh, strokeWidth = 3f)
        }
    }
}

@Composable
private fun EphemeralCaptureThumbnail(
    bitmap: Bitmap,
    title: String,
    cvSummary: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 5f)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "$title ephemeral preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("clear_${title.lowercase().replace(" ", "_")}_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xBB181114)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Discard $title",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(text = title, style = MaterialTheme.typography.labelMedium)
            Text(
                text = cvSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun AnalysisProgressBanner(stage: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Column {
                Text(
                    text = "Blossom AI Engine Working",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = stage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FitResultRevealCard(
    scan: FitScanRecord,
    saved: Boolean,
    preferredRegion: SizingRegion,
    unitSystem: UnitSystem,
    onSave: () -> Unit,
    onOpenPassport: () -> Unit,
    onNewScan: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fit_result_reveal_card")
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Text(
                        text = "${scan.confidenceScore}% AI CONFIDENCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Text(
                    text = "Photos purged from RAM",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Hero Size Reveal
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = "YOUR BLOSSOM COUTURE SIZE (${preferredRegion.code})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = scan.sizeForRegion(preferredRegion),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Band ${SizingEngine.formatMeasurement(scan.bandInches, scan.underbustCm, unitSystem)} · Bust ${SizingEngine.formatMeasurement(scan.bustInches, scan.overbustCm, unitSystem)} · Sister sizes ${scan.sisterSizeDown} & ${scan.sisterSizeUp}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // International Matrix Strip
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "US" to scan.usSize,
                    "UK" to scan.ukSize,
                    "EU" to scan.euSize,
                    "FR" to scan.frSize,
                    "AU" to scan.auSize,
                    "JP" to scan.jpSize,
                ).forEach { (code, value) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(code, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Silhouette Architecture
            Text(
                text = "SILHOUETTE ARCHITECTURE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    BreastShape.fromRaw(scan.breastShape).displayName,
                    ProjectionLevel.fromRaw(scan.projectionLevel).displayName,
                    RootWidth.fromRaw(scan.rootWidth).displayName,
                    FullnessBalance.fromRaw(scan.fullnessBalance).displayName,
                ).forEach { tag ->
                    AssistChip(onClick = {}, label = { Text(tag, style = MaterialTheme.typography.labelMedium) })
                }
            }

            // AI Couture Rationale
            Text(
                text = scan.aiSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Recommended Cuts
            if (scan.recommendedStyles.isNotEmpty()) {
                Text(
                    text = "RECOMMENDED BRA SILHOUETTES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    scan.recommendedStyles.forEach { style ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = style,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Fit Diagnosis Notes
            if (scan.fitDiagnosisNotes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "FITTING CHECKPOINTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    scan.fitDiagnosisNotes.forEach { note ->
                        Text(
                            text = "• $note",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Actions
            if (!saved) {
                Button(
                    onClick = onSave,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_scan_to_passport_button")
                ) {
                    Icon(Icons.Filled.BookmarkAdded, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save to Fit Passport", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Button(
                    onClick = onOpenPassport,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("view_saved_passport_button")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Saved · Open Fit Passport", style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedButton(
                onClick = onNewScan,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("start_new_scan_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Start Another Scan")
            }
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    return try {
        when (image.format) {
            ImageFormat.JPEG -> {
                val buffer = image.planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            ImageFormat.YUV_420_888 -> {
                val yBuffer = image.planes[0].buffer
                val uBuffer = image.planes[1].buffer
                val vBuffer = image.planes[2].buffer
                val ySize = yBuffer.remaining()
                val uSize = uBuffer.remaining()
                val vSize = vBuffer.remaining()
                val nv21 = ByteArray(ySize + uSize + vSize)
                yBuffer.get(nv21, 0, ySize)
                vBuffer.get(nv21, ySize, vSize)
                uBuffer.get(nv21, ySize + vSize, uSize)
                val yuvImage = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
                val out = ByteArrayOutputStream()
                yuvImage.compressToJpeg(Rect(0, 0, image.width, image.height), 90, out)
                val bytes = out.toByteArray()
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            else -> null
        }
    } catch (e: Exception) {
        Log.e(CAM_TAG, "Bitmap decode failed", e)
        null
    }
}
