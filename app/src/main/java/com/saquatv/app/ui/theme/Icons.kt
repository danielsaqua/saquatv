package com.saquatv.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ícones de traço (mesmos desenhos do design), sem depender de bibliotecas de ícones. */
object Ic {
    private fun stroke(name: String, d: String, width: Float = 2.2f): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = addPathNodes(d),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ).build()

    private fun filled(name: String, d: String): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(pathData = addPathNodes(d), fill = SolidColor(Color.White)).build()

    val Home = stroke("home", "M3 11L12 3l9 8v10h-6v-6H9v6H3z")
    val Search = stroke("search", "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14zM20 20l-4-4")
    val Live = stroke("live", "M3 7h18v13H3zM8 2l4 4l4-4")
    val Movies = stroke("movies", "M3 3h18v18H3zM7 3v18M17 3v18M3 8h4M3 16h4M17 8h4M17 16h4")
    val Series = stroke("series", "M2 4h20v13H2zM8 21h8M12 17v4")
    val Star = stroke("star", "M12 3l2.8 5.7l6.2 0.9l-4.5 4.4l1 6.2L12 17.3L6.5 20.2l1-6.2L3 9.6l6.2-0.9z")
    val StarFilled = filled("starF", "M12 3l2.8 5.7l6.2 0.9l-4.5 4.4l1 6.2L12 17.3L6.5 20.2l1-6.2L3 9.6l6.2-0.9z")
    val Settings = stroke("settings", "M4 6h9M17 6h3M4 12h3M11 12h9M4 18h11M19 18h1M15 4v4M9 10v4M17 16v4")
    val Eye = stroke("eye", "M2 12s4-7 10-7s10 7 10 7s-4 7-10 7S2 12 2 12zM12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z")
    val EyeOff = stroke("eyeOff", "M3 3l18 18M10.6 5.1A10 10 0 0 1 12 5c6 0 10 7 10 7a17 17 0 0 1-3.2 4M6.6 6.6C3.9 8.4 2 12 2 12s4 7 10 7a10 10 0 0 0 5.4-1.6M9.9 9.9a3 3 0 0 0 4.2 4.2")
    val Back = stroke("back", "M15 18l-6-6l6-6", 2.4f)
    val Plus = stroke("plus", "M12 5v14M5 12h14")
    val Check = stroke("check", "M5 12l5 5L20 7", 3f)
    val Refresh = stroke("refresh", "M21 12a9 9 0 1 1-3-6.7L21 8M21 3v5h-5")
    val Clock = stroke("clock", "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18zM12 7v5l3 2", 2f)
    val ChevronDown = stroke("chevDown", "M6 9l6 6l6-6", 3f)
    val Lock = stroke("lock", "M6 11h12v10H6zM8 11V7a4 4 0 0 1 8 0v4")
    val Phone = stroke("phone", "M8 2h8a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2zM11 18h2")
    val Link = stroke("link", "M10 14a5 5 0 0 0 7 0l3-3a5 5 0 0 0-7-7l-1 1M14 10a5 5 0 0 0-7 0l-3 3a5 5 0 0 0 7 7l1-1")
    val ListIc = stroke("list", "M8 6h13M8 12h13M8 18h13M3 6h1M3 12h1M3 18h1")
    val Audio = stroke("audio", "M11 5L6 9H2v6h4l5 4zM15.5 8.5a5 5 0 0 1 0 7M19 5a10 10 0 0 1 0 14")
    val Subtitles = stroke("cc", "M3 5h18v14H3zM7 15h4M13 15h4M7 11h10")
    val Trash = stroke("trash", "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13")
    val File = stroke("file", "M14 3H6v18h12V7zM14 3v4h4")
    val Play = filled("play", "M7 4v16l13-8z")
    val Pause = filled("pause", "M7 5h3.5v14H7zM13.5 5H17v14h-3.5z")
}
