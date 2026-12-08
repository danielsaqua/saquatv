package com.saquatv.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.saquatv.app.ui.SaquaRoot
import com.saquatv.app.ui.theme.SaquaTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleQa(intent)
        setContent {
            SaquaTheme { SaquaRoot(vm) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleQa(intent)
    }

    /** Só na versão de teste: os testes automáticos passam a lista por aqui. */
    private fun handleQa(intent: Intent?) {
        if (!BuildConfig.DEBUG) return
        val url = intent?.getStringExtra("qa_playlist") ?: return
        vm.formName = "Lista de teste"
        vm.formUrl = url
        vm.formEpg = ""
        vm.submitPlaylist()
    }
}
