package com.mxoffline.player.core.model

enum class MediaType {
    MOVIE,
    EPISODE,
    OTHER,
}

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
}

enum class OrientationMode(val label: String) {
    AUTO("Auto"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait"),
}

enum class SubtitleFormat {
    SRT,
    VTT,
}

enum class SubtitleSource {
    LOCAL,
    WEBSITE,
}

enum class MovieSortOrder(val label: String) {
    RECENTLY_ADDED("Recently Added"),
    TITLE_ASC("Title A–Z"),
    DURATION_DESC("Longest"),
}
