package com.saquatv.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Grad
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T

/**
 * Lembra o último item que teve foco, para devolver o foco a ele quando o player fecha.
 * (Substitui o focusRestorer do Compose, que fechava o app ao trocar de tela pelo menu.)
 */
object FocusMemory {
    var last: FocusRequester? = null
}

/** Aperto longo no OK do controle remoto (usado para favoritar). */
fun Modifier.onLongPressOk(onLong: (() -> Unit)?): Modifier = if (onLong == null) this else composed {
    var fired by remember { mutableStateOf(false) }
    onPreviewKeyEvent { ev ->
        val ok = ev.key == Key.DirectionCenter || ev.key == Key.Enter || ev.key == Key.NumPadEnter
        if (!ok) return@onPreviewKeyEvent false
        when (ev.type) {
            KeyEventType.KeyDown -> {
                val repeat = ev.nativeKeyEvent.repeatCount
                when {
                    repeat == 1 -> { fired = true; onLong(); true }
                    repeat > 1 -> true
                    else -> false
                }
            }
            KeyEventType.KeyUp -> if (fired) { fired = false; true } else false
            else -> false
        }
    }
}

/**
 * Base de tudo que recebe foco do controle: cresce um pouco, ganha contorno violeta e brilho.
 * Também funciona com toque/mouse.
 */
@Composable
fun Focusable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    onLongClick: (() -> Unit)? = null,
    focusedScale: Float = 1.04f,
    ring: Boolean = true,
    background: Color = Color.Transparent,
    focusedBackground: Color = background,
    onFocus: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val ownRequester = remember { FocusRequester() }
    val requester = focusRequester ?: ownRequester
    val scale by animateFloatAsState(if (focused) focusedScale else 1f, tween(140), label = "scale")
    LaunchedEffect(focused) {
        if (focused) { FocusMemory.last = requester; onFocus?.invoke() }
        onFocusChange?.invoke(focused)
    }
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(if (focused && ring) Modifier.shadow(14.dp, shape, clip = false, ambientColor = C.Accent, spotColor = C.Accent) else Modifier)
            .clip(shape)
            .background(if (focused) focusedBackground else background)
            .then(if (focused && ring) Modifier.border(3.dp, C.Accent, shape) else Modifier)
            .focusRequester(requester)
            .onLongPressOk(onLongClick)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) { content(focused) }
}

/**
 * Texto que, quando o item está em foco e o nome não cabe, rola devagar para mostrar tudo.
 * Fora de foco mostra até [maxLines] linhas com reticências.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FitText(text: String, focused: Boolean, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = 1) {
    if (focused) {
        Text(
            text, style = style, maxLines = 1, softWrap = false,
            modifier = modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 700, velocity = 45.dp),
        )
    } else {
        Text(text, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = modifier)
    }
}

private val CATEGORY_PREFIX = Regex("""^\s*(canais|canal|filmes|filme|s[ée]ries|serie|vod|movies|series|tv)\s*[|:•\-–]+\s*""", RegexOption.IGNORE_CASE)

/** "CANAIS | GLOBO REGIONAIS" → "Globo Regionais": tira o prefixo repetido e as letras todas maiúsculas. */
fun cleanCategory(name: String): String {
    var n = CATEGORY_PREFIX.replace(name, "").trim().ifEmpty { name.trim() }
    if (n.length > 3 && n == n.uppercase() && n.any { it.isLetter() }) {
        n = n.lowercase().split(' ').joinToString(" ") { w ->
            if (w.length <= 2 && w !in setOf("tv", "hd", "sd")) w else w.replaceFirstChar { it.uppercase() }
        }.replace(Regex("""\b(Tv|Hd|Sd|Fhd|Uhd|4k|Ppv|Bbb|Ufc|Nfl|Nba)\b""")) { it.value.uppercase() }
    }
    return n
}

/** Ícone colorido com brilho (o "ícone com imagem" do design). */
@Composable
fun AppIcon(icon: ImageVector, colors: List<Color>, size: Dp = 22.dp, iconSize: Dp = size * 0.52f, corner: Dp = size * 0.3f) {
    val shape = RoundedCornerShape(corner)
    Box(
        Modifier
            .size(size)
            .shadow(5.dp, shape, ambientColor = Color(0x552828A0), spotColor = Color(0x552828A0))
            .clip(shape)
            .background(Brush.linearGradient(colors))
            .drawBehind {
                // reflexo de vidro na metade de cima
                drawRect(Brush.verticalGradient(listOf(Color(0x59FFFFFF), Color.Transparent), endY = this.size.height * 0.55f))
            },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(iconSize)) }
}

/** Logo do canal: imagem da lista ou um selo colorido com as iniciais. */
@Composable
fun ChannelLogo(url: String, name: String, width: Dp = 34.dp, height: Dp = 28.dp) {
    val shape = RoundedCornerShape(9.dp)
    if (url.isBlank()) {
        InitialsBadge(name, width, height, shape)
        return
    }
    val ctx = LocalContext.current
    SubcomposeAsyncImage(
        model = remember(url) { ImageRequest.Builder(ctx).data(url).size(160, 120).crossfade(true).build() },
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.size(width, height).clip(shape).background(Color.White).padding(3.dp),
        loading = { InitialsBadge(name, width, height, shape) },
        error = { InitialsBadge(name, width, height, shape) },
    )
}

@Composable
private fun InitialsBadge(name: String, width: Dp, height: Dp, shape: Shape) {
    val initials = remember(name) {
        name.split(' ', '-', '_').filter { it.isNotBlank() && it[0].isLetterOrDigit() }
            .take(2).joinToString("") { it.take(1).uppercase() }.ifEmpty { "TV" }
    }
    Box(
        Modifier.size(width, height).clip(shape).background(Brush.linearGradient(Grad.forText(name)))
            .drawBehind { drawRect(Brush.verticalGradient(listOf(Color(0x4DFFFFFF), Color.Transparent), endY = this.size.height * 0.6f)) },
        contentAlignment = Alignment.Center,
    ) { Text(initials, style = T.Title.copy(color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)) }
}

/** Capa (filme/série). Sem imagem, desenha uma arte colorida com o título. */
@Composable
fun PosterArt(url: String, title: String, modifier: Modifier = Modifier, showTitleOverImage: Boolean = false) {
    val ctx = LocalContext.current
    Box(modifier) {
        if (url.isBlank()) {
            GeneratedArt(title, Modifier.fillMaxSize())
        } else {
            SubcomposeAsyncImage(
                model = remember(url) { ImageRequest.Builder(ctx).data(url).size(300, 450).crossfade(true).build() },
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { GeneratedArt(title, Modifier.fillMaxSize()) },
                error = { GeneratedArt(title, Modifier.fillMaxSize()) },
            )
            if (showTitleOverImage) TitleScrim(title)
        }
    }
}

@Composable
private fun BoxScope.TitleScrim(title: String) {
    Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.45f)
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x8C000000))))
    )
    Text(
        title, maxLines = 3, overflow = TextOverflow.Ellipsis,
        style = T.Title.copy(color = Color.White, fontWeight = FontWeight.ExtraBold, lineHeight = 15.sp),
        modifier = Modifier.align(Alignment.BottomStart).padding(9.dp),
    )
}

@Composable
fun GeneratedArt(title: String, modifier: Modifier) {
    val colors = remember(title) { Grad.posterFor(title) }
    val orbX = remember(title) { ((title.length * 37) % 50) / 100f + 0.25f }
    Box(
        modifier
            .background(Brush.linearGradient(colors, start = Offset.Zero, end = Offset.Infinite))
            .drawBehind {
                val r = size.width * 0.42f
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFFFFF3E0), Color(0xCCFFC07A), Color.Transparent), center = Offset(size.width * orbX, size.height * 0.3f), radius = r * 1.3f),
                    radius = r, center = Offset(size.width * orbX, size.height * 0.3f),
                )
            }
    ) { TitleScrim(title) }
}

/** Painel de vidro simples. */
@Composable
fun GlassPanel(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(24.dp), fill: Color = C.Glass, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.clip(shape).background(fill).border(1.dp, C.GlassBorder, shape), content = content)
}

/** Pílula de filtro. Selecionada fica escura; com foco ganha o contorno violeta. */
@Composable
fun Chip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    dropdown: Boolean = false,
    onFocus: (() -> Unit)? = null,
) {
    Focusable(
        onClick = onClick, modifier = modifier.height(32.dp), shape = RoundedCornerShape(11.dp),
        background = if (selected) C.Ink else C.GlassStrong, onFocus = onFocus,
    ) { _ ->
        Row(Modifier.fillMaxHeight().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (label != null) Text(label, style = T.Small.copy(color = if (selected) Color(0xFFC9CEDB) else C.Muted2, fontWeight = FontWeight.SemiBold))
            Text(text, style = T.Title.copy(fontSize = 12.5.sp, color = if (selected) Color.White else C.Ink))
            if (dropdown) Icon(Ic.ChevronDown, null, tint = if (selected) Color.White else C.Ink, modifier = Modifier.size(10.dp))
        }
    }
}

/** Botão principal (violeta) ou secundário (vidro). */
@Composable
fun SaquaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    focusRequester: FocusRequester? = null,
    iconTint: Color? = null,
) {
    Focusable(
        onClick = onClick, modifier = modifier.height(40.dp), shape = RoundedCornerShape(13.dp),
        background = if (primary) C.Accent else C.GlassStrong, focusRequester = focusRequester, focusedScale = 1.05f,
    ) { _ ->
        Row(Modifier.fillMaxHeight().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) Icon(icon, null, tint = iconTint ?: if (primary) Color.White else C.Ink, modifier = Modifier.size(15.dp))
            Text(text, style = T.Button.copy(color = if (primary) Color.White else C.Ink))
        }
    }
}

/**
 * Campo de busca pensado para controle remoto: navegar por cima dele não abre o teclado;
 * só ao apertar OK ele entra em modo de edição.
 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    var editing by remember { mutableStateOf(false) }
    val fr = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current
    LaunchedEffect(editing) {
        if (editing) {
            try { fr.requestFocus() } catch (_: Exception) { }
            kb?.show()
        }
    }
    Focusable(
        onClick = { editing = true }, modifier = modifier.height(40.dp), shape = RoundedCornerShape(13.dp),
        background = Color(0xD9FFFFFF), focusedScale = 1.02f, ring = true,
    ) { _ ->
        Row(Modifier.fillMaxHeight().padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Ic.Search, null, tint = C.Accent, modifier = Modifier.size(16.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = T.Body.fontFamily, fontSize = 13.sp, color = C.Ink, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(C.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { kb?.hide(); editing = false }, onDone = { kb?.hide(); editing = false }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(fr)
                        .focusProperties { canFocus = editing }
                        .onFocusChanged { if (!it.isFocused && editing) editing = false },
                )
                if (value.isEmpty()) Text(placeholder, style = T.Body.copy(color = C.Muted2), maxLines = 1)
            }
            if (trailing != null) Text(trailing, style = T.Small.copy(fontWeight = FontWeight.Bold))
        }
    }
}

/** Botão liga/desliga visual (o foco fica na linha que o contém). */
@Composable
fun Toggle(on: Boolean) {
    val x by animateFloatAsState(if (on) 1f else 0f, tween(160), label = "toggle")
    Box(
        Modifier.size(40.dp, 22.dp).clip(CircleShape).background(if (on) C.Success else Color(0xFFC3C8D4))
    ) {
        Box(
            Modifier.padding(2.dp).offset(x = 18.dp * x).size(18.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(Color.White)
        )
    }
}

@Composable
fun CheckMark(on: Boolean) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier.size(22.dp).clip(shape)
            .background(if (on) C.Accent else Color.White)
            .border(2.dp, if (on) C.Accent else Color(0xFFB8BDCB), shape),
        contentAlignment = Alignment.Center,
    ) { if (on) Icon(Ic.Check, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
}

/** Barra fina de progresso (quanto já foi assistido). */
@Composable
fun ProgressLine(progress: Float, modifier: Modifier = Modifier, color: Color = C.Accent, track: Color = Color(0x33141826)) {
    Box(modifier.height(3.dp).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(color))
    }
}

@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(7.dp)).background(C.Live).padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White))
        Text("AO VIVO", style = T.Label.copy(color = Color.White, fontSize = 9.sp, letterSpacing = 1.sp))
    }
}

@Composable
fun KeyHint(key: String, text: String) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xB3FFFFFF)).padding(horizontal = 9.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(key, style = T.Small.copy(color = C.Ink, fontWeight = FontWeight.ExtraBold))
        Text(text, style = T.Small)
    }
}

@Composable
fun Logo(fontSize: Int = 18) {
    Row {
        Text("saqua", style = T.H1.copy(fontSize = fontSize.sp))
        Text("TV", style = T.H1.copy(fontSize = fontSize.sp, color = C.Accent))
    }
}

@Composable
fun HSpace(w: Dp) = Spacer(Modifier.width(w))

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    GlassPanel(modifier.fillMaxWidth().height(64.dp), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Ic.Clock, null, tint = C.Muted, modifier = Modifier.size(15.dp))
            Text(text, style = T.Body.copy(color = C.Muted))
        }
    }
}
