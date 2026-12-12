package com.ys.calendar.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * A small, hand drawn line-icon set.
 *
 * One UI icons are drawn on a 24dp grid with a ~1.8dp stroke and rounded joins.
 * Drawing them here keeps the app free of the 10,000-class material-icons
 * dependency (which was the single biggest cost in YS Calculator's cold start)
 * and lets every glyph share the same optical weight.
 */
object YsIcons {

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    private fun ImageVector.Builder.stroked(
        width: Float = 1.8f,
        block: PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    private fun ImageVector.Builder.solid(block: PathBuilder.() -> Unit) {
        path(fill = SolidColor(Color.Black), pathBuilder = block)
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, true, true, cx + r, cy)
        arcTo(r, r, 0f, true, true, cx - r, cy)
        close()
    }

    private fun PathBuilder.roundRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
        moveTo(x + r, y)
        lineTo(x + w - r, y)
        arcTo(r, r, 0f, false, true, x + w, y + r)
        lineTo(x + w, y + h - r)
        arcTo(r, r, 0f, false, true, x + w - r, y + h)
        lineTo(x + r, y + h)
        arcTo(r, r, 0f, false, true, x, y + h - r)
        lineTo(x, y + r)
        arcTo(r, r, 0f, false, true, x + r, y)
        close()
    }

    private fun PathBuilder.line(x1: Float, y1: Float, x2: Float, y2: Float) {
        moveTo(x1, y1); lineTo(x2, y2)
    }

    // ------------------------------------------------------------------ views
    val Month: ImageVector by lazy {
        icon("month") {
            stroked(1.7f) {
                roundRect(3.5f, 3.5f, 17f, 17f, 4.5f)
                line(3.5f, 9.2f, 20.5f, 9.2f)
                line(8f, 2.6f, 8f, 5.6f)
                line(16f, 2.6f, 16f, 5.6f)
                circle(8.4f, 13.2f, 1.15f)
                circle(12f, 13.2f, 1.15f)
                circle(15.6f, 13.2f, 1.15f)
                circle(8.4f, 16.9f, 1.15f)
                circle(12f, 16.9f, 1.15f)
            }
        }
    }

    val Week: ImageVector by lazy {
        icon("week") {
            stroked(1.7f) {
                roundRect(3.2f, 4.2f, 17.6f, 15.6f, 4f)
                line(9.1f, 4.6f, 9.1f, 19.4f)
                line(14.9f, 4.6f, 14.9f, 19.4f)
                line(3.4f, 9.4f, 20.6f, 9.4f)
            }
        }
    }

    val Day: ImageVector by lazy {
        icon("day") {
            stroked(1.7f) {
                roundRect(3.4f, 4.2f, 17.2f, 15.6f, 4f)
                line(3.6f, 9.2f, 20.4f, 9.2f)
                line(8.6f, 2.9f, 8.6f, 5.9f)
                line(15.4f, 2.9f, 15.4f, 5.9f)
                line(12f, 12f, 12f, 17.2f)
            }
        }
    }

    val Agenda: ImageVector by lazy {
        icon("agenda") {
            stroked(1.7f) {
                circle(4.4f, 6.6f, 1.1f)
                line(8.4f, 6.6f, 20.4f, 6.6f)
                circle(4.4f, 12f, 1.1f)
                line(8.4f, 12f, 20.4f, 12f)
                circle(4.4f, 17.4f, 1.1f)
                line(8.4f, 17.4f, 20.4f, 17.4f)
            }
        }
    }

    val Today: ImageVector by lazy {
        icon("today") {
            stroked(1.7f) {
                roundRect(3.5f, 3.5f, 17f, 17f, 4.5f)
                line(3.5f, 9.2f, 20.5f, 9.2f)
                line(8f, 2.6f, 8f, 5.6f)
                line(16f, 2.6f, 16f, 5.6f)
            }
            solid { circle(12f, 14.6f, 2.2f) }
        }
    }

    /** Calendar with an arrow: Etar's "Go to date". */
    val GoTo: ImageVector by lazy {
        icon("goto") {
            stroked(1.7f) {
                roundRect(3.2f, 4.2f, 15.2f, 16.2f, 4f)
                line(3.2f, 9.6f, 18.4f, 9.6f)
                line(7.1f, 2.9f, 7.1f, 6.1f)
                line(13.6f, 2.9f, 13.6f, 6.1f)
            }
            stroked(1.9f) {
                line(16.2f, 14.6f, 21.2f, 17.9f)
                line(21.2f, 17.9f, 16.2f, 21.2f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        icon("plus") {
            stroked(2.1f) {
                line(12f, 5f, 12f, 19f)
                line(5f, 12f, 19f, 12f)
            }
        }
    }

    val Minus: ImageVector by lazy {
        icon("minus") { stroked(2.1f) { line(5f, 12f, 19f, 12f) } }
    }

    val Search: ImageVector by lazy {
        icon("search") {
            stroked(1.9f) {
                circle(10.6f, 10.6f, 6.1f)
                line(15.2f, 15.2f, 20.2f, 20.2f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        icon("settings") {
            stroked(1.8f) {
                line(3.6f, 7.4f, 20.4f, 7.4f)
                line(3.6f, 16.6f, 20.4f, 16.6f)
                circle(9.2f, 7.4f, 2.5f)
                circle(15.2f, 16.6f, 2.5f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        icon("chevronLeft") { stroked(2.1f) { moveTo(14.6f, 4.8f); lineTo(8.2f, 12f); lineTo(14.6f, 19.2f) } }
    }

    val ChevronRight: ImageVector by lazy {
        icon("chevronRight") { stroked(2.1f) { moveTo(9.4f, 4.8f); lineTo(15.8f, 12f); lineTo(9.4f, 19.2f) } }
    }

    val ChevronDown: ImageVector by lazy {
        icon("chevronDown") { stroked(2.1f) { moveTo(5.2f, 9.2f); lineTo(12f, 15.8f); lineTo(18.8f, 9.2f) } }
    }

    val ChevronUp: ImageVector by lazy {
        icon("chevronUp") { stroked(2.1f) { moveTo(5.2f, 14.8f); lineTo(12f, 8.2f); lineTo(18.8f, 14.8f) } }
    }

    val Close: ImageVector by lazy {
        icon("close") { stroked(2f) { line(5.8f, 5.8f, 18.2f, 18.2f); line(18.2f, 5.8f, 5.8f, 18.2f) } }
    }

    val Check: ImageVector by lazy {
        icon("check") { stroked(2.2f) { moveTo(4.8f, 12.6f); lineTo(9.6f, 17.4f); lineTo(19.2f, 6.6f) } }
    }

    val MoreVert: ImageVector by lazy {
        icon("moreVert") {
            solid {
                circle(12f, 5.2f, 1.75f)
                circle(12f, 12f, 1.75f)
                circle(12f, 18.8f, 1.75f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        icon("repeat") {
            stroked(1.7f) {
                moveTo(6.2f, 7.4f)
                lineTo(16.4f, 7.4f)
                arcTo(3.2f, 3.2f, 0f, false, true, 19.6f, 10.6f)
                lineTo(19.6f, 12.2f)
                moveTo(17.8f, 16.6f)
                lineTo(7.6f, 16.6f)
                arcTo(3.2f, 3.2f, 0f, false, true, 4.4f, 13.4f)
                lineTo(4.4f, 11.8f)
                // arrow heads
                moveTo(8.6f, 4.6f); lineTo(6.1f, 7.4f); lineTo(8.6f, 10.2f)
                moveTo(15.4f, 13.8f); lineTo(17.9f, 16.6f); lineTo(15.4f, 19.4f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        icon("bell") {
            stroked(1.7f) {
                moveTo(6.2f, 16.4f)
                lineTo(6.2f, 10.8f)
                arcTo(5.8f, 5.8f, 0f, true, true, 17.8f, 10.8f)
                lineTo(17.8f, 16.4f)
                lineTo(19.4f, 18.2f)
                lineTo(4.6f, 18.2f)
                close()
                moveTo(10.1f, 20.6f)
                arcTo(2.2f, 2.2f, 0f, false, false, 13.9f, 20.6f)
            }
        }
    }

    val Clock: ImageVector by lazy {
        icon("clock") {
            stroked(1.7f) {
                circle(12f, 12f, 8.4f)
                moveTo(12f, 7.4f); lineTo(12f, 12.2f); lineTo(15.4f, 14.2f)
            }
        }
    }

    val Place: ImageVector by lazy {
        icon("place") {
            stroked(1.7f) {
                moveTo(12f, 21f)
                arcTo(7.6f, 7.6f, 0f, false, true, 4.4f, 13.4f)
                arcTo(7.6f, 7.6f, 0f, true, true, 19.6f, 13.4f)
                arcTo(7.6f, 7.6f, 0f, false, true, 12f, 21f)
                close()
                circle(12f, 10.4f, 2.5f)
            }
        }
    }

    val Person: ImageVector by lazy {
        icon("person") {
            stroked(1.7f) {
                circle(12f, 8.2f, 3.6f)
                moveTo(4.8f, 20.2f)
                arcTo(7.2f, 7.2f, 0f, false, true, 19.2f, 20.2f)
            }
        }
    }

    val Palette: ImageVector by lazy {
        icon("palette") {
            stroked(1.7f) {
                moveTo(12f, 3.6f)
                arcTo(8.4f, 8.4f, 0f, true, true, 8.4f, 19.9f)
                arcTo(2.1f, 2.1f, 0f, false, true, 8.9f, 15.8f)
                arcTo(2.1f, 2.1f, 0f, false, false, 7.4f, 12.2f)
                arcTo(2.1f, 2.1f, 0f, false, true, 7.4f, 8.1f)
                arcTo(6f, 6f, 0f, false, true, 12f, 3.6f)
                close()
                circle(9.2f, 8.6f, 1.15f)
                circle(13.2f, 6.9f, 1.15f)
                circle(16.4f, 10f, 1.15f)
            }
        }
    }

    val Sync: ImageVector by lazy {
        icon("sync") {
            stroked(1.8f) {
                moveTo(19.4f, 12f)
                arcTo(7.4f, 7.4f, 0f, false, true, 6.9f, 17.6f)
                moveTo(4.6f, 12f)
                arcTo(7.4f, 7.4f, 0f, false, true, 17.1f, 6.4f)
                moveTo(17.2f, 3.4f); lineTo(17.4f, 7.2f); lineTo(13.6f, 7.4f)
                moveTo(6.8f, 20.6f); lineTo(6.6f, 16.8f); lineTo(10.4f, 16.6f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        icon("trash") {
            stroked(1.7f) {
                line(3.8f, 6.6f, 20.2f, 6.6f)
                moveTo(6.4f, 6.8f); lineTo(7.4f, 19.6f)
                arcTo(1.8f, 1.8f, 0f, false, false, 9.2f, 21.2f)
                lineTo(14.8f, 21.2f)
                arcTo(1.8f, 1.8f, 0f, false, false, 16.6f, 19.6f)
                lineTo(17.6f, 6.8f)
                moveTo(9.6f, 6.4f); lineTo(9.6f, 4.6f); arcTo(1.6f, 1.6f, 0f, false, true, 11.2f, 3f)
                lineTo(12.8f, 3f); arcTo(1.6f, 1.6f, 0f, false, true, 14.4f, 4.6f); lineTo(14.4f, 6.4f)
                line(10.6f, 10.6f, 10.9f, 17.4f)
                line(13.4f, 10.6f, 13.1f, 17.4f)
            }
        }
    }

    val Pencil: ImageVector by lazy {
        icon("pencil") {
            stroked(1.7f) {
                moveTo(4.2f, 19.8f); lineTo(5.1f, 15.2f); lineTo(15.8f, 4.5f)
                arcTo(2.2f, 2.2f, 0f, false, true, 18.9f, 7.6f)
                lineTo(8.2f, 18.3f)
                close()
                line(13.6f, 6.7f, 16.7f, 9.8f)
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        icon("arrowBack") {
            stroked(2f) {
                line(20f, 12f, 4.6f, 12f)
                moveTo(11.2f, 5.4f); lineTo(4.4f, 12f); lineTo(11.2f, 18.6f)
            }
        }
    }

    val Globe: ImageVector by lazy {
        icon("globe") {
            stroked(1.7f) {
                circle(12f, 12f, 8.4f)
                moveTo(3.8f, 12f); lineTo(20.2f, 12f)
                moveTo(12f, 3.6f)
                arcTo(12f, 4.4f, 0f, false, true, 12f, 20.4f)
                arcTo(12f, 4.4f, 0f, false, true, 12f, 3.6f)
                close()
            }
        }
    }

    val Flag: ImageVector by lazy {
        icon("flag") {
            stroked(1.7f) {
                line(5.6f, 3.4f, 5.6f, 21f)
                moveTo(5.6f, 4.4f)
                lineTo(17.6f, 4.4f); lineTo(15.2f, 8.6f); lineTo(17.6f, 12.8f)
                lineTo(5.6f, 12.8f)
                close()
            }
        }
    }

    val Export: ImageVector by lazy {
        icon("export") {
            stroked(1.8f) {
                moveTo(12f, 15.4f); lineTo(12f, 3.6f)
                moveTo(8.2f, 7.4f); lineTo(12f, 3.5f); lineTo(15.8f, 7.4f)
                moveTo(4.6f, 13.4f); lineTo(4.6f, 19.2f)
                arcTo(1.8f, 1.8f, 0f, false, false, 6.4f, 21f)
                lineTo(17.6f, 21f)
                arcTo(1.8f, 1.8f, 0f, false, false, 19.4f, 19.2f)
                lineTo(19.4f, 13.4f)
            }
        }
    }

    val Info: ImageVector by lazy {
        icon("info") {
            stroked(1.7f) { circle(12f, 12f, 8.4f) }
            solid {
                circle(12f, 7.9f, 1.25f)
                moveTo(10.9f, 11f); lineTo(13.1f, 11f); lineTo(13.1f, 16.8f); lineTo(10.9f, 16.8f); close()
            }
        }
    }

    val Sun: ImageVector by lazy {
        icon("sun") {
            stroked(1.7f) {
                circle(12f, 12f, 4.4f)
                line(12f, 2.4f, 12f, 4.6f)
                line(12f, 19.4f, 12f, 21.6f)
                line(2.4f, 12f, 4.6f, 12f)
                line(19.4f, 12f, 21.6f, 12f)
                line(5.2f, 5.2f, 6.8f, 6.8f)
                line(17.2f, 17.2f, 18.8f, 18.8f)
                line(18.8f, 5.2f, 17.2f, 6.8f)
                line(6.8f, 17.2f, 5.2f, 18.8f)
            }
        }
    }

    val Moon: ImageVector by lazy {
        icon("moon") {
            stroked(1.7f) {
                moveTo(20f, 14.6f)
                arcTo(8.6f, 8.6f, 0f, false, true, 9.4f, 4f)
                arcTo(8.6f, 8.6f, 0f, true, false, 20f, 14.6f)
                close()
            }
        }
    }

    val Auto: ImageVector by lazy {
        icon("auto") {
            stroked(1.7f) {
                roundRect(2.8f, 4.4f, 18.4f, 13.4f, 2.8f)
                line(8.4f, 21f, 15.6f, 21f)
                line(12f, 18f, 12f, 21f)
            }
            solid { circle(12f, 11.1f, 2.6f) }
        }
    }

    val CalendarEvent: ImageVector by lazy {
        icon("calendarEvent") {
            stroked(1.7f) {
                roundRect(3.5f, 4.4f, 17f, 16f, 4.2f)
                line(3.6f, 9.4f, 20.4f, 9.4f)
                line(8f, 3f, 8f, 6f)
                line(16f, 3f, 16f, 6f)
            }
            solid { circle(12f, 14.8f, 2.1f) }
        }
    }

    val Share: ImageVector by lazy {
        icon("share") {
            stroked(1.7f) {
                circle(17.4f, 5.8f, 2.6f)
                circle(6.6f, 12f, 2.6f)
                circle(17.4f, 18.2f, 2.6f)
                line(9f, 10.7f, 15f, 7.1f)
                line(9f, 13.3f, 15f, 16.9f)
            }
        }
    }

    /** Padlock: the per-event privacy level. */
    val Lock: ImageVector by lazy {
        icon("lock") {
            stroked(1.7f) {
                roundRect(4.6f, 10.6f, 14.8f, 10.2f, 3f)
                moveTo(8.2f, 10.6f)
                lineTo(8.2f, 7.6f)
                arcTo(3.8f, 3.8f, 0f, false, true, 15.8f, 7.6f)
                lineTo(15.8f, 10.6f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        icon("copy") {
            stroked(1.7f) {
                roundRect(8.4f, 8.4f, 12f, 12f, 3f)
                moveTo(5.4f, 15.6f); lineTo(5.4f, 5.4f)
                arcTo(2.4f, 2.4f, 0f, false, true, 7.8f, 3f)
                lineTo(15.6f, 3f)
            }
        }
    }
}
