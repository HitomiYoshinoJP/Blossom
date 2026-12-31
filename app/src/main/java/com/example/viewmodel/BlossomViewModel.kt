package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FitAnalysisRequest
import com.example.ai.BlossomAiService
import com.example.data.model.BandFitEval
import com.example.data.model.BrandFitEntry
import com.example.data.model.CaptureMode
import com.example.data.model.CupFitEval
import com.example.data.model.FitScanRecord
import com.example.data.model.FrameAnatomy
import com.example.data.model.HrtStage
import com.example.data.model.SizingRegion
import com.example.data.model.UnitSystem
import com.example.data.model.UserFitProfile
import com.example.data.repository.FitPassportRepository
import com.example.vision.ComputerVisionAnalyzer
import com.example.vision.CvBiometricMetrics
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val VM_TAG = "BlossomVM"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class RunningCv(val stage: String) : AnalysisUiState
    data class RunningAi(val stage: String) : AnalysisUiState
    data class ResultReady(val scan: FitScanRecord, val savedToPassport: Boolean = false) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

enum class CaptureSlot { FRONT, SIDE }

data class ScanSessionState(
    val activeSlot: CaptureSlot = CaptureSlot.FRONT,
    val frontBitmap: Bitmap? = null,
    val sideBitmap: Bitmap? = null,
    val frontCv: CvBiometricMetrics? = null,
    val sideCv: CvBiometricMetrics? = null,
    val captureMode: CaptureMode = CaptureMode.FRONT_SELFIE_CV,
    val analysisState: AnalysisUiState = AnalysisUiState.Idle,
)

data class ConciergeMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
)

data class ConciergeUiState(
    val messages: List<ConciergeMessage> = emptyList(),
    val streamingText: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

class BlossomViewModel(
    private val repository: FitPassportRepository,
    private val aiService: BlossomAiService,
    val currentUserId: String,
    private val initialDisplayName: String = "",
) : ViewModel() {

    private val defaultProfile = UserFitProfile(
        userId = currentUserId,
        displayName = initialDisplayName,
        heightCm = 165.0,
        unitSystem = UnitSystem.IMPERIAL.name,
        preferredRegion = SizingRegion.US.name,
        currentBraSize = "",
        fitConcerns = emptyList(),
    )

    val profileState: StateFlow<DataUiState<UserFitProfile>> = repository.observeUserProfile(currentUserId)
        .map<UserFitProfile?, DataUiState<UserFitProfile>> { profile ->
            DataUiState.Success(profile ?: defaultProfile)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(VM_TAG, "Error observing profile", root)
            emit(DataUiState.Error(root.message ?: "Unable to load calibration profile."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = DataUiState.Loading
        )

    val scansState: StateFlow<DataUiState<List<FitScanRecord>>> = repository.observeFitScans(currentUserId)
        .map<List<FitScanRecord>, DataUiState<List<FitScanRecord>>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(VM_TAG, "Error observing fit scans", root)
            emit(DataUiState.Error(root.message ?: "Unable to load Fit Passport scans."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = DataUiState.Loading
        )

    val brandDiaryState: StateFlow<DataUiState<List<BrandFitEntry>>> = repository.observeBrandDiary(currentUserId)
        .map<List<BrandFitEntry>, DataUiState<List<BrandFitEntry>>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(VM_TAG, "Error observing brand diary", root)
            emit(DataUiState.Error(root.message ?: "Unable to load Brand Fit Diary."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = DataUiState.Loading
        )

    private val _scanSession = MutableStateFlow(ScanSessionState())
    val scanSession: StateFlow<ScanSessionState> = _scanSession.asStateFlow()

    private val _conciergeState = MutableStateFlow(ConciergeUiState())
    val conciergeState: StateFlow<ConciergeUiState> = _conciergeState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val chatHistory = mutableListOf<Content>()

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun currentProfileOrDefault(): UserFitProfile =
        (profileState.value as? DataUiState.Success)?.data ?: defaultProfile

    fun latestScanOrNull(): FitScanRecord? =
        (scansState.value as? DataUiState.Success)?.data?.firstOrNull()

    fun saveCalibrationProfile(
        heightCm: Double,
        unitSystem: UnitSystem,
        preferredRegion: SizingRegion,
        currentBraSize: String,
        fitConcerns: List<String>,
        frameAnatomy: FrameAnatomy,
        hrtStage: HrtStage,
    ) {
        viewModelScope.launch {
            val current = currentProfileOrDefault()
            val updated = current.copy(
                userId = currentUserId,
                displayName = current.displayName.ifBlank { initialDisplayName },
                heightCm = heightCm.coerceIn(120.0, 220.0),
                unitSystem = unitSystem.name,
                preferredRegion = preferredRegion.name,
                currentBraSize = currentBraSize.trim().take(16),
                fitConcerns = fitConcerns.distinct().take(8),
                frameAnatomy = frameAnatomy.name,
                hrtStage = hrtStage.name,
            )
            repository.upsertUserProfile(updated)
                .onSuccess { _snackbarMessage.value = "Calibration profile synced" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save calibration" }
        }
    }

    fun selectCaptureSlot(slot: CaptureSlot) {
        _scanSession.update { it.copy(activeSlot = slot) }
    }

    fun attachCapturedBitmap(
        bitmap: Bitmap,
        slot: CaptureSlot,
        cameraPitchDegrees: Float,
        fromPhotoPicker: Boolean,
    ) {
        viewModelScope.launch {
            _scanSession.update {
                it.copy(analysisState = AnalysisUiState.RunningCv("Extracting 33-point pose & silhouette geometry..."))
            }
            val cvMetrics = ComputerVisionAnalyzer.analyzeBitmap(bitmap, cameraPitchDegrees)
            _scanSession.update { state ->
                val nextFront = if (slot == CaptureSlot.FRONT) bitmap else state.frontBitmap
                val nextSide = if (slot == CaptureSlot.SIDE) bitmap else state.sideBitmap
                val nextFrontCv = if (slot == CaptureSlot.FRONT) cvMetrics else state.frontCv
                val nextSideCv = if (slot == CaptureSlot.SIDE) cvMetrics else state.sideCv
                val nextMode = when {
                    nextFront != null && nextSide != null -> CaptureMode.DUAL_VIEW_CV
                    fromPhotoPicker -> CaptureMode.PHOTO_IMPORT_CV
                    else -> CaptureMode.FRONT_SELFIE_CV
                }
                state.copy(
                    frontBitmap = nextFront,
                    sideBitmap = nextSide,
                    frontCv = nextFrontCv,
                    sideCv = nextSideCv,
                    captureMode = nextMode,
                    activeSlot = if (slot == CaptureSlot.FRONT && nextSide == null) CaptureSlot.SIDE else slot,
                    analysisState = AnalysisUiState.Idle,
                )
            }
        }
    }

    fun importPhotoFromPicker(context: Context, uri: Uri, slot: CaptureSlot) {
        viewModelScope.launch {
            _scanSession.update {
                it.copy(analysisState = AnalysisUiState.RunningCv("Loading ephemeral image in memory..."))
            }
            val bitmap = ComputerVisionAnalyzer.decodeEphemeralBitmap(context, uri)
            if (bitmap == null) {
                _scanSession.update {
                    it.copy(analysisState = AnalysisUiState.Error("Could not decode the selected image. Please choose another clothed photo."))
                }
                return@launch
            }
            attachCapturedBitmap(bitmap, slot, cameraPitchDegrees = 0f, fromPhotoPicker = true)
        }
    }

    fun clearScanSlot(slot: CaptureSlot) {
        _scanSession.update { state ->
            when (slot) {
                CaptureSlot.FRONT -> state.copy(frontBitmap = null, frontCv = null, analysisState = AnalysisUiState.Idle)
                CaptureSlot.SIDE -> state.copy(sideBitmap = null, sideCv = null, analysisState = AnalysisUiState.Idle)
            }
        }
    }

    fun resetScanSession() {
        _scanSession.value = ScanSessionState()
    }

    fun runAiFitAnalysis(
        optionalTapeBandInches: Double? = null,
        optionalTapeBustInches: Double? = null,
    ) {
        val currentSession = _scanSession.value
        val hasPhotos = currentSession.frontBitmap != null || currentSession.sideBitmap != null
        val hasTape = optionalTapeBandInches != null && optionalTapeBustInches != null
        if (!hasPhotos && !hasTape) {
            _scanSession.update {
                it.copy(analysisState = AnalysisUiState.Error("Capture or select a clothed selfie, or enter tape measurements first."))
            }
            return
        }

        viewModelScope.launch {
            _scanSession.update {
                it.copy(
                    analysisState = AnalysisUiState.RunningAi(
                        "Analyzing proportions, projection & band geometry with Gemini AI..."
                    )
                )
            }
            try {
                val mode = if (!hasPhotos && hasTape) CaptureMode.HYBRID_TAPE else currentSession.captureMode
                val result = aiService.analyzeFit(
                    request = FitAnalysisRequest(
                        frontBitmap = currentSession.frontBitmap,
                        sideBitmap = currentSession.sideBitmap,
                        frontCv = currentSession.frontCv,
                        sideCv = currentSession.sideCv,
                        profile = currentProfileOrDefault(),
                        captureMode = mode,
                        optionalTapeBandInches = optionalTapeBandInches,
                        optionalTapeBustInches = optionalTapeBustInches,
                    ),
                    userId = currentUserId,
                )
                // Privacy guarantee: immediately purge ephemeral bitmaps from memory once analyzed
                _scanSession.update {
                    it.copy(
                        frontBitmap = null,
                        sideBitmap = null,
                        analysisState = AnalysisUiState.ResultReady(scan = result, savedToPassport = false),
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "AI analysis timed out", e)
                _scanSession.update {
                    it.copy(
                        analysisState = AnalysisUiState.Error(
                            "Analysis timed out. Check your connection and try again."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "AI analysis failed", e)
                _scanSession.update {
                    it.copy(
                        analysisState = AnalysisUiState.Error(
                            e.localizedMessage ?: "AI sizing analysis failed. Please retry."
                        )
                    )
                }
            }
        }
    }

    fun saveLatestResultToPassport(pinAsPrimary: Boolean = true) {
        val ready = _scanSession.value.analysisState as? AnalysisUiState.ResultReady ?: return
        if (ready.savedToPassport) return

        viewModelScope.launch {
            val scanToSave = ready.scan.copy(pinned = pinAsPrimary)
            repository.saveFitScan(scanToSave)
                .onSuccess {
                    _scanSession.update { state ->
                        val currentReady = state.analysisState as? AnalysisUiState.ResultReady
                        if (currentReady != null) {
                            state.copy(analysisState = currentReady.copy(savedToPassport = true))
                        } else {
                            state
                        }
                    }
                    _snackbarMessage.value = "Saved ${scanToSave.usSize} to your Fit Passport"
                }
                .onFailure { error ->
                    _snackbarMessage.value = error.localizedMessage ?: "Could not save scan to Passport"
                }
        }
    }

    fun updateScanNoteAndPin(scanId: String, notes: String?, pinned: Boolean?) {
        viewModelScope.launch {
            repository.updateFitScanNotesAndPin(scanId, userNotes = notes, pinned = pinned)
                .onSuccess { _snackbarMessage.value = "Fit Passport updated" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun deleteScan(scanId: String) {
        viewModelScope.launch {
            repository.deleteFitScan(scanId)
                .onSuccess { _snackbarMessage.value = "Scan removed from Passport" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun addBrandDiaryEntry(
        brandName: String,
        styleName: String,
        sizeTried: String,
        bandFit: BandFitEval,
        cupFit: CupFitEval,
        comfortRating: Int,
        notes: String,
    ) {
        viewModelScope.launch {
            val entry = BrandFitEntry(
                userId = currentUserId,
                brandName = brandName.trim(),
                styleName = styleName.trim(),
                sizeTried = sizeTried.trim().uppercase(),
                bandFit = bandFit.name,
                cupFit = cupFit.name,
                comfortRating = comfortRating.toLong().coerceIn(1L, 5L),
                notes = notes.trim(),
            )
            repository.addBrandEntry(entry)
                .onSuccess { _snackbarMessage.value = "Logged ${entry.brandName} in Brand Fit Diary" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not save brand log" }
        }
    }

    fun deleteBrandDiaryEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteBrandEntry(entryId)
                .onSuccess { _snackbarMessage.value = "Brand entry removed" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun sendConciergeMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _conciergeState.value.isLoading) return

        val userMsg = ConciergeMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed,
        )
        _conciergeState.update {
            it.copy(
                messages = it.messages + userMsg,
                isLoading = true,
                streamingText = null,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            try {
                val diary = (brandDiaryState.value as? DataUiState.Success)?.data.orEmpty()
                val reply = aiService.streamConciergeReply(
                    history = chatHistory.toList(),
                    userMessage = trimmed,
                    latestScan = latestScanOrNull(),
                    profile = currentProfileOrDefault(),
                    brandDiary = diary,
                    onChunk = { partial ->
                        _conciergeState.update { it.copy(streamingText = partial) }
                    }
                )
                if (reply.isNotBlank()) {
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(reply) })
                    val modelMsg = ConciergeMessage(
                        id = "m_${System.currentTimeMillis()}",
                        isUser = false,
                        text = reply,
                    )
                    _conciergeState.update {
                        it.copy(
                            messages = it.messages + modelMsg,
                            streamingText = null,
                            isLoading = false,
                        )
                    }
                } else {
                    _conciergeState.update {
                        it.copy(
                            isLoading = false,
                            streamingText = null,
                            errorMessage = "The Fit Concierge returned an empty response. Please try again."
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Concierge streaming timed out", e)
                _conciergeState.update {
                    it.copy(
                        isLoading = false,
                        streamingText = null,
                        errorMessage = "Response timed out. Please try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Concierge chat failed", e)
                _conciergeState.update {
                    it.copy(
                        isLoading = false,
                        streamingText = null,
                        errorMessage = e.localizedMessage ?: "Concierge request failed."
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        _scanSession.value = ScanSessionState()
    }
}
