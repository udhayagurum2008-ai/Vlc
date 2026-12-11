package com.example.domain.player

enum class PlayerEngineType(val label: String) {
    HARDWARE("Hardware"),
    COMPATIBILITY("Compatibility"),
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    CROP("Crop"),
    SMART_FILL("Smart fill"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    RATIO_21_9("21:9"),
    CUSTOM("Custom"),
}

enum class LoopMode {
    OFF,
    ONE,
    ALL,
}

enum class RotationLockMode(val label: String) {
    AUTO("Auto"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait"),
}

enum class SleepTimerOption(val label: String, val durationMs: Long?) {
    OFF("Off", null),
    MIN_15("15 min", 15 * 60_000L),
    MIN_30("30 min", 30 * 60_000L),
    MIN_45("45 min", 45 * 60_000L),
    MIN_60("60 min", 60 * 60_000L),
    END_OF_VIDEO("End of video", -1L),
}

data class PlayerTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val codec: String,
    val channelCount: Int = 0,
    val isSelected: Boolean = false,
)

data class ChapterMarker(
    val title: String,
    val startTimeMs: Long,
)

data class PlaybackQueueItem(
    val uriString: String,
    val title: String,
    val mimeType: String = "",
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val isStream: Boolean = false,
    val isAudioOnly: Boolean = false,
    val folderPath: String = "",
    val fileName: String = "",
)
