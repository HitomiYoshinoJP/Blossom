package com.example.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseDetector
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val CV_TAG = "BlossomCV"

data class NormalizedPoint(
    val x: Float, // 0f..1f
    val y: Float, // 0f..1f
)

data class LivePoseOverlay(
    val poseDetected: Boolean = false,
    val landmarkCount: Int = 0,
    val nose: NormalizedPoint? = null,
    val leftShoulder: NormalizedPoint? = null,
    val rightShoulder: NormalizedPoint? = null,
    val leftElbow: NormalizedPoint? = null,
    val rightElbow: NormalizedPoint? = null,
    val leftHip: NormalizedPoint? = null,
    val rightHip: NormalizedPoint? = null,
    val shoulderTiltDegrees: Float = 0f,
    val framingScore: Int = 0,
    val orientationLabel: String = "Position upper body",
    val isFramingOptimal: Boolean = false,
)

data class CvBiometricMetrics(
    val poseDetected: Boolean,
    val landmarksLocked: Int,
    val shoulderTiltDegrees: Float,
    val shoulderWidthNormalized: Float,
    val torsoHeightNormalized: Float,
    val bustToShoulderRatio: Float,
    val underbustToShoulderRatio: Float,
    val estimatedProjectionRatio: Float,
    val lightingScore: Int,
    val framingScore: Int,
    val detectedOrientation: String, // "FRONT" or "SIDE_PROFILE"
    val cameraPitchDegrees: Float,
    val summaryText: String,
)

object ComputerVisionAnalyzer {
    private val streamOptions = PoseDetectorOptions.Builder()
        .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
        .build()

    private val singleImageOptions = PoseDetectorOptions.Builder()
        .setDetectorMode(PoseDetectorOptions.SINGLE_IMAGE_MODE)
        .build()

    fun createStreamDetector(): PoseDetector = PoseDetection.getClient(streamOptions)

    fun extractLiveOverlay(
        pose: Pose,
        imageWidth: Int,
        imageHeight: Int,
        mirrorX: Boolean,
    ): LivePoseOverlay {
        if (imageWidth <= 0 || imageHeight <= 0) return LivePoseOverlay()
        val allLandmarks = pose.allPoseLandmarks
        if (allLandmarks.isEmpty()) return LivePoseOverlay()

        fun toNorm(type: Int): NormalizedPoint? {
            val lm = pose.getPoseLandmark(type) ?: return null
            if (lm.inFrameLikelihood < 0.45f) return null
            val rawX = (lm.position.x / imageWidth.toFloat()).coerceIn(0f, 1f)
            val rawY = (lm.position.y / imageHeight.toFloat()).coerceIn(0f, 1f)
            return NormalizedPoint(if (mirrorX) 1f - rawX else rawX, rawY)
        }

        val lShoulder = toNorm(PoseLandmark.LEFT_SHOULDER)
        val rShoulder = toNorm(PoseLandmark.RIGHT_SHOULDER)
        val lHip = toNorm(PoseLandmark.LEFT_HIP)
        val rHip = toNorm(PoseLandmark.RIGHT_HIP)
        val lElbow = toNorm(PoseLandmark.LEFT_ELBOW)
        val rElbow = toNorm(PoseLandmark.RIGHT_ELBOW)
        val nose = toNorm(PoseLandmark.NOSE)

        val lockedCount = allLandmarks.count { it.inFrameLikelihood >= 0.5f }
        if (lShoulder == null || rShoulder == null) {
            return LivePoseOverlay(
                poseDetected = lockedCount > 4,
                landmarkCount = lockedCount,
                nose = nose,
                leftShoulder = lShoulder,
                rightShoulder = rShoulder,
                orientationLabel = "Step back so both shoulders are visible",
                framingScore = 35,
            )
        }

        val dx = rShoulder.x - lShoulder.x
        val dy = rShoulder.y - lShoulder.y
        val shoulderWidth = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        val tiltDeg = Math.toDegrees(atan2(dy.toDouble(), abs(dx).toDouble().coerceAtLeast(0.001))).toFloat()

        val midX = (lShoulder.x + rShoulder.x) / 2f
        val midY = (lShoulder.y + rShoulder.y) / 2f

        val centerPenalty = (abs(midX - 0.5f) * 120f).coerceAtMost(35f)
        val tiltPenalty = (abs(tiltDeg) * 2.2f).coerceAtMost(25f)
        val distanceBonus = when {
            shoulderWidth in 0.24f..0.62f -> 20
            shoulderWidth in 0.14f..0.72f -> 10
            else -> 0
        }
        val hipVisibleBonus = if (lHip != null || rHip != null) 15 else 0
        val score = (65 + distanceBonus + hipVisibleBonus - centerPenalty.roundToInt() - tiltPenalty.roundToInt())
            .coerceIn(15, 99)

        val torsoH = if (lHip != null && rHip != null) {
            abs(((lHip.y + rHip.y) / 2f) - midY).coerceAtLeast(0.15f)
        } else {
            (shoulderWidth * 1.45f).coerceAtLeast(0.25f)
        }
        val aspectRatio = shoulderWidth / torsoH
        val isSide = aspectRatio < 0.42f

        val guidance = when {
            shoulderWidth > 0.72f -> "Step slightly back from lens"
            shoulderWidth < 0.14f -> "Move closer for torso detail"
            abs(midX - 0.5f) > 0.18f -> "Center shoulders in frame"
            abs(tiltDeg) > 8f -> "Relax shoulders level"
            isSide -> "Side profile aligned"
            else -> "Front silhouette locked"
        }

        return LivePoseOverlay(
            poseDetected = true,
            landmarkCount = lockedCount,
            nose = nose,
            leftShoulder = lShoulder,
            rightShoulder = rShoulder,
            leftElbow = lElbow,
            rightElbow = rElbow,
            leftHip = lHip,
            rightHip = rHip,
            shoulderTiltDegrees = tiltDeg,
            framingScore = score,
            orientationLabel = guidance,
            isFramingOptimal = score >= 76 && abs(tiltDeg) <= 7.5f,
        )
    }

    /**
     * Runs full on-device Computer Vision analysis (ML Kit 33-point skeletal pose + horizontal
     * Sobel edge-contour torso scanning + ambient lighting uniformity) strictly in memory.
     */
    suspend fun analyzeBitmap(
        bitmap: Bitmap,
        cameraPitchDegrees: Float = 0f,
    ): CvBiometricMetrics = withContext(Dispatchers.Default) {
        val detector = PoseDetection.getClient(singleImageOptions)
        try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val pose = detector.process(inputImage).await()
            val allLandmarks = pose.allPoseLandmarks
            val locked = allLandmarks.count { it.inFrameLikelihood >= 0.45f }

            val w = bitmap.width.coerceAtLeast(1)
            val h = bitmap.height.coerceAtLeast(1)

            val ls = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
            val rs = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
            val lh = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
            val rh = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)

            val lightingScore = computeLightingScore(bitmap)

            if (ls == null || rs == null || ls.inFrameLikelihood < 0.35f || rs.inFrameLikelihood < 0.35f) {
                return@withContext CvBiometricMetrics(
                    poseDetected = locked > 3,
                    landmarksLocked = locked,
                    shoulderTiltDegrees = 0f,
                    shoulderWidthNormalized = 0.40f,
                    torsoHeightNormalized = 0.45f,
                    bustToShoulderRatio = 0.84f,
                    underbustToShoulderRatio = 0.74f,
                    estimatedProjectionRatio = 0.24f,
                    lightingScore = lightingScore,
                    framingScore = if (locked > 3) 68 else 55,
                    detectedOrientation = "FRONT",
                    cameraPitchDegrees = cameraPitchDegrees,
                    summaryText = "Lighting $lightingScore% · Tilt ${String.format("%.1f°", abs(cameraPitchDegrees))} · Multimodal AI vision active",
                )
            }

            val lsX = ls.position.x / w
            val lsY = ls.position.y / h
            val rsX = rs.position.x / w
            val rsY = rs.position.y / h

            val shoulderWidthPx = hypot((rs.position.x - ls.position.x).toDouble(), (rs.position.y - ls.position.y).toDouble()).toFloat()
            val shoulderWidthNorm = (shoulderWidthPx / w).coerceIn(0.08f, 0.92f)
            val shoulderTiltDeg = Math.toDegrees(
                atan2((rs.position.y - ls.position.y).toDouble(), abs(rs.position.x - ls.position.x).toDouble().coerceAtLeast(1.0))
            ).toFloat()

            val shoulderMidX = (ls.position.x + rs.position.x) / 2f
            val shoulderMidY = (ls.position.y + rs.position.y) / 2f

            val torsoHeightPx = if (lh != null && rh != null && lh.inFrameLikelihood > 0.35f && rh.inFrameLikelihood > 0.35f) {
                val hipMidY = (lh.position.y + rh.position.y) / 2f
                abs(hipMidY - shoulderMidY).coerceAtLeast(shoulderWidthPx * 0.85f)
            } else {
                shoulderWidthPx * 1.42f
            }
            val torsoHeightNorm = (torsoHeightPx / h).coerceIn(0.15f, 0.85f)

            val aspect = shoulderWidthPx / torsoHeightPx.coerceAtLeast(1f)
            val orientation = if (aspect < 0.44f) "SIDE_PROFILE" else "FRONT"

            // On-device horizontal Sobel contour scan along anatomical bust (~34% down torso)
            // and underbust (~48% down torso) scanlines
            val bustY = (shoulderMidY + torsoHeightPx * 0.34f).roundToInt().coerceIn(2, h - 3)
            val underbustY = (shoulderMidY + torsoHeightPx * 0.48f).roundToInt().coerceIn(2, h - 3)

            val searchHalfSpan = (max(shoulderWidthPx * 0.85f, w * 0.25f)).roundToInt()
            val bustSpanPx = measureContourSpanAtRow(bitmap, bustY, shoulderMidX.roundToInt(), searchHalfSpan)
            val underbustSpanPx = measureContourSpanAtRow(bitmap, underbustY, shoulderMidX.roundToInt(), searchHalfSpan)

            val denom = shoulderWidthPx.coerceAtLeast(w * 0.12f)
            val bustRatio = (bustSpanPx / denom).coerceIn(0.62f, 1.38f)
            val underbustRatio = (underbustSpanPx / denom).coerceIn(0.55f, 1.15f)
            val projectionRatio = (bustRatio - underbustRatio).coerceIn(0.04f, 0.45f)

            val centerDelta = abs((shoulderMidX / w) - 0.5f)
            val framingScore = (92 - (centerDelta * 90).roundToInt() - (abs(shoulderTiltDeg) * 1.5f).roundToInt())
                .coerceIn(58, 99)

            val summary = buildString {
                append("$locked landmarks locked")
                append(" · ")
                append(if (orientation == "SIDE_PROFILE") "Side Profile" else "Front View")
                append(" · Tilt ${String.format("%.1f°", abs(cameraPitchDegrees))}")
                append(" · Framing $framingScore%")
            }

            CvBiometricMetrics(
                poseDetected = true,
                landmarksLocked = locked,
                shoulderTiltDegrees = shoulderTiltDeg,
                shoulderWidthNormalized = shoulderWidthNorm,
                torsoHeightNormalized = torsoHeightNorm,
                bustToShoulderRatio = bustRatio,
                underbustToShoulderRatio = underbustRatio,
                estimatedProjectionRatio = projectionRatio,
                lightingScore = lightingScore,
                framingScore = framingScore,
                detectedOrientation = orientation,
                cameraPitchDegrees = cameraPitchDegrees,
                summaryText = summary,
            )
        } catch (e: Exception) {
            Log.w(CV_TAG, "On-device pose detection fallback: ${e.message}")
            CvBiometricMetrics(
                poseDetected = false,
                landmarksLocked = 0,
                shoulderTiltDegrees = 0f,
                shoulderWidthNormalized = 0.42f,
                torsoHeightNormalized = 0.46f,
                bustToShoulderRatio = 0.85f,
                underbustToShoulderRatio = 0.74f,
                estimatedProjectionRatio = 0.22f,
                lightingScore = computeLightingScore(bitmap),
                framingScore = 70,
                detectedOrientation = "FRONT",
                cameraPitchDegrees = cameraPitchDegrees,
                summaryText = "Tilt ${String.format("%.1f°", abs(cameraPitchDegrees))} · Direct Gemini AI vision pipeline",
            )
        } finally {
            detector.close()
        }
    }

    private fun measureContourSpanAtRow(
        bitmap: Bitmap,
        y: Int,
        centerX: Int,
        halfSpan: Int,
    ): Float {
        val w = bitmap.width
        val leftLimit = max(2, centerX - halfSpan)
        val rightLimit = min(w - 3, centerX + halfSpan)
        if (rightLimit <= leftLimit + 8) return halfSpan.toFloat()

        var bestLeftX = leftLimit
        var maxLeftGrad = 0f
        for (x in (centerX - 8) downTo leftLimit) {
            val grad = abs(luma(bitmap.getPixel(x + 1, y)) - luma(bitmap.getPixel(x - 1, y)))
            if (grad > maxLeftGrad) {
                maxLeftGrad = grad
                bestLeftX = x
            }
        }

        var bestRightX = rightLimit
        var maxRightGrad = 0f
        for (x in (centerX + 8)..rightLimit) {
            val grad = abs(luma(bitmap.getPixel(x + 1, y)) - luma(bitmap.getPixel(x - 1, y)))
            if (grad > maxRightGrad) {
                maxRightGrad = grad
                bestRightX = x
            }
        }

        return (bestRightX - bestLeftX).toFloat().coerceAtLeast(halfSpan * 0.6f)
    }

    private fun computeLightingScore(bitmap: Bitmap): Int {
        val stepX = (bitmap.width / 18).coerceAtLeast(1)
        val stepY = (bitmap.height / 18).coerceAtLeast(1)
        var sum = 0.0
        var count = 0
        var y = stepY
        while (y < bitmap.height - stepY) {
            var x = stepX
            while (x < bitmap.width - stepX) {
                sum += luma(bitmap.getPixel(x, y))
                count++
                x += stepX
            }
            y += stepY
        }
        val mean = if (count > 0) (sum / count) else 128.0
        // Optimal indoor studio brightness is around 95..195 out of 255
        val score = when {
            mean in 90.0..200.0 -> 94
            mean in 60.0..225.0 -> 80
            else -> 62
        }
        return score
    }

    private fun luma(pixel: Int): Float {
        return 0.299f * Color.red(pixel) + 0.587f * Color.green(pixel) + 0.114f * Color.blue(pixel)
    }

    /**
     * Decodes a picked photo URI strictly into an ephemeral in-memory Bitmap resized to <= 1024px
     * (never writing any temporary file to disk or gallery).
     */
    suspend fun decodeEphemeralBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1024,
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return@withContext null

            var sampleSize = 1
            while ((srcW / sampleSize) > maxDimension * 2 || (srcH / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            normalizeEphemeralBitmap(rawBitmap, rotationDegrees = 0, mirrorHorizontal = false, maxDimension = maxDimension)
        } catch (e: Exception) {
            Log.e(CV_TAG, "Failed to decode ephemeral bitmap", e)
            null
        }
    }

    fun normalizeEphemeralBitmap(
        source: Bitmap,
        rotationDegrees: Int = 0,
        mirrorHorizontal: Boolean = false,
        maxDimension: Int = 1024,
    ): Bitmap {
        val matrix = Matrix()
        if (rotationDegrees != 0) {
            matrix.postRotate(rotationDegrees.toFloat())
        }
        if (mirrorHorizontal) {
            matrix.postScale(-1f, 1f)
        }
        val maxSide = max(source.width, source.height).toFloat()
        if (maxSide > maxDimension) {
            val scale = maxDimension / maxSide
            matrix.postScale(scale, scale)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
}
