package com.example.data.model

import kotlin.math.abs
import kotlin.math.roundToInt

data class ComputedSizeSet(
    val usBand: Int,
    val cupIndex: Int,
    val usSize: String,
    val ukSize: String,
    val euSize: String,
    val frSize: String,
    val auSize: String,
    val jpSize: String,
    val sisterSizeUp: String,
    val sisterSizeDown: String,
    val bandInches: Double,
    val bustInches: Double,
    val underbustCm: Double,
    val overbustCm: Double,
)

object SizingEngine {
    private val usCups = listOf("AA", "A", "B", "C", "D", "DD", "DDD", "G", "H", "I", "J", "K", "L", "M")
    private val ukCups = listOf("AA", "A", "B", "C", "D", "DD", "E", "F", "FF", "G", "GG", "H", "HH", "J")
    private val euCups = listOf("AA", "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M")
    private val jpCups = listOf("A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M", "N")

    val supportedBands = listOf(28, 30, 32, 34, 36, 38, 40, 42, 44, 46, 48, 50)
    val supportedUsCups = usCups

    /**
     * Converts raw snug underbust and full bust measurements (in inches) into a complete
     * modern ABTF-aligned international size set with sister sizes.
     *
     * When calibrated for a broad/tapered chest wall (transgender female / athletic ribcage)
     * or active HRT breast development, applies an anatomical thoracic-taper correction so wider
     * ribcage breadth does not overestimate forward cup volume by 1–2 cups.
     */
    fun computeFromInches(
        rawBandInches: Double,
        rawBustInches: Double,
        frameAnatomy: FrameAnatomy = FrameAnatomy.STANDARD,
        hrtStage: HrtStage = HrtStage.NONE,
    ): ComputedSizeSet {
        val bandIn = rawBandInches.coerceIn(24.0, 56.0)
        val bustIn = rawBustInches.coerceIn((bandIn + 0.5).coerceAtLeast(26.0), 70.0)
        val underbustCm = (bandIn * 2.54).coerceIn(58.0, 145.0)
        val overbustCm = (bustIn * 2.54).coerceIn(65.0, 180.0)

        // Modern true-to-ribcage band sizing (even integer closest to snug underbust, +1 for odd)
        val roundedBand = bandIn.roundToInt()
        val usBand = (if (roundedBand % 2 == 0) roundedBand else roundedBand + 1)
            .coerceIn(26, 54)

        val rawDelta = (bustIn - usBand).coerceAtLeast(0.0)
        val taperOffset = when {
            frameAnatomy == FrameAnatomy.BROAD_TAPERED && hrtStage in listOf(
                HrtStage.STARTING_0_6M,
                HrtStage.DEVELOPING_6_18M
            ) -> 1.0
            frameAnatomy == FrameAnatomy.BROAD_TAPERED -> 0.85
            hrtStage == HrtStage.STARTING_0_6M -> 0.65
            hrtStage == HrtStage.DEVELOPING_6_18M -> 0.5
            else -> 0.0
        }
        val effectiveDelta = (rawDelta - taperOffset).coerceAtLeast(0.0)

        // cupIndex: 0 = AA (<0.75"), 1 = A (~1"), 2 = B (~2"), 3 = C (~3"), ...
        val cupIndex = when {
            effectiveDelta < 0.75 -> 0
            else -> effectiveDelta.roundToInt().coerceIn(1, usCups.lastIndex)
        }

        return buildSizeSet(
            usBand = usBand,
            cupIndex = cupIndex,
            bandInches = round1(bandIn),
            bustInches = round1(bustIn),
            underbustCm = round1(underbustCm),
            overbustCm = round1(overbustCm),
        )
    }

    fun computeFromBandAndCup(usBand: Int, cupIndex: Int): ComputedSizeSet {
        val safeBand = usBand.coerceIn(26, 54)
        val safeCup = cupIndex.coerceIn(0, usCups.lastIndex)
        val estBustIn = (safeBand + safeCup.coerceAtLeast(1)).toDouble().coerceIn(26.0, 70.0)
        val estBandIn = safeBand.toDouble().coerceIn(24.0, 56.0)
        return buildSizeSet(
            usBand = safeBand,
            cupIndex = safeCup,
            bandInches = round1(estBandIn),
            bustInches = round1(estBustIn),
            underbustCm = round1((estBandIn * 2.54).coerceIn(58.0, 145.0)),
            overbustCm = round1((estBustIn * 2.54).coerceIn(65.0, 180.0)),
        )
    }

    private fun buildSizeSet(
        usBand: Int,
        cupIndex: Int,
        bandInches: Double,
        bustInches: Double,
        underbustCm: Double,
        overbustCm: Double,
    ): ComputedSizeSet {
        val usCup = usCups[cupIndex]
        val ukCup = ukCups[cupIndex]
        val euCup = euCups[cupIndex]
        val jpCup = jpCups[cupIndex]

        // Standard band conversions:
        // US 32 -> EU 70, FR 85, AU 10, JP 70
        val euBand = (((usBand - 28) / 2) * 5 + 60).coerceIn(55, 125)
        val frBand = (euBand + 15).coerceIn(70, 140)
        val auBand = (usBand - 22).coerceIn(4, 32)

        val sisterUpBand = (usBand + 2).coerceAtMost(54)
        val sisterUpCup = usCups[(cupIndex - 1).coerceAtLeast(0)]
        val sisterDownBand = (usBand - 2).coerceAtLeast(26)
        val sisterDownCup = usCups[(cupIndex + 1).coerceAtMost(usCups.lastIndex)]

        return ComputedSizeSet(
            usBand = usBand,
            cupIndex = cupIndex,
            usSize = "$usBand$usCup",
            ukSize = "$usBand$ukCup",
            euSize = "$euBand$euCup",
            frSize = "$frBand$euCup",
            auSize = "$auBand$ukCup",
            jpSize = "$jpCup$euBand",
            sisterSizeUp = "$sisterUpBand$sisterUpCup",
            sisterSizeDown = "$sisterDownBand$sisterDownCup",
            bandInches = bandInches,
            bustInches = bustInches,
            underbustCm = underbustCm,
            overbustCm = overbustCm,
        )
    }

    fun formatHeight(heightCm: Double, unitSystem: UnitSystem): String {
        return when (unitSystem) {
            UnitSystem.METRIC -> "${heightCm.roundToInt()} cm"
            UnitSystem.IMPERIAL -> {
                val totalInches = (heightCm / 2.54).roundToInt()
                val feet = totalInches / 12
                val inches = totalInches % 12
                "$feet' $inches\""
            }
        }
    }

    fun formatMeasurement(inches: Double, cm: Double, unitSystem: UnitSystem): String {
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> String.format("%.1f\"", inches)
            UnitSystem.METRIC -> String.format("%.1f cm", cm)
        }
    }

    private fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0

    fun isReasonableDelta(bandInches: Double, bustInches: Double): Boolean =
        abs(bustInches - bandInches) in 0.2..16.0
}
