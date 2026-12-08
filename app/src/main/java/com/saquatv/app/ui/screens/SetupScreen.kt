package com.saquatv.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saquatv.app.AppViewModel
import com.saquatv.app.data.PhoneInputServer
import com.saquatv.app.ui.components.AppIcon
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.Logo
import com.saquatv.app.ui.components.SaquaButton
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Grad
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.Inter
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass
import com.saquatv.app.ui.theme.meshBackground
import java.text.NumberFormat
import java.util.Locale

@Composable
fun SetupScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }
    val urlFocus = remember { FocusRequester() }

    DisposableEffect(Unit) {
        vm.startPhoneServer()
        onDispose { vm.stopPhoneServer() }
    }
    LaunchedEffect(Unit) { runCatching { urlFocus.requestFocus() } }
    BackHandler(enabled = vm.canCancelSetup) { vm.cancelSetup() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            vm.formUrl = uri.toString()
            if (vm.formName.isBlank() || vm.formName == "Minha lista") vm.formName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Minha lista"
        }
    }

    Box(Modifier.fillMaxSize().meshBackground(), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.width(450.dp).glass(RoundedCornerShape(28.dp), fill = Color(0x8CFFFFFF), elevation = 18.dp).padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppIcon(Ic.Play, listOf(Color(0xFF8B6CFF), C.Accent), size = 32.dp)
                    Logo(18)
                }
                Text("Adicione sua lista", style = T.Display.copy(fontSize = 28.sp))
                Text(
                    "Cole o link da sua lista M3U. Ela é baixada uma vez e fica salva na TV — só muda se você quiser trocar.",
                    style = T.Body,
                )
                InputField("Nome da lista", vm.formName, { vm.formName = it }, "Minha lista", Ic.ListIc)
                InputField("Link M3U (URL)", vm.formUrl, { vm.formUrl = it; error = null }, "http://servidor.com/get.php?…", Ic.Link, KeyboardType.Uri, urlFocus)
                InputField("Guia de programação EPG (opcional)", vm.formEpg, { vm.formEpg = it }, "Detectado automaticamente se a lista tiver", Ic.Clock, KeyboardType.Uri)
                if (error != null) Text(error!!, style = T.Small.copy(color = C.Live, fontWeight = FontWeight.Bold))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                    SaquaButton("Carregar lista", {
                        if (vm.formUrl.isBlank()) error = "Cole o link da lista ou escolha um arquivo."
                        else vm.submitPlaylist()
                    }, primary = true)
                    SaquaButton("Abrir arquivo .m3u", {
                        try { picker.launch(arrayOf("*/*")) } catch (_: ActivityNotFoundException) {
                            error = "Esta TV não tem seletor de arquivos. Use o link ou o celular."
                        }
                    }, icon = Ic.File)
                    if (vm.canCancelSetup) SaquaButton("Cancelar", { vm.cancelSetup() })
                }
            }
            PhonePanel(vm.phoneAddress)
        }
        Text(
            "versão ${com.saquatv.app.BuildConfig.VERSION_NAME}", style = T.Small,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun PhonePanel(address: String?) {
    Column(
        Modifier.width(260.dp).glass(RoundedCornerShape(28.dp), elevation = 12.dp).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppIcon(Ic.Phone, Grad.Series, size = 36.dp)
        Text("Digite pelo celular", style = T.H2, textAlign = TextAlign.Center)
        Box(
            Modifier.size(150.dp).shadow(10.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(Color.White).padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (address != null) {
                val bmp = remember(address) { PhoneInputServer.qrBitmap("http://$address", 400).asImageBitmap() }
                Image(bmp, contentDescription = "QR code para abrir a página no celular", modifier = Modifier.fillMaxSize())
            } else CircularProgressIndicator(color = C.Accent, modifier = Modifier.size(28.dp))
        }
        Text("Escaneie e cole o link no celular. Ele aparece aqui na hora.", style = T.Body, textAlign = TextAlign.Center)
        if (address != null) Text("ou acesse $address", style = T.Small.copy(color = C.Ink, fontWeight = FontWeight.Bold))
        else Text("Conecte a TV ao Wi-Fi para usar o celular.", style = T.Small, textAlign = TextAlign.Center)
    }
}

/** Campo de texto que só abre o teclado ao apertar OK (navegar por cima não abre). */
@Composable
fun InputField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    focusRequester: FocusRequester? = null,
) {
    var editing by remember { mutableStateOf(false) }
    val fr = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current
    LaunchedEffect(editing) {
        if (editing) { runCatching { fr.requestFocus() }; kb?.show() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = T.Small.copy(fontWeight = FontWeight.Bold))
        Focusable(
            onClick = { editing = true },
            modifier = Modifier.fillMaxWidth().height(40.dp),
            shape = RoundedCornerShape(13.dp),
            background = Color(0xD9FFFFFF),
            focusedScale = 1.02f,
            focusRequester = focusRequester,
        ) { _ ->
            Row(Modifier.fillMaxHeight().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Icon(icon, null, tint = C.Accent, modifier = Modifier.size(15.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    BasicTextField(
                        value = value, onValueChange = onChange, singleLine = true,
                        textStyle = TextStyle(fontFamily = Inter, fontSize = 13.sp, color = C.Ink, fontWeight = FontWeight.Medium),
                        cursorBrush = SolidColor(C.Accent),
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { kb?.hide(); editing = false }),
                        modifier = Modifier.fillMaxWidth().focusRequester(fr)
                            .focusProperties { canFocus = editing }
                            .onFocusChanged { if (!it.isFocused && editing) editing = false },
                    )
                    if (value.isEmpty()) Text(placeholder, style = T.Body.copy(color = C.Muted2), maxLines = 1)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------- carregando

@Composable
fun LoadingScreen(vm: AppViewModel) {
    val p = vm.progress
    val nf = remember { NumberFormat.getIntegerInstance(Locale("pt", "BR")) }
    val fraction: Float? = when (p.stage) {
        0 -> 0.02f
        1 -> if (p.totalBytes > 0) 0.05f + 0.8f * (p.bytes.toFloat() / p.totalBytes).coerceIn(0f, 1f) else null
        2 -> 0.9f
        else -> 0.97f
    }
    Box(Modifier.fillMaxSize().meshBackground(C.Lilac, C.Peach, C.Mint), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                if (fraction != null) CircularProgressIndicator(progress = { fraction }, color = C.Accent, trackColor = Color(0x265B4BFF), strokeWidth = 7.dp, modifier = Modifier.fillMaxSize())
                else CircularProgressIndicator(color = C.Accent, trackColor = Color(0x265B4BFF), strokeWidth = 7.dp, modifier = Modifier.fillMaxSize())
                if (fraction != null) Text("${(fraction * 100).toInt()}%", style = T.H2.copy(color = C.Accent))
            }
            Text("Preparando sua lista", style = T.Display.copy(fontSize = 28.sp))
            Text("Isso só acontece na primeira vez. Depois, o app abre direto.", style = T.Body)

            Column(
                Modifier.width(500.dp).glass(RoundedCornerShape(20.dp)).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val mb = if (p.bytes > 0) "%.1f MB".format(Locale("pt", "BR"), p.bytes / 1_048_576f) else ""
                Step("Baixando a lista", mb, p.stage, 0)
                Step("Separando ao vivo, filmes e séries", if (p.items > 0) "${nf.format(p.items)} itens" else "", p.stage, 1)
                Step("Agrupando episódios por temporada", "", p.stage, 2)
                Step("Salvando no aparelho", "", p.stage, 3)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CountTile("Canais ao vivo", p.live, Ic.Live, Grad.Live, nf)
                CountTile("Filmes", p.movies, Ic.Movies, Grad.Movies, nf)
                CountTile("Séries", p.series, Ic.Series, Grad.Series, nf)
            }
        }
    }
}

@Composable
private fun Step(text: String, info: String, stage: Int, index: Int) {
    val done = stage > index || (stage == 1 && index == 0)
    val now = !done && (stage == index || (stage == 0 && index == 0))
    Row(
        Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(12.dp))
            .background(if (now) Color(0xE6FFFFFF) else Color.Transparent).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(18.dp).clip(RoundedCornerShape(9.dp)).background(if (done) C.Accent else if (now) Color(0x335B4BFF) else Color(0x22141826)),
            contentAlignment = Alignment.Center,
        ) { if (done) Icon(Ic.Check, null, tint = Color.White, modifier = Modifier.size(11.dp)) }
        Text(text, style = T.Body.copy(color = if (done || now) C.Ink else C.Muted2, fontWeight = if (now) FontWeight.Bold else FontWeight.Medium), modifier = Modifier.weight(1f))
        if (info.isNotEmpty()) Text(info, style = T.Small.copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun CountTile(label: String, n: Int, icon: ImageVector, colors: List<Color>, nf: NumberFormat) {
    Row(
        Modifier.width(158.dp).height(64.dp).glass(RoundedCornerShape(18.dp)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppIcon(icon, colors, size = 32.dp)
        Column {
            Text(label, style = T.Small)
            Text(if (n > 0) nf.format(n) else "—", style = T.H1.copy(fontSize = 20.sp))
        }
    }
}

