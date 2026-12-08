package com.saquatv.app.data

import android.content.Context
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.zip.GZIPInputStream

/**
 * Guia de programação (XMLTV). Só guarda o que interessa: os canais da lista e uma janela
 * de 3 horas atrás até 36 horas à frente. Atualiza no máximo a cada 12 horas.
 */
class EpgRepository(context: Context) {

    private val file = File(context.filesDir, "epg.bin")

    class Guide(private val byId: Map<String, List<Program>>, private val nameToId: Map<String, String>) {
        fun programsFor(ch: Channel): List<Program> {
            val tvg = ch.entry.tvgId.lowercase()
            if (tvg.isNotEmpty()) byId[tvg]?.let { return it }
            val byName = nameToId[LibraryBuilder.normalize(ch.name)] ?: return emptyList()
            return byId[byName] ?: emptyList()
        }

        fun nowAndNext(ch: Channel, now: Long = System.currentTimeMillis()): Pair<Program?, List<Program>> {
            val list = programsFor(ch)
            val idx = list.indexOfFirst { now in it.start until it.stop }
            return if (idx >= 0) list[idx] to list.drop(idx + 1).take(3)
            else null to list.filter { it.start > now }.take(3)
        }

        companion object { val EMPTY = Guide(emptyMap(), emptyMap()) }
    }

    suspend fun load(url: String, channels: List<Channel>, force: Boolean = false): Guide = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext Guide.EMPTY
        val cached = readCache(url)
        if (cached != null && !force && System.currentTimeMillis() - cached.first < 12 * 3600_000L) {
            return@withContext cached.second
        }
        try {
            val fresh = download(url, channels)
            writeCache(url, fresh)
            readCache(url)?.second ?: Guide.EMPTY
        } catch (_: Exception) {
            cached?.second ?: Guide.EMPTY
        }
    }

    private class Raw(val programs: Map<String, List<Program>>, val names: Map<String, String>)

    private fun download(url: String, channels: List<Channel>): Raw {
        val wantedIds = HashSet<String>()
        val wantedNames = HashSet<String>()
        for (c in channels) {
            if (c.entry.tvgId.isNotEmpty()) wantedIds += c.entry.tvgId.lowercase()
            wantedNames += LibraryBuilder.normalize(c.name)
        }
        val req = Request.Builder().url(url).header("User-Agent", PlaylistRepository.USER_AGENT).build()
        PlaylistRepository.http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("EPG ${resp.code}")
            val body = resp.body ?: throw IllegalStateException("EPG vazio")
            return parse(gunzipIfNeeded(body.byteStream()), wantedIds, wantedNames)
        }
    }

    private fun gunzipIfNeeded(input: InputStream): InputStream {
        val b = BufferedInputStream(input, 1 shl 16)
        b.mark(2)
        val x = b.read(); val y = b.read()
        b.reset()
        return if (x == 0x1f && y == 0x8b) GZIPInputStream(b, 1 shl 16) else b
    }

    private fun parse(input: InputStream, wantedIds: Set<String>, wantedNames: Set<String>): Raw {
        val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
        val fmtNoTz = SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
        fun time(s: String?): Long {
            if (s.isNullOrBlank()) return 0
            return try { fmt.parse(s.trim())?.time ?: 0 } catch (_: Exception) {
                try { fmtNoTz.parse(s.trim().take(14))?.time ?: 0 } catch (_: Exception) { 0 }
            }
        }
        val now = System.currentTimeMillis()
        val from = now - 3 * 3600_000L
        val to = now + 36 * 3600_000L

        val programs = HashMap<String, MutableList<Program>>()
        val names = HashMap<String, String>()
        val nameIds = HashSet<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        var channelId: String? = null
        var progChannel: String? = null
        var progStart = 0L
        var progStop = 0L
        var title = ""
        var desc = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "channel" -> channelId = parser.getAttributeValue(null, "id")?.lowercase()
                    "display-name" -> if (channelId != null) {
                        val n = LibraryBuilder.normalize(parser.nextText())
                        if (n in wantedNames) { names[n] = channelId!!; nameIds += channelId!! }
                    }
                    "programme" -> {
                        val ch = parser.getAttributeValue(null, "channel")?.lowercase()
                        progStart = time(parser.getAttributeValue(null, "start"))
                        progStop = time(parser.getAttributeValue(null, "stop"))
                        progChannel = if (ch != null && progStop > from && progStart < to &&
                            (ch in wantedIds || ch in nameIds)) ch else null
                        title = ""; desc = ""
                    }
                    "title" -> if (progChannel != null && title.isEmpty()) title = parser.nextText().trim()
                    "desc" -> if (progChannel != null && desc.isEmpty()) desc = parser.nextText().trim().take(400)
                }
            } else if (event == XmlPullParser.END_TAG) {
                when (parser.name) {
                    "channel" -> channelId = null
                    "programme" -> {
                        progChannel?.let { programs.getOrPut(it) { ArrayList() }.add(Program(progStart, progStop, title, desc)) }
                        progChannel = null
                    }
                }
            }
            event = parser.next()
        }
        programs.values.forEach { it.sortBy { p -> p.start } }
        return Raw(programs, names)
    }

    private fun writeCache(url: String, raw: Raw) {
        DataOutputStream(BufferedOutputStream(FileOutputStream(file), 1 shl 16)).use { out ->
            out.writeInt(1)
            out.writeUTF(url)
            out.writeLong(System.currentTimeMillis())
            out.writeInt(raw.names.size)
            for ((n, id) in raw.names) { out.writeUTF(n); out.writeUTF(id) }
            out.writeInt(raw.programs.size)
            for ((id, list) in raw.programs) {
                out.writeUTF(id)
                out.writeInt(list.size)
                for (p in list) {
                    out.writeLong(p.start); out.writeLong(p.stop)
                    out.writeUTF(p.title.take(300)); out.writeUTF(p.desc.take(400))
                }
            }
        }
    }

    private fun readCache(url: String): Pair<Long, Guide>? {
        if (!file.exists()) return null
        return try {
            DataInputStream(BufferedInputStream(FileInputStream(file), 1 shl 16)).use { input ->
                if (input.readInt() != 1 || input.readUTF() != url) return null
                val savedAt = input.readLong()
                val names = HashMap<String, String>()
                repeat(input.readInt()) { names[input.readUTF()] = input.readUTF() }
                val programs = HashMap<String, List<Program>>()
                repeat(input.readInt()) {
                    val id = input.readUTF()
                    val n = input.readInt()
                    val list = ArrayList<Program>(n)
                    repeat(n) { list += Program(input.readLong(), input.readLong(), input.readUTF(), input.readUTF()) }
                    programs[id] = list
                }
                savedAt to Guide(programs, names)
            }
        } catch (_: Exception) {
            null
        }
    }
}
