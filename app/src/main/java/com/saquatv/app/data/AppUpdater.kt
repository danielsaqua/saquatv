package com.saquatv.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * Atualização direto do GitHub: cada build publicado em Releases (tag v1.0.N, onde N é o
 * versionCode) traz o APK. O app compara N com a própria versão, baixa e abre o instalador.
 */
class AppUpdater(private val context: Context) {

    data class Release(val versionCode: Int, val versionName: String, val apkUrl: String, val sizeBytes: Long)

    companion object {
        const val REPO = "danielsaqua/saquatv"
        private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    }

    /** Devolve a versão mais nova publicada, ou null se não houver nenhuma. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(LATEST)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "saquaTV")
            .build()
        PlaylistRepository.http.newCall(req).execute().use { resp ->
            if (resp.code == 404) return@withContext null
            if (!resp.isSuccessful) throw IOException("GitHub respondeu ${resp.code}")
            val json = JSONObject(resp.body?.string() ?: return@withContext null)
            val tag = json.optString("tag_name")
            val code = tag.substringAfterLast('.').filter { it.isDigit() }.toIntOrNull() ?: return@withContext null
            val assets = json.optJSONArray("assets") ?: return@withContext null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val url = a.optString("browser_download_url")
                if (url.endsWith(".apk")) return@withContext Release(code, tag.removePrefix("v"), url, a.optLong("size"))
            }
            null
        }
    }

    /** Baixa o APK para a pasta temporária do app, informando o progresso de 0 a 1. */
    suspend fun download(release: Release, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "saquaTV-${release.versionName}.apk")
        val req = Request.Builder().url(release.apkUrl).header("User-Agent", "saquaTV").build()
        PlaylistRepository.http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Download falhou (${resp.code})")
            val body = resp.body ?: throw IOException("Download vazio")
            val total = body.contentLength().takeIf { it > 0 } ?: release.sizeBytes
            body.byteStream().use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var read = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        read += n
                        if (total > 0) onProgress((read.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        }
        out
    }

    /** Android 8+ exige permitir "instalar apps desconhecidos" para este app. */
    fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
                .onFailure { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    /** Abre o instalador do Android com o APK baixado. */
    fun install(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
