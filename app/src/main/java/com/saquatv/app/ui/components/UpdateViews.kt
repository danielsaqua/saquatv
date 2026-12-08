package com.saquatv.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saquatv.app.AppViewModel
import com.saquatv.app.BuildConfig
import com.saquatv.app.UpdateState
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Grad
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass

/** Aviso no Início quando há versão nova no GitHub. */
@Composable
fun UpdateBanner(vm: AppViewModel) {
    val u = vm.update
    val release = when (u) {
        is UpdateState.Available -> u.release
        is UpdateState.NeedsPermission -> u.release
        is UpdateState.Downloading -> u.release
        else -> return
    }
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp), fill = Color(0xD9F1EEFF)).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppIcon(Ic.Refresh, Grad.Movies, size = 30.dp)
        Column(Modifier.weight(1f)) {
            Text("Nova versão ${release.versionName} disponível", style = T.Title)
            Text(updateStatusText(u), style = T.Small)
        }
        UpdateButton(vm, u)
    }
}

/** Cartão de Ajustes: mostra a versão atual e procura/instala atualização. */
@Composable
fun UpdateSection(vm: AppViewModel) {
    val u = vm.update
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Você está na versão ${BuildConfig.VERSION_NAME}.", style = T.Body.copy(color = C.Ink))
        Text(updateStatusText(u), style = T.Small.copy(fontWeight = FontWeight.SemiBold, color = if (u is UpdateState.Failed) C.Live else C.Muted))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            UpdateButton(vm, u)
        }
    }
}

private fun updateStatusText(u: UpdateState): String = when (u) {
    UpdateState.Idle -> "Aperte o botão para procurar uma versão nova."
    UpdateState.Checking -> "Procurando versão nova no GitHub…"
    UpdateState.UpToDate -> "Tudo certo: você já tem a versão mais nova."
    is UpdateState.Available -> "Baixa e instala por cima. Sua lista e seus ajustes continuam salvos."
    is UpdateState.Downloading -> "Baixando… ${(u.progress * 100).toInt()}%"
    is UpdateState.NeedsPermission -> "Na tela que abriu, permita \"instalar apps desconhecidos\" para o saquaTV e volte aqui."
    is UpdateState.Failed -> u.message
}

@Composable
private fun UpdateButton(vm: AppViewModel, u: UpdateState) {
    when (u) {
        is UpdateState.Available -> SaquaButton("Atualizar agora", { vm.installUpdate() }, icon = Ic.Refresh, primary = true)
        is UpdateState.NeedsPermission -> SaquaButton("Já permiti, instalar", { vm.installUpdate() }, icon = Ic.Check, primary = true)
        is UpdateState.Downloading -> SaquaButton("Baixando ${(u.progress * 100).toInt()}%", {}, modifier = Modifier.width(170.dp))
        UpdateState.Checking -> SaquaButton("Procurando…", {})
        else -> SaquaButton("Procurar atualização", { vm.checkUpdate() }, icon = Ic.Refresh)
    }
}
