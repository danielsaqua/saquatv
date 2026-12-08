package com.saquatv.app.data

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Cache binário da lista já classificada. Ler 100 mil itens daqui leva bem menos de um segundo,
 * por isso o app abre direto no Início sem baixar a lista de novo.
 */
class PlaylistCache(private val file: File) {

    private companion object {
        const val MAGIC = 0x53415155 // "SAQU"
        const val VERSION = 3
        val KINDS = Kind.entries.toTypedArray()
    }

    fun exists(): Boolean = file.exists() && file.length() > 16

    fun write(result: ParseResult) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        DataOutputStream(BufferedOutputStream(FileOutputStream(tmp), 1 shl 16)).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(VERSION)
            out.writeLong(System.currentTimeMillis())
            out.writeStr(result.epgUrl)
            out.writeInt(result.entries.size)
            for (e in result.entries) {
                out.writeStr(e.name)
                out.writeStr(e.url)
                out.writeStr(e.logo)
                out.writeStr(e.group)
                out.writeStr(e.tvgId)
                out.writeInt(e.chno)
                out.writeByte(e.kind.ordinal)
                out.writeStr(e.userAgent)
                out.writeStr(e.referrer)
                out.writeStr(e.seriesId)
            }
        }
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    /** Devolve null se o arquivo não existir ou for de uma versão antiga. */
    fun read(): ParseResult? {
        if (!exists()) return null
        return try {
            DataInputStream(BufferedInputStream(FileInputStream(file), 1 shl 16)).use { input ->
                if (input.readInt() != MAGIC || input.readInt() != VERSION) return null
                input.readLong()
                val epg = input.readUTF()
                val count = input.readInt()
                val list = ArrayList<Entry>(count)
                repeat(count) {
                    list += Entry(
                        name = input.readUTF(),
                        url = input.readUTF(),
                        logo = input.readUTF(),
                        group = input.readUTF(),
                        tvgId = input.readUTF(),
                        chno = input.readInt(),
                        kind = KINDS[input.readByte().toInt()],
                        userAgent = input.readUTF(),
                        referrer = input.readUTF(),
                        seriesId = input.readUTF(),
                    )
                }
                ParseResult(list, epg)
            }
        } catch (_: EOFException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    fun delete() { file.delete() }

    /** writeUTF aceita no máximo 65535 bytes; textos maiores (raríssimos) são cortados. */
    private fun DataOutputStream.writeStr(s: String) {
        writeUTF(if (s.length > 20_000) s.substring(0, 20_000) else s)
    }
}
