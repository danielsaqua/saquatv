package com.saquatv.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saquatv.app.R

object C {
    val Bg = Color(0xFFF2F3F9)
    val Ink = Color(0xFF141826)
    val Ink2 = Color(0xFF2A3042)
    val Muted = Color(0xFF4A5168)
    val Muted2 = Color(0xFF5E667D)
    val Accent = Color(0xFF5B4BFF)
    val AccentSoft = Color(0x595B4BFF)
    val Live = Color(0xFFFF3B5C)
    val Success = Color(0xFF22B573)
    val Star = Color(0xFFE58A00)
    val Glass = Color(0x6BFFFFFF)       // ~42% branco
    val GlassStrong = Color(0xBFFFFFFF) // ~75% branco
    val GlassBorder = Color(0xCCFFFFFF)
    val Hairline = Color(0x1A141826)

    val Peach = Color(0xFFFFD6C2)
    val Lilac = Color(0xFFD4CCFF)
    val Sky = Color(0xFFBDE6FF)
    val Mint = Color(0xFFC2F0E2)
}

/** Gradientes dos ícones com brilho (um por seção). */
object Grad {
    val Home = listOf(Color(0xFF6FA0FF), Color(0xFF5B4BFF))
    val Search = listOf(Color(0xFF8A97B5), Color(0xFF4D5B78))
    val Live = listOf(Color(0xFFFF8A5B), Color(0xFFFF3D6E))
    val Movies = listOf(Color(0xFFA07BFF), Color(0xFF5B4BFF))
    val Series = listOf(Color(0xFF2DD4B0), Color(0xFF1592D8))
    val Fav = listOf(Color(0xFFFFD04D), Color(0xFFFF9A1F))
    val Settings = listOf(Color(0xFFB4BBCA), Color(0xFF6B7488))
    val Success = listOf(Color(0xFF4BDB9A), Color(0xFF159F62))

    private val palette = listOf(
        listOf(Color(0xFF5EC8FF), Color(0xFF2F7BFF)),
        listOf(Color(0xFFFFB84D), Color(0xFFFF6A2B)),
        listOf(Color(0xFFFF7A7A), Color(0xFFD6284B)),
        listOf(Color(0xFFB08CFF), Color(0xFF6B3DF5)),
        listOf(Color(0xFF5BE0A0), Color(0xFF13A36B)),
        listOf(Color(0xFFFF8FCB), Color(0xFFE0408F)),
        listOf(Color(0xFF6FE3E8), Color(0xFF1AA2B8)),
        listOf(Color(0xFFFFD04D), Color(0xFFE58A00)),
    )

    /** Arte de capa gerada a partir do título, para itens sem imagem. */
    private val posterPalette = listOf(
        listOf(Color(0xFF1B1446), Color(0xFF3A2A8C), Color(0xFFFF7A59)),
        listOf(Color(0xFFFF5E3A), Color(0xFFB3123B), Color(0xFF5A0F2A)),
        listOf(Color(0xFFBFE6FF), Color(0xFF5A8FD8), Color(0xFF243B6B)),
        listOf(Color(0xFF2A1F3D), Color(0xFF6B3D7A), Color(0xFFC2406A)),
        listOf(Color(0xFF00B3C7), Color(0xFF0B5D8C), Color(0xFF062C45)),
        listOf(Color(0xFFF7E7D2), Color(0xFFD89A6A), Color(0xFF7A3E1C)),
        listOf(Color(0xFF0F2A4A), Color(0xFF1E6E8C), Color(0xFF9AD8E8)),
        listOf(Color(0xFFB8F2C8), Color(0xFF2E8C5A), Color(0xFF123D28)),
    )

    fun forText(text: String): List<Color> = palette[(text.hashCode() and 0x7fffffff) % palette.size]
    fun posterFor(text: String): List<Color> = posterPalette[(text.hashCode() and 0x7fffffff) % posterPalette.size]
}

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold),
)

object T {
    val Display = TextStyle(fontFamily = Inter, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, letterSpacing = (-1).sp, color = C.Ink)
    val H1 = TextStyle(fontFamily = Inter, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, letterSpacing = (-0.5).sp, color = C.Ink)
    val H2 = TextStyle(fontFamily = Inter, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, letterSpacing = (-0.2).sp, color = C.Ink)
    val Title = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.Ink)
    val Body = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, color = C.Ink2)
    val Small = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, color = C.Muted)
    val Label = TextStyle(fontFamily = Inter, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 1.4.sp, color = C.Muted2)
    val Button = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.Ink)
}

@Composable
fun SaquaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = C.Accent, background = C.Bg, surface = C.Bg, onSurface = C.Ink),
    ) {
        CompositionLocalProvider(LocalTextStyle provides T.Body, content = content)
    }
}

/** Fundo claro com manchas suaves de cor, por trás dos painéis de vidro. */
fun Modifier.meshBackground(
    a: Color = C.Peach, b: Color = C.Lilac, c: Color = C.Sky,
): Modifier = drawBehind {
    drawRect(C.Bg)
    val w = size.width
    val h = size.height
    drawRect(Brush.radialGradient(listOf(a, Color.Transparent), center = Offset(w * 0.08f, h * 0.06f), radius = w * 0.45f))
    drawRect(Brush.radialGradient(listOf(b, Color.Transparent), center = Offset(w * 0.92f, h * 0.12f), radius = w * 0.48f))
    drawRect(Brush.radialGradient(listOf(c, Color.Transparent), center = Offset(w * 0.55f, h * 1.05f), radius = w * 0.55f))
}

/**
 * "Liquid glass": branco translúcido + borda clara + sombra suave. O desfoque real do que está atrás
 * é caro em TV box, então o efeito é simulado sobre o fundo colorido (fica igual e roda liso).
 */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(24.dp),
    fill: Color = C.Glass,
    elevation: Dp = 0.dp,
): Modifier {
    val base = if (elevation > 0.dp) shadow(elevation, shape, clip = false, ambientColor = Color(0x402E345C), spotColor = Color(0x402E345C)) else this
    return base.clip(shape).background(fill).border(1.dp, C.GlassBorder, shape)
}
