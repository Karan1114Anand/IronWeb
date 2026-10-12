package app.ironweb.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Ironweb line icons: 24dp grid, 1.75dp stroke, round caps and joins, no fills (except the play
 * triangle, which reads better solid). Drawn in black; `Icon` tints them through its color filter.
 * Shapes lean on the forge: settings is a hex nut, badges are shields, warnings are chamfered.
 */
object IronIcons {
    val Check by lazy { line("check", "M5 12.5l4.5 4.5L19 7.5") }
    val Plus by lazy { line("plus", "M12 5v14M5 12h14") }
    val Calendar by lazy {
        line("calendar", "M4.5 7.5a2 2 0 0 1 2-2h11a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2h-11a2 2 0 0 1-2-2zM4.5 10.5h15M8.5 3.5v4M15.5 3.5v4")
    }
    val Clock by lazy { line("clock", "M12 3.5a8.5 8.5 0 1 0 0 17a8.5 8.5 0 1 0 0-17zM12 7.5V12l3 2") }
    val Link by lazy {
        line(
            "link",
            "M10.5 13.5a3.75 3.75 0 0 0 5.3 0l2.9-2.9a3.75 3.75 0 0 0-5.3-5.3l-1.2 1.2" +
                "M13.5 10.5a3.75 3.75 0 0 0-5.3 0l-2.9 2.9a3.75 3.75 0 0 0 5.3 5.3l1.2-1.2",
        )
    }
    val Play by lazy { line("play", "M8 5.5v13l10-6.5z", filled = true) }
    val External by lazy { line("external", "M13.5 4.5h6v6M19.5 4.5l-8.5 8.5M17.5 13.5v5a1 1 0 0 1-1 1h-11a1 1 0 0 1-1-1v-11a1 1 0 0 1 1-1h5") }
    val Flame by lazy {
        line(
            "flame",
            "M12 20.5c-3.4 0-6-2.5-6-5.9c0-3 2-4.8 3.4-6.8c.4 1.5 1.2 2.5 2.2 3c.2-2.6 1.2-5.2 3.4-7.3" +
                "c.4 3 3 5.1 3 9.6c0 4.4-2.6 7.4-6 7.4z",
        )
    }
    val Warning by lazy { line("warning", "M10.3 4.5h3.4L21 18v2H3v-2zM12 9.5v4.5M12 17h.01") }
    val Settings by lazy {
        line("settings", "M12 2.8l8 4.6v9.2l-8 4.6l-8-4.6V7.4zM12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z")
    }
    val Edit by lazy { line("edit", "M14.5 5.5l4 4L9 19H5v-4zM12.5 7.5l4 4") }
    val Copy by lazy { line("copy", "M9 9h10.5v11H9zM15 9V4.5H4.5v11H9") }
    val Trash by lazy {
        line("trash", "M4.5 6.5h15M9.5 6.5V4h5v2.5M6.5 6.5l1 13.5h9l1-13.5M10 10.5v6M14 10.5v6")
    }
    val Back by lazy { line("back", "M19 12H5.5M11 6l-6 6l6 6") }
    val ChevronLeft by lazy { line("chevron_left", "M14.5 6l-6 6l6 6") }
    val ChevronRight by lazy { line("chevron_right", "M9.5 6l6 6l-6 6") }
    val Close by lazy { line("close", "M6 6l12 12M18 6L6 18") }
    val Earlier by lazy { line("earlier", "M6 14.5l6-6l6 6M6 19.5h12") }

    // Navigation
    val Today by lazy {
        line("today", "M4.5 7.5a2 2 0 0 1 2-2h11a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2h-11a2 2 0 0 1-2-2zM8.5 3.5v4M15.5 3.5v4M9.5 12.5h5v4h-5z")
    }
    val Week by lazy { line("week", "M4 5.5v13M8 5.5v13M12 5.5v13M16 5.5v13M20 5.5v13") }
    val Month by lazy {
        line("month", "M4.5 4.5h15v15h-15zM4.5 9.5h15M4.5 14.5h15M9.5 4.5v15M14.5 4.5v15")
    }
    val Progress by lazy { line("progress", "M4 19.5h16M6.5 19.5v-5M11.5 19.5V10M16.5 19.5V5") }

    // Badges: one shield, four marks.
    private const val SHIELD = "M12 3l7 2.8v5.7c0 4.3-2.9 7.9-7 9.5c-4.1-1.6-7-5.2-7-9.5V5.8z"
    val BadgeFirstBlock by lazy { line("badge_first", "${SHIELD}M10.5 10l1.75-1.25V15.5") }
    val BadgeStreak by lazy {
        line(
            "badge_streak",
            "${SHIELD}M12 16.5c-1.5 0-2.5-1-2.5-2.3c0-1.3 1-2 1.6-3c.3.8.7 1.1 1.1 1.3c.2-1 .7-2 1.6-2.7" +
                "c.2 1.4 1.2 2.2 1.2 3.9c0 1.7-1.3 2.8-3 2.8z",
        )
    }
    val BadgeWeek by lazy { line("badge_week", "${SHIELD}M9 15.5v-3M12 15.5V9M15 15.5v-5") }
    val BadgeVideo by lazy { line("badge_video", "${SHIELD}M10.5 9.25v5.5l4.25-2.75z") }

    private fun line(name: String, path: String, filled: Boolean = false): ImageVector =
        ImageVector.Builder(
            name = "IronIcons.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = addPathNodes(path),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}
