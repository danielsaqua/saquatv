package com.saquatv.app.data

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder

/**
 * Pequeno servidor na rede de casa: o celular abre a página (pelo QR code), cola o link
 * da lista e ele aparece na TV na hora. Nada sai da rede local.
 */
class PhoneInputServer(private val onSubmit: (name: String, url: String, epg: String) -> Unit) {

    private var server: ServerSocket? = null
    private var job: Job? = null
    var address: String? = null
        private set

    fun start(scope: CoroutineScope): String? {
        if (server != null) return address
        val ip = localIp() ?: return null
        for (port in 8080..8090) {
            try {
                server = ServerSocket(port)
                address = "$ip:$port"
                break
            } catch (_: Exception) { }
        }
        val s = server ?: return null
        job = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val client = try { s.accept() } catch (_: Exception) { break }
                launch { handle(client) }
            }
        }
        return address
    }

    fun stop() {
        job?.cancel()
        try { server?.close() } catch (_: Exception) { }
        server = null
        job = null
    }

    private fun handle(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 10_000
            val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.ISO_8859_1))
            val requestLine = reader.readLine() ?: return
            var contentLength = 0
            while (true) {
                val h = reader.readLine() ?: break
                if (h.isEmpty()) break
                if (h.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = h.substringAfter(':').trim().toIntOrNull() ?: 0
                }
            }
            val method = requestLine.substringBefore(' ')
            val html = if (method == "POST" && contentLength in 1..100_000) {
                val buf = CharArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val n = reader.read(buf, read, contentLength - read)
                    if (n < 0) break
                    read += n
                }
                val form = String(buf, 0, read).split('&').associate {
                    val k = it.substringBefore('=')
                    val v = URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
                    k to v
                }
                val url = form["url"].orEmpty().trim()
                if (url.isNotEmpty()) onSubmit(form["name"].orEmpty().trim(), url, form["epg"].orEmpty().trim())
                page(done = url.isNotEmpty())
            } else page(done = false)

            val bytes = html.toByteArray(Charsets.UTF_8)
            val out = sock.getOutputStream()
            out.write(
                ("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n" +
                    "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.ISO_8859_1)
            )
            out.write(bytes)
            out.flush()
        }
    }

    private fun page(done: Boolean): String {
        val content = if (done) DONE_HTML else FORM_HTML
        return PAGE_HEAD + content + "</main></body></html>"
    }

    companion object {
        private const val PAGE_HEAD = """<!doctype html><html lang="pt-BR"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>saquaTV</title>
<style>
body{margin:0;font-family:system-ui,sans-serif;color:#141826;min-height:100vh;background:radial-gradient(500px 400px at 0 0,#FFD6C2,transparent 60%),radial-gradient(500px 400px at 100% 0,#D4CCFF,transparent 60%),#F2F3F9}
main{max-width:460px;margin:0 auto;padding:32px 20px}
h1{font-size:28px;margin:0 0 6px}h1 b{color:#5B4BFF}
p{color:#4A5168;line-height:1.5;margin:0 0 20px}
label{display:block;font-weight:700;font-size:14px;margin:16px 0 6px;color:#4A5168}
input{width:100%;box-sizing:border-box;font-size:17px;padding:14px;border-radius:14px;border:1px solid #fff;background:rgba(255,255,255,.75)}
button{margin-top:22px;width:100%;font-size:18px;font-weight:700;padding:16px;border:0;border-radius:16px;background:#5B4BFF;color:#fff}
.ok{background:rgba(255,255,255,.7);border-radius:18px;padding:20px;font-size:18px}
</style></head><body><main><h1>saqua<b>TV</b></h1>"""

        private const val FORM_HTML = """<p>Cole aqui o link da sua lista M3U. Ele vai aparecer na TV.</p>
<form method="post" action="/">
<label for="name">Nome da lista</label><input id="name" name="name" value="Minha lista">
<label for="url">Link M3U</label><input id="url" name="url" type="url" required placeholder="http://...">
<label for="epg">Guia de programação EPG (opcional)</label><input id="epg" name="epg" type="url" placeholder="http://.../xmltv.php">
<button type="submit">Enviar para a TV</button></form>"""

        private const val DONE_HTML = """<div class="ok">Pronto! O link apareceu na TV. Confira e aperte <b>Carregar lista</b>.</div>"""

        fun localIp(): String? = try {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .sortedByDescending { it.isSiteLocalAddress }
                .firstOrNull()?.hostAddress
        } catch (_: Exception) { null }

        fun qrBitmap(text: String, size: Int = 512): Bitmap {
            val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
            val pixels = IntArray(size * size)
            for (y in 0 until size) for (x in 0 until size) {
                pixels[y * size + x] = if (matrix[x, y]) 0xFF141826.toInt() else Color.WHITE
            }
            return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        }
    }
}
