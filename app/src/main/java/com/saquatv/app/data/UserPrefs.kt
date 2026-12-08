package com.saquatv.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Preferências do usuário: lista salva, itens ocultos, favoritos, PIN e "Continuar assistindo". */
class UserPrefs(context: Context) {
    private val sp = context.getSharedPreferences("saquatv", Context.MODE_PRIVATE)
    private val resume = context.getSharedPreferences("saquatv_resume", Context.MODE_PRIVATE)

    var playlistName: String
        get() = sp.getString("pl_name", "") ?: ""
        set(v) = sp.edit().putString("pl_name", v).apply()

    var playlistUrl: String
        get() = sp.getString("pl_url", "") ?: ""
        set(v) = sp.edit().putString("pl_url", v).apply()

    var epgUrl: String
        get() = sp.getString("epg_url", "") ?: ""
        set(v) = sp.edit().putString("epg_url", v).apply()

    var lastUpdated: Long
        get() = sp.getLong("pl_updated", 0L)
        set(v) = sp.edit().putLong("pl_updated", v).apply()

    var hiddenCategories: Set<String>
        get() = sp.getStringSet("hidden_cats", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("hidden_cats", v).apply()

    var hiddenChannels: Set<String>
        get() = sp.getStringSet("hidden_ch", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("hidden_ch", v).apply()

    var favorites: Set<String>
        get() = sp.getStringSet("favs", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("favs", v).apply()

    var pinEnabled: Boolean
        get() = sp.getBoolean("pin_on", false)
        set(v) = sp.edit().putBoolean("pin_on", v).apply()

    var pin: String
        get() = sp.getString("pin", "") ?: ""
        set(v) = sp.edit().putString("pin", v).apply()

    var lastChannelId: String
        get() = sp.getString("last_ch", "") ?: ""
        set(v) = sp.edit().putString("last_ch", v).apply()

    // ---- Posição para retomar filmes/episódios ----
    fun resumePosition(url: String): Long = resume.getLong(url, 0L)

    fun resumeDuration(url: String): Long = resume.getLong("$url#d", 0L)

    fun saveResume(url: String, position: Long, duration: Long) {
        resume.edit().putLong(url, position).putLong("$url#d", duration).apply()
    }

    fun clearResume(url: String) {
        resume.edit().remove(url).remove("$url#d").apply()
    }

    // ---- Continuar assistindo ----
    fun history(): List<HistoryItem> {
        val raw = sp.getString("history", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                HistoryItem(
                    id = o.optString("id"),
                    kind = Kind.valueOf(o.optString("kind", "MOVIE")),
                    title = o.optString("title"),
                    subtitle = o.optString("subtitle"),
                    image = o.optString("image"),
                    url = o.optString("url"),
                    seriesKey = o.optString("seriesKey"),
                    position = o.optLong("pos"),
                    duration = o.optLong("dur"),
                    updatedAt = o.optLong("ts"),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun putHistory(item: HistoryItem): List<HistoryItem> {
        // Séries ocupam um único lugar na lista (o episódio mais recente).
        val list = history().filterNot {
            it.id == item.id || (item.seriesKey.isNotEmpty() && it.seriesKey == item.seriesKey)
        }.toMutableList()
        list.add(0, item)
        val trimmed = list.take(30)
        saveHistory(trimmed)
        return trimmed
    }

    fun removeHistory(id: String): List<HistoryItem> {
        val list = history().filterNot { it.id == id }
        saveHistory(list)
        return list
    }

    private fun saveHistory(list: List<HistoryItem>) {
        val arr = JSONArray()
        for (h in list) {
            arr.put(
                JSONObject()
                    .put("id", h.id).put("kind", h.kind.name).put("title", h.title)
                    .put("subtitle", h.subtitle).put("image", h.image).put("url", h.url)
                    .put("seriesKey", h.seriesKey).put("pos", h.position).put("dur", h.duration)
                    .put("ts", h.updatedAt)
            )
        }
        sp.edit().putString("history", arr.toString()).apply()
    }

    fun clearPlaylist() {
        sp.edit().remove("pl_name").remove("pl_url").remove("epg_url").remove("pl_updated").apply()
    }
}
