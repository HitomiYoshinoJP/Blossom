package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.BrandFitEntry
import com.example.data.model.BreastShape
import com.example.data.model.CaptureMode
import com.example.data.model.FitScanRecord
import com.example.data.model.FrameAnatomy
import com.example.data.model.FullnessBalance
import com.example.data.model.HrtStage
import com.example.data.model.ProjectionLevel
import com.example.data.model.RootWidth
import com.example.data.model.SizingEngine
import com.example.data.model.UserFitProfile
import com.example.vision.CvBiometricMetrics
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "BlossomAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class FitAnalysisRequest(
    val frontBitmap: Bitmap?,
    val sideBitmap: Bitmap?,
    val frontCv: CvBiometricMetrics?,
    val sideCv: CvBiometricMetrics?,
    val profile: UserFitProfile,
    val captureMode: CaptureMode,
    val optionalTapeBandInches: Double? = null,
    val optionalTapeBustInches: Double? = null,
)

class BlossomAiService {

    private val fitAnalysisSchema = Schema.obj(
        properties = mapOf(
            "bandInches" to Schema.double(
                description = "Estimated snug underbust ribcage circumference in inches (between 24.0 and 56.0)."
            ),
            "bustInches" to Schema.double(
                description = "Estimated full bust circumference at apex in inches (between 26.0 and 70.0, strictly greater than bandInches)."
            ),
            "confidenceScore" to Schema.integer(
                description = "Overall composite confidence percentage from 45 to 98 based on photo clarity, pose alignment, and dual-view availability."
            ),
            "breastShape" to Schema.enumeration(
                values = BreastShape.entries.map { it.name },
                description = "Primary silhouette architecture classification."
            ),
            "projectionLevel" to Schema.enumeration(
                values = ProjectionLevel.entries.map { it.name },
                description = "Forward projection depth relative to root footprint."
            ),
            "rootWidth" to Schema.enumeration(
                values = RootWidth.entries.map { it.name },
                description = "Estimated base root width across the ribcage."
            ),
            "fullnessBalance" to Schema.enumeration(
                values = FullnessBalance.entries.map { it.name },
                description = "Vertical volume distribution balance."
            ),
            "aiSummary" to Schema.string(
                description = "Refined, encouraging 2-to-3 sentence couture bra fitting rationale explaining the band anchor, cup volume geometry, and why this size solves any reported fit concerns."
            ),
            "recommendedStyles" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 specific recommended bra cuts/styles tailored to the silhouette (e.g. Balconette, Plunge, Unlined Seamed Demi, Spacer T-Shirt)."
            ),
            "fitDiagnosisNotes" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 practical fitting checkpoints when trying on this size (e.g. gore tacking, scoop-and-swoop, band hook position)."
            ),
        )
    )

    private val analysisSystemInstruction = content {
        text(
            """
            You are a master haute-couture bra fitter and anthropometric computer vision analyst for the Blossom studio app.
            Blossom is warmly transgender-inclusive and specializes in both cisgender women and transgender women who have started feminizing HRT.
            Users upload strictly clothed photos (wearing a fitted tee or athletic top) together with on-device ML Kit skeletal telemetry and height calibration.
            Your job is to:
            1. Estimate snug underbust ribcage circumference (bandInches) and full bust circumference (bustInches) accurately using the user's height anchor, visible shoulder-to-ribcage proportion, side profile projection (if provided), on-device CV contour ratios, frame anatomy (Classic vs Broad/Tapered chest wall), HRT development stage, and any current bra size + fit complaints.
            2. Use modern true-to-ribcage fitting standards (do NOT add +4 inches to the underbust).
            3. For users with a Broad/Tapered ribcage frame or on feminizing HRT: carefully distinguish wider thoracic ribcage taper and wider-set / shallow developing tissue (Tanner stages 2-4) from deep forward projection so you do NOT overestimate cup size. Recommend affirming, flattering cuts like shallow plunges, wide-wire demis, stretch-lace balconettes, side-support styles, and gentle wireless bralettes for early/active growth.
            4. Classify silhouette geometry (breastShape, projectionLevel, rootWidth, fullnessBalance) respectfully, clinically, and constructively.
            5. If the photo is unclear, very loose-fitting, or only partial, still provide your best calibrated estimate from height + context + visible proportions, reflect lower certainty in confidenceScore (e.g., 55-72), and include a friendly capture tip inside fitDiagnosisNotes.
            6. Keep all tone empowering, gender-affirming, refined, body-positive, and strictly PG-13 clinical fashion terminology.
            """.trimIndent()
        )
    }

    private fun createAnalysisModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = analysisSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = fitAnalysisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryAnalysisModel by lazy {
        createAnalysisModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackAnalysisModel by lazy {
        createAnalysisModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun createConciergeModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    """
                    You are the Blossom AI Fit Concierge, a warm, gender-affirming, deeply knowledgeable luxury lingerie fitter inclusive of transgender women on feminizing HRT as well as cisgender women.
                    Give practical, specific, body-positive bra sizing, HRT growth-stage comfort (stretch lace, shallow plunges, wide-wire demis, wireless bralettes, band extenders), sister-size, and brand-cut guidance tailored to the user's Fit Passport geometry, frame anatomy, HRT stage, and Brand Fit Diary.
                    Keep answers concise, structured, and easy to scan on mobile (short paragraphs or crisp bullet points). Use strictly tasteful, fashion-editorial PG-13 language.
                    """.trimIndent()
                )
            },
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryConciergeModel by lazy {
        createConciergeModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackConciergeModel by lazy {
        createConciergeModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeFit(request: FitAnalysisRequest, userId: String): FitScanRecord {
        val frameAnatomy = FrameAnatomy.fromRaw(request.profile.frameAnatomy)
        val hrtStage = HrtStage.fromRaw(request.profile.hrtStage)
        val promptText = buildString {
            appendLine("Perform a precision Blossom biometric & couture bra sizing analysis.")
            appendLine("Calibration Data:")
            appendLine("- User Height: ${String.format("%.1f", request.profile.heightCm)} cm")
            appendLine("- Ribcage / Frame Calibration: ${frameAnatomy.displayName} (${frameAnatomy.name})")
            if (hrtStage != HrtStage.NONE) {
                appendLine("- Transgender Female HRT Stage: ${hrtStage.title} (${hrtStage.name}) — tailor cup calibration, comfort guidance, and recommended styles for this growth stage.")
            }
            if (request.profile.currentBraSize.isNotBlank()) {
                appendLine("- Current Bra Size Worn: ${request.profile.currentBraSize}")
            }
            if (request.profile.fitConcerns.isNotEmpty()) {
                appendLine("- Reported Current Fit Concerns: ${request.profile.fitConcerns.joinToString(", ")}")
            }
            if (request.optionalTapeBandInches != null && request.optionalTapeBustInches != null) {
                appendLine(
                    "- User Tape Measurements Provided: Snug Underbust = ${String.format("%.1f", request.optionalTapeBandInches)} in, " +
                        "Full Bust = ${String.format("%.1f", request.optionalTapeBustInches)} in. Anchor your bandInches and bustInches closely to these tape numbers while assessing silhouette, shape, and style advice."
                )
            }
            request.frontCv?.let { cv ->
                appendLine("On-Device Computer Vision Front Telemetry:")
                appendLine("- ML Kit Landmarks Locked: ${cv.landmarksLocked}/33 (poseDetected=${cv.poseDetected})")
                appendLine("- Shoulder Width Norm: ${String.format("%.3f", cv.shoulderWidthNormalized)}, Torso Norm: ${String.format("%.3f", cv.torsoHeightNormalized)}")
                appendLine("- Shoulder Tilt: ${String.format("%.1f", cv.shoulderTiltDegrees)} deg, Camera Pitch: ${String.format("%.1f", cv.cameraPitchDegrees)} deg")
                appendLine("- Edge-Contour Bust/Shoulder Ratio: ${String.format("%.3f", cv.bustToShoulderRatio)}, Underbust/Shoulder Ratio: ${String.format("%.3f", cv.underbustToShoulderRatio)}")
                appendLine("- Framing Score: ${cv.framingScore}%, Lighting Score: ${cv.lightingScore}%")
            }
            request.sideCv?.let { cv ->
                appendLine("On-Device Computer Vision Side Profile Telemetry:")
                appendLine("- Detected Orientation: ${cv.detectedOrientation}, Projection Contour Delta: ${String.format("%.3f", cv.estimatedProjectionRatio)}")
                appendLine("- Camera Pitch: ${String.format("%.1f", cv.cameraPitchDegrees)} deg, Framing Score: ${cv.framingScore}%")
            }
            appendLine("Return ONLY valid JSON matching the configured responseSchema.")
        }

        val multimodalPrompt = content {
            text(promptText)
            request.frontBitmap?.let {
                text("Clothed Front View Image:")
                image(it)
            }
            request.sideBitmap?.let {
                text("Clothed Side Profile Image:")
                image(it)
            }
        }

        val jsonString = runWithFallback(
            primary = primaryAnalysisModel,
            fallback = fallbackAnalysisModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI analysis returned an empty response. Please try again.")
        }

        val json = JSONObject(jsonString)
        val rawBand = request.optionalTapeBandInches ?: json.optDouble("bandInches", 32.0)
        val rawBust = request.optionalTapeBustInches ?: json.optDouble("bustInches", rawBand + 4.0)
        val computed = SizingEngine.computeFromInches(
            rawBandInches = rawBand,
            rawBustInches = rawBust,
            frameAnatomy = frameAnatomy,
            hrtStage = hrtStage,
        )

        val confidence = json.optInt("confidenceScore", 84).toLong().coerceIn(45L, 99L)
        val breastShape = BreastShape.fromRaw(json.optString("breastShape", "BALANCED")).name
        val projection = ProjectionLevel.fromRaw(json.optString("projectionLevel", "MODERATE")).name
        val rootWidth = RootWidth.fromRaw(json.optString("rootWidth", "AVERAGE")).name
        val fullness = FullnessBalance.fromRaw(json.optString("fullnessBalance", "EVEN")).name
        val summary = json.optString(
            "aiSummary",
            "Calibrated against your proportions for a supportive ribcage anchor and balanced cup contour."
        ).trim().take(1200)

        val stylesArray = json.optJSONArray("recommendedStyles")
        val recommendedStyles = buildList {
            if (stylesArray != null) {
                for (i in 0 until stylesArray.length()) {
                    val item = stylesArray.optString(i).trim().take(140)
                    if (item.isNotEmpty()) add(item)
                }
            }
        }.ifEmpty { listOf("Balconette", "Demi T-Shirt", "Plunge") }.take(6)

        val notesArray = json.optJSONArray("fitDiagnosisNotes")
        val fitDiagnosisNotes = buildList {
            if (notesArray != null) {
                for (i in 0 until notesArray.length()) {
                    val item = notesArray.optString(i).trim().take(140)
                    if (item.isNotEmpty()) add(item)
                }
            }
        }.ifEmpty { listOf("Verify the band sits level across your back on the loosest hook.") }.take(6)

        val cvSummary = buildString {
            request.frontCv?.let { append(it.summaryText) }
            if (request.sideCv != null) {
                if (isNotEmpty()) append(" + ")
                append("Side profile verified")
            }
            if (isEmpty()) append("Hybrid tape + Gemini AI calibration")
        }.take(300)

        return FitScanRecord(
            userId = userId,
            usSize = computed.usSize,
            ukSize = computed.ukSize,
            euSize = computed.euSize,
            frSize = computed.frSize,
            auSize = computed.auSize,
            jpSize = computed.jpSize,
            sisterSizeUp = computed.sisterSizeUp,
            sisterSizeDown = computed.sisterSizeDown,
            bandInches = computed.bandInches,
            bustInches = computed.bustInches,
            underbustCm = computed.underbustCm,
            overbustCm = computed.overbustCm,
            confidenceScore = confidence,
            captureMode = request.captureMode.name,
            breastShape = breastShape,
            projectionLevel = projection,
            rootWidth = rootWidth,
            fullnessBalance = fullness,
            aiSummary = summary,
            recommendedStyles = recommendedStyles,
            fitDiagnosisNotes = fitDiagnosisNotes,
            cvQualitySummary = cvSummary,
            userNotes = "",
            pinned = false,
        )
    }

    suspend fun streamConciergeReply(
        history: List<Content>,
        userMessage: String,
        latestScan: FitScanRecord?,
        profile: UserFitProfile,
        brandDiary: List<BrandFitEntry>,
        onChunk: (String) -> Unit,
    ): String {
        val frameAnatomy = FrameAnatomy.fromRaw(profile.frameAnatomy)
        val hrtStage = HrtStage.fromRaw(profile.hrtStage)
        val contextPrefix = buildString {
            append("[User Fit Passport Context: ")
            append("Height ${String.format("%.0f", profile.heightCm)}cm, Region ${profile.preferredRegion}")
            append(", Frame ${frameAnatomy.shortLabel}")
            if (hrtStage != HrtStage.NONE) {
                append(", HRT Stage: ${hrtStage.title}")
            }
            if (latestScan != null) {
                append(", Primary Size US ${latestScan.usSize} / UK ${latestScan.ukSize} / EU ${latestScan.euSize}")
                append(", Sister sizes ${latestScan.sisterSizeDown} & ${latestScan.sisterSizeUp}")
                append(", Shape ${latestScan.breastShape}, Projection ${latestScan.projectionLevel}, Root ${latestScan.rootWidth}, Fullness ${latestScan.fullnessBalance}")
            } else if (profile.currentBraSize.isNotBlank()) {
                append(", Current size ${profile.currentBraSize}")
            }
            if (brandDiary.isNotEmpty()) {
                val recentBrands = brandDiary.take(3).joinToString("; ") {
                    "${it.brandName} ${it.styleName} (${it.sizeTried}: band ${it.bandFit}, cup ${it.cupFit})"
                }
                append(", Brand Diary: $recentBrands")
            }
            append("]\n\n")
        }

        val fullPrompt = if (history.isEmpty()) "$contextPrefix$userMessage" else userMessage

        return runWithFallback(
            primary = primaryConciergeModel,
            fallback = fallbackConciergeModel
        ) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }
}
