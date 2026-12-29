package com.smartcal.app

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Exact inline SVG line icons from SmartCalender web (viewBox 0 0 24 24),
 * optimized with [Modifier.drawWithCache] so SVG paths and [Stroke] are parsed
 * and scaled only when icon or size changes (zero allocations during draw frames).
 */
enum class WebIcon {
    CALENDAR, CALENDAR_DOT, SEARCH, REPEAT, CAKE, TIMER, PALETTE, SETTINGS,
    CHEV_DOWN, CHEV_RIGHT, CHEV_LEFT, CYCLE_CAL, UNDO, COINS, SPARKLE, NOTE, X, PLUS,
    TRASH, EDIT, COPY, SHARE, REFRESH, GLOBE, BELL, CLOCK, CHECK, EXPAND, DOWNLOAD,
    LOCK, STAR, SWAP, TARGET, PIN, VOLUME
}

private fun paths(icon: WebIcon): List<String> = when (icon) {
    WebIcon.CALENDAR -> listOf(
        "M3 7a3 3 0 0 1 3-3h12a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3z",
        "M16 2v4", "M8 2v4", "M3 10h18"
    )
    WebIcon.CALENDAR_DOT -> paths(WebIcon.CALENDAR)
    WebIcon.SEARCH -> listOf("M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14z", "M21 21l-4.35-4.35")
    WebIcon.REPEAT -> listOf(
        "M17 1l4 4-4 4", "M3 11V9a4 4 0 0 1 4-4h14",
        "M7 23l-4-4 4-4", "M21 13v2a4 4 0 0 1-4 4H3"
    )
    WebIcon.CAKE -> listOf(
        "M20 21v-8a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v8",
        "M4 16s.5-1 2-1 2.5 2 4 2 2.5-2 4-2 2.5 2 4 2 2-1 2-1", "M12 7v4",
        "M12 2.5a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3z"
    )
    WebIcon.TIMER -> listOf("M12 5a8 8 0 1 0 0 16 8 8 0 0 0 0-16z", "M12 9v4l2.5 1.5", "M9 2h6")
    WebIcon.PALETTE -> listOf(
        "M12 2a10 10 0 0 0 0 20 2.5 2.5 0 0 0 2.5-2.5c0-.6-.2-1.2-.6-1.6-.4-.4-.6-1-.6-1.6a2.5 2.5 0 0 1 2.5-2.5H16a6 6 0 0 0 6-6c0-5.5-4.5-9.8-10-9.8z"
    )
    WebIcon.SETTINGS -> listOf(
        "M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z",
        "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"
    )
    WebIcon.CHEV_DOWN -> listOf("M6 9l6 6 6-6")
    WebIcon.CHEV_RIGHT -> listOf("M9 18l6-6-6-6")
    WebIcon.CHEV_LEFT -> listOf("M15 18l-6-6 6-6")
    WebIcon.CYCLE_CAL -> paths(WebIcon.CALENDAR) + listOf("M8 14h8", "M12 12v6")
    WebIcon.UNDO -> listOf("M9 14L4 9l5-5", "M20 20v-7a4 4 0 0 0-4-4H4")
    WebIcon.COINS -> listOf(
        "M9 3a6 6 0 1 0 0 12 6 6 0 0 0 0-12z", "M15 9a6 6 0 1 1-6 6",
        "M9 7v4", "M7.5 9h3"
    )
    WebIcon.SPARKLE -> listOf(
        "M12 3l1.9 5.8a2 2 0 0 0 1.3 1.3L21 12l-5.8 1.9a2 2 0 0 0-1.3 1.3L12 21l-1.9-5.8a2 2 0 0 0-1.3-1.3L3 12l5.8-1.9a2 2 0 0 0 1.3-1.3L12 3z"
    )
    WebIcon.NOTE -> listOf(
        "M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z",
        "M14 2v6h6", "M8 13h8", "M8 17h5"
    )
    WebIcon.X -> listOf("M18 6L6 18", "M6 6l12 12")
    WebIcon.PLUS -> listOf("M12 5v14", "M5 12h14")
    WebIcon.TRASH -> listOf(
        "M3 6h18", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
        "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"
    )
    WebIcon.EDIT -> listOf("M17 3a2.85 2.83 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z")
    WebIcon.COPY -> listOf("M8 8h12v12H8z", "M4 4h12v12")
    WebIcon.SHARE -> listOf(
        "M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8",
        "M16 6l-4-4-4 4", "M12 2v13"
    )
    WebIcon.REFRESH -> listOf(
        "M23 4v6h-6", "M1 20v-6h6",
        "M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"
    )
    WebIcon.GLOBE -> listOf(
        "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20z", "M2 12h20",
        "M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"
    )
    WebIcon.BELL -> listOf(
        "M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9",
        "M13.73 21a2 2 0 0 1-3.46 0"
    )
    WebIcon.CLOCK -> listOf("M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20z", "M12 6v6l4 2")
    WebIcon.CHECK -> listOf("M20 6L9 17l-5-5")
    WebIcon.EXPAND -> listOf(
        "M8 3H5a2 2 0 0 0-2 2v3", "M16 3h3a2 2 0 0 1 2 2v3",
        "M8 21H5a2 2 0 0 1-2-2v-3", "M16 21h3a2 2 0 0 0 2-2v-3"
    )
    WebIcon.DOWNLOAD -> listOf(
        "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
        "M7 10l5 5 5-5", "M12 15V3"
    )
    WebIcon.LOCK -> listOf(
        "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z",
        "M7 11V7a5 5 0 0 1 10 0v4"
    )
    WebIcon.STAR -> listOf("M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z")
    WebIcon.SWAP -> listOf("M7 16V4", "M3 8l4-4 4 4", "M17 8v12", "M21 16l-4 4-4-4")
    WebIcon.TARGET -> listOf("M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20z", "M12 6a6 6 0 1 0 0 12 6 6 0 0 0 0-12z", "M12 10a2 2 0 1 0 0 4 2 2 0 0 0 0-4z")
    WebIcon.PIN -> listOf("M12 17v5", "M9 3h6l1 7 3 3v2H5v-2l3-3 1-7z")
    WebIcon.VOLUME -> listOf("M11 5L6 9H2v6h4l5 4V5z", "M15.54 8.46a5 5 0 0 1 0 7.07", "M19.07 4.93a10 10 0 0 1 0 14.14")
}

@Composable
fun WebSvgIcon(icon: WebIcon, tint: Color, size: Dp = 15.dp, modifier: Modifier = Modifier) {
    Spacer(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val scale = this.size.minDimension / 24f
                val stroke = Stroke(width = 2f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val matrix = Matrix().apply { scale(scale, scale) }
                val cachedPaths: List<Path> = paths(icon).map { d ->
                    PathParser().parsePathString(d).toPath().apply { transform(matrix) }
                }
                onDrawBehind {
                    for (i in cachedPaths.indices) {
                        drawPath(cachedPaths[i], tint, style = stroke)
                    }
                    when (icon) {
                        WebIcon.CALENDAR_DOT -> drawCircle(
                            tint,
                            radius = 1.5f * scale,
                            center = Offset(12f * scale, 15f * scale)
                        )
                        WebIcon.PALETTE -> {
                            drawCircle(tint, radius = 1f * scale, center = Offset(7.5f * scale, 10.5f * scale))
                            drawCircle(tint, radius = 1f * scale, center = Offset(12f * scale, 7.5f * scale))
                            drawCircle(tint, radius = 1f * scale, center = Offset(16.5f * scale, 10.5f * scale))
                        }
                        WebIcon.CALENDAR -> drawRoundRect(
                            tint,
                            topLeft = Offset(8f * scale, 14f * scale),
                            size = Size(3f * scale, 3f * scale),
                            cornerRadius = CornerRadius(0.5f * scale)
                        )
                        else -> {}
                    }
                }
            }
    )
}
