package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UnitSystem(val label: String) {
    IMPERIAL("in / ft"),
    METRIC("cm"),
    ;

    companion object {
        fun fromRaw(raw: String): UnitSystem =
            entries.firstOrNull { it.name == raw } ?: IMPERIAL
    }
}

enum class SizingRegion(val code: String, val displayName: String) {
    US("US", "United States"),
    UK("UK", "United Kingdom"),
    EU("EU", "Europe"),
    FR("FR", "France"),
    AU("AU", "Australia / NZ"),
    JP("JP", "Japan"),
    ;

    companion object {
        fun fromRaw(raw: String): SizingRegion =
            entries.firstOrNull { it.name == raw } ?: US
    }
}

enum class CaptureMode(val displayLabel: String) {
    DUAL_VIEW_CV("Dual-View CV + AI"),
    FRONT_SELFIE_CV("Front Selfie CV + AI"),
    PHOTO_IMPORT_CV("Imported Photo CV + AI"),
    HYBRID_TAPE("Hybrid Tape + AI"),
    ;

    companion object {
        fun fromRaw(raw: String): CaptureMode =
            entries.firstOrNull { it.name == raw } ?: FRONT_SELFIE_CV
    }
}

enum class BreastShape(val displayName: String) {
    TEARDROP("Teardrop"),
    ROUND("Round"),
    BELL("Bell"),
    ATHLETIC("Athletic"),
    EAST_WEST("East-West"),
    SIDE_SET("Side Set"),
    RELAXED("Relaxed"),
    SLENDER("Slender"),
    ASYMMETRIC("Asymmetric"),
    BALANCED("Balanced"),
    ;

    companion object {
        fun fromRaw(raw: String): BreastShape =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: BALANCED
    }
}

enum class ProjectionLevel(val displayName: String) {
    SHALLOW("Shallow"),
    MODERATE("Moderate"),
    PROJECTED("Projected"),
    VERY_PROJECTED("Very Projected"),
    ;

    companion object {
        fun fromRaw(raw: String): ProjectionLevel =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: MODERATE
    }
}

enum class RootWidth(val displayName: String) {
    NARROW("Narrow Root"),
    AVERAGE("Average Root"),
    WIDE("Wide Root"),
    ;

    companion object {
        fun fromRaw(raw: String): RootWidth =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: AVERAGE
    }
}

enum class FullnessBalance(val displayName: String) {
    FULL_ON_TOP("Full on Top"),
    EVEN("Even Fullness"),
    FULL_ON_BOTTOM("Full on Bottom"),
    ;

    companion object {
        fun fromRaw(raw: String): FullnessBalance =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: EVEN
    }
}

enum class BandFitEval(val displayName: String) {
    TOO_TIGHT("Band Tight"),
    PERFECT("Band Perfect"),
    TOO_LOOSE("Band Loose"),
    ;

    companion object {
        fun fromRaw(raw: String): BandFitEval =
            entries.firstOrNull { it.name == raw } ?: PERFECT
    }
}

enum class CupFitEval(val displayName: String) {
    TOO_SMALL("Cup Small"),
    PERFECT("Cup Perfect"),
    GAPING("Cup Gaping"),
    ;

    companion object {
        fun fromRaw(raw: String): CupFitEval =
            entries.firstOrNull { it.name == raw } ?: PERFECT
    }
}

enum class FrameAnatomy(val displayName: String, val shortLabel: String) {
    STANDARD("Classic Frame Proportion", "Classic Frame"),
    BROAD_TAPERED("Broad / Tapered Chest Wall (Trans & Athletic Inclusive)", "Broad / Tapered"),
    ;

    companion object {
        fun fromRaw(raw: String): FrameAnatomy =
            entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

enum class HrtStage(
    val chipLabel: String,
    val title: String,
    val guidanceSummary: String,
    val recommendedCuts: List<String>,
) {
    NONE(
        chipLabel = "Not on HRT",
        title = "Standard Sizing Mode",
        guidanceSummary = "Standard sizing calibrated strictly to your height and silhouette proportions.",
        recommendedCuts = emptyList(),
    ),
    STARTING_0_6M(
        chipLabel = "HRT 0–6 mo",
        title = "Early HRT Development (0–6 Months)",
        guidanceSummary = "Tissue budding and sensitivity are common in early months. Soft wireless bralettes, lightly lined shallow plunges, and gentle wide-band cuts provide affirming comfort without rigid wires.",
        recommendedCuts = listOf("Wireless Stretch Bralette", "Shallow Plunge", "Lightly Lined Triangle", "Soft Cotton T-Shirt"),
    ),
    DEVELOPING_6_18M(
        chipLabel = "HRT 6–18 mo",
        title = "Active HRT Growth (6–18 Months)",
        guidanceSummary = "As breast tissue develops with a wider root and gradual projection, stretch-lace upper cups and wide-wire demi cuts prevent top gaping while adapting gracefully as your size grows.",
        recommendedCuts = listOf("Stretch-Lace Balconette", "Wide-Wire Demi", "Shallow Plunge", "Adaptive Hook Bralette"),
    ),
    MATURING_18_36M(
        chipLabel = "HRT 18–36 mo",
        title = "Rounding & Filling Stage (18–36 Months)",
        guidanceSummary = "Upper and lower pole fullness begin rounding out. Half-cup balconettes, side-support plunges, and spacer-foam T-shirt bras give natural centering and lift for wider-set silhouettes.",
        recommendedCuts = listOf("Side-Support Plunge", "Half-Cup Balconette", "Spacer-Foam T-Shirt", "Wide-Wire Demi"),
    ),
    ESTABLISHED_36M_PLUS(
        chipLabel = "HRT 36+ mo",
        title = "Established HRT Contour (36+ Months)",
        guidanceSummary = "With settled tissue density and projection, focus on exact ribcage band anchoring and wire width matching your natural root footprint for all-day comfort and tailored shape.",
        recommendedCuts = listOf("Tailored Balconette", "Side-Support Plunge", "Contour Demi", "Unlined Seamed Full-Cup"),
    ),
    ;

    companion object {
        fun fromRaw(raw: String): HrtStage =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class FitConcern(val label: String) {
    BAND_RIDES_UP("Band rides up"),
    GAPING_CUPS("Cups gape at top"),
    STRAPS_SLIPPING("Straps slip"),
    SPILLAGE("Spillage / quad-boob"),
    WIRE_DIGGING("Underwire digs in"),
    CENTER_GORE_FLOATS("Center gore floats"),
    WIDE_SET_GAPS("Wide-set / outer fullness"),
    SHALLOW_TOP_GAPING("Shallow / developing shape"),
    BROAD_BAND_TAPER("Broader / tapered ribcage"),
    SHOULDER_PRESSURE("Shoulder strain"),
    ASYMMETRY_FIT("Slight asymmetry"),
}

@Keep
@IgnoreExtraProperties
data class UserFitProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val heightCm: Double = 165.0,
    val unitSystem: String = UnitSystem.IMPERIAL.name,
    val preferredRegion: String = SizingRegion.US.name,
    val currentBraSize: String = "",
    val fitConcerns: List<String> = emptyList(),
    val frameAnatomy: String = FrameAnatomy.STANDARD.name,
    val hrtStage: String = HrtStage.NONE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FitScanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val usSize: String = "34C",
    val ukSize: String = "34C",
    val euSize: String = "75C",
    val frSize: String = "90C",
    val auSize: String = "12C",
    val jpSize: String = "C75",
    val sisterSizeUp: String = "36B",
    val sisterSizeDown: String = "32D",
    val bandInches: Double = 32.0,
    val bustInches: Double = 35.0,
    val underbustCm: Double = 81.3,
    val overbustCm: Double = 88.9,
    val confidenceScore: Long = 85L,
    val captureMode: String = CaptureMode.FRONT_SELFIE_CV.name,
    val breastShape: String = BreastShape.BALANCED.name,
    val projectionLevel: String = ProjectionLevel.MODERATE.name,
    val rootWidth: String = RootWidth.AVERAGE.name,
    val fullnessBalance: String = FullnessBalance.EVEN.name,
    val aiSummary: String = "",
    val recommendedStyles: List<String> = emptyList(),
    val fitDiagnosisNotes: List<String> = emptyList(),
    val cvQualitySummary: String = "",
    val userNotes: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun sizeForRegion(region: SizingRegion): String = when (region) {
        SizingRegion.US -> usSize
        SizingRegion.UK -> ukSize
        SizingRegion.EU -> euSize
        SizingRegion.FR -> frSize
        SizingRegion.AU -> auSize
        SizingRegion.JP -> jpSize
    }
}

@Keep
@IgnoreExtraProperties
data class BrandFitEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brandName: String = "",
    val styleName: String = "",
    val sizeTried: String = "",
    val bandFit: String = BandFitEval.PERFECT.name,
    val cupFit: String = CupFitEval.PERFECT.name,
    val comfortRating: Long = 5L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
