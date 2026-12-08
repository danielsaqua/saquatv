package com.saquatv.app

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saquatv.app.data.AppUpdater
import com.saquatv.app.data.Category
import com.saquatv.app.data.Channel
import com.saquatv.app.data.EpgRepository
import com.saquatv.app.data.Episode
import com.saquatv.app.data.HistoryItem
import com.saquatv.app.data.Kind
import com.saquatv.app.data.Library
import com.saquatv.app.data.LibraryBuilder
import com.saquatv.app.data.LoadProgress
import com.saquatv.app.data.Movie
import com.saquatv.app.data.ParseResult
import com.saquatv.app.data.PhoneInputServer
import com.saquatv.app.data.PlaylistRepository
import com.saquatv.app.data.Series
import com.saquatv.app.data.UserPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AppState {
    data object Starting : AppState
    data object Setup : AppState
    data object Loading : AppState
    data object Ready : AppState
    data class Failed(val message: String) : AppState
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: AppUpdater.Release) : UpdateState
    data class Downloading(val release: AppUpdater.Release, val progress: Float) : UpdateState
    data class NeedsPermission(val release: AppUpdater.Release) : UpdateState
    data class Failed(val message: String) : UpdateState
}

sealed interface Screen {
    data object Home : Screen
    data object Live : Screen
    data object Movies : Screen
    data object Series : Screen
    data object Favorites : Screen
    data object Search : Screen
    data object Settings : Screen
    data class SeriesDetail(val key: String) : Screen
}

@Immutable
data class Playable(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val userAgent: String,
    val referrer: String,
    val image: String,
    val kind: Kind,
    val seriesKey: String = "",
    val channel: Channel? = null,
)

@Immutable
data class PlayRequest(val items: List<Playable>, val index: Int, val live: Boolean, val startPosition: Long = 0L)

@Immutable
data class SearchResults(val channels: List<Channel>, val movies: List<Movie>, val series: List<Series>) {
    companion object { val EMPTY = SearchResults(emptyList(), emptyList(), emptyList()) }
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    val prefs = UserPrefs(app)
    private val repo = PlaylistRepository(app)
    private val epgRepo = EpgRepository(app)
    private val main = Handler(Looper.getMainLooper())
    private val updater = AppUpdater(app)
    var update by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    var state by mutableStateOf<AppState>(AppState.Starting)

        private set
    var library by mutableStateOf(Library.EMPTY)
        private set
    var guide by mutableStateOf(EpgRepository.Guide.EMPTY)
        private set
    var progress by mutableStateOf(LoadProgress(0))
        private set
    var justLoaded by mutableStateOf(false)

    var hiddenCategories by mutableStateOf(prefs.hiddenCategories)

        private set
    var hiddenChannels by mutableStateOf(prefs.hiddenChannels)
        private set
    var favorites by mutableStateOf(prefs.favorites)
        private set
    var history by mutableStateOf(prefs.history())
        private set
    var pinEnabled by mutableStateOf(prefs.pinEnabled)
        private set

    /** Categorias ao vivo já sem os itens que o usuário escondeu. */
    var visibleLive by mutableStateOf<List<Category<Channel>>>(emptyList())
        private set
    var visibleChannels by mutableStateOf<List<Channel>>(emptyList())
        private set

    // Formulário da tela "Adicionar lista" (também preenchido pelo celular).
    var formName by mutableStateOf(prefs.playlistName.ifEmpty { "Minha lista" })
    var formUrl by mutableStateOf(prefs.playlistUrl)
    var formEpg by mutableStateOf(prefs.epgUrl)
    var phoneAddress by mutableStateOf<String?>(null)
        private set
    private var phoneServer: PhoneInputServer? = null

    val backStack = mutableStateListOf<Screen>(Screen.Home)
    val current: Screen get() = backStack.last()
    var player by mutableStateOf<PlayRequest?>(null)
        private set

    private var headerEpgUrl = ""
    private val fullSeries = mutableStateMapOf<String, Series>()

    /** A série com episódios, se já carregados (servidores Xtream carregam ao abrir). */
    fun seriesFor(key: String): Series? = fullSeries[key] ?: library.seriesByKey[key]

    suspend fun ensureEpisodes(key: String): Series? {
        val s = seriesFor(key) ?: return null
        if (!s.needsEpisodes) return s
        val seasons = withContext(Dispatchers.IO) { repo.seriesSeasons(s.xtreamId) }
        val full = s.copy(seasons = seasons)
        fullSeries[key] = full
        return full
    }
    private var searchIndex: Map<String, String> = emptyMap()

    init { start() }

    // ------------------------------------------------------------------ carregamento

    private fun start() = viewModelScope.launch {
        if (prefs.playlistUrl.isBlank()) { state = AppState.Setup; return@launch }
        val cached = repo.loadCached()
        if (cached == null) reload() else apply(cached)
    }

    private suspend fun apply(result: ParseResult) {
        val lib = withContext(Dispatchers.Default) { LibraryBuilder.build(result.entries) }
        headerEpgUrl = result.epgUrl
        library = lib
        withContext(Dispatchers.Default) { buildSearchIndex(lib) }
        recomputeVisible()
        state = AppState.Ready
        loadEpg()
        checkUpdate(silent = true)
    }

    /** Baixa a lista de novo (primeiro acesso, "Atualizar" ou troca de lista). */
    fun reload() {
        viewModelScope.launch {
            state = AppState.Loading
            progress = LoadProgress(0)
            try {
                val result = repo.download(prefs.playlistUrl) { p -> main.post { progress = p } }
                val lib = withContext(Dispatchers.Default) { LibraryBuilder.build(result.entries) }
                progress = LoadProgress(
                    stage = 3, items = result.entries.size,
                    live = lib.live.size, movies = lib.movies.size, series = lib.series.size,
                )
                repo.save(result)
                prefs.lastUpdated = System.currentTimeMillis()
                headerEpgUrl = result.epgUrl
                library = lib
                withContext(Dispatchers.Default) { buildSearchIndex(lib) }
                recomputeVisible()
                fullSeries.clear()
                justLoaded = true
                backStack.clear(); backStack.add(Screen.Home)
                state = AppState.Ready
                loadEpg(force = true)
            } catch (e: Exception) {
                state = AppState.Failed(e.message ?: "Não foi possível carregar a lista.")
            }
        }
    }

    fun submitPlaylist() {
        val url = formUrl.trim()
        if (url.isEmpty()) return
        prefs.playlistName = formName.trim().ifEmpty { "Minha lista" }
        prefs.playlistUrl = url
        prefs.epgUrl = formEpg.trim()
        stopPhoneServer()
        reload()
    }

    /** Vai para a tela de lista (a atual continua salva até a nova carregar). */
    fun openSetup() {
        formName = prefs.playlistName.ifEmpty { "Minha lista" }
        formUrl = prefs.playlistUrl
        formEpg = prefs.epgUrl
        state = AppState.Setup
    }

    fun cancelSetup() {
        stopPhoneServer()
        if (library.live.isNotEmpty() || library.movies.isNotEmpty() || library.series.isNotEmpty()) state = AppState.Ready
    }

    val canCancelSetup: Boolean get() = library !== Library.EMPTY

    fun startPhoneServer() {
        if (phoneServer != null) return
        val server = PhoneInputServer { name, url, epg ->
            main.post {
                if (name.isNotBlank()) formName = name
                formUrl = url
                if (epg.isNotBlank()) formEpg = epg
            }
        }
        phoneServer = server
        viewModelScope.launch(Dispatchers.IO) {
            val addr = server.start(viewModelScope)
            withContext(Dispatchers.Main) { phoneAddress = addr }
        }
    }

    fun stopPhoneServer() {
        phoneServer?.stop()
        phoneServer = null
        phoneAddress = null
    }

    fun loadEpg(force: Boolean = false) {
        val url = prefs.epgUrl.ifBlank { headerEpgUrl }
        if (url.isBlank()) return
        viewModelScope.launch { guide = epgRepo.load(url, library.live, force) }
    }

    // ------------------------------------------------------------------ atualização do app

    /** Procura versão nova no GitHub. Em modo silencioso, só muda o estado se houver novidade. */
    fun checkUpdate(silent: Boolean = false) {
        if (update is UpdateState.Checking || update is UpdateState.Downloading) return
        if (!silent) update = UpdateState.Checking
        viewModelScope.launch {
            update = try {
                val r = updater.latest()
                if (r != null && r.versionCode > BuildConfig.VERSION_CODE) UpdateState.Available(r)
                else if (silent) UpdateState.Idle else UpdateState.UpToDate
            } catch (e: Exception) {
                if (silent) UpdateState.Idle else UpdateState.Failed("Não foi possível falar com o GitHub. Confira a internet.")
            }
        }
    }

    /** Baixa e abre o instalador. Se a TV ainda não permite instalar, abre a tela de permissão. */
    fun installUpdate() {
        val r = when (val u = update) {
            is UpdateState.Available -> u.release
            is UpdateState.NeedsPermission -> u.release
            else -> return
        }
        if (!updater.canInstall()) {
            update = UpdateState.NeedsPermission(r)
            updater.openInstallPermissionSettings()
            return
        }
        viewModelScope.launch {
            update = UpdateState.Downloading(r, 0f)
            try {
                val file = updater.download(r) { p -> main.post { if (update is UpdateState.Downloading) update = UpdateState.Downloading(r, p) } }
                update = UpdateState.Available(r)
                updater.install(file)
            } catch (e: Exception) {
                update = UpdateState.Failed("O download da atualização falhou. Tente de novo.")
            }
        }
    }

    // ------------------------------------------------------------------ navegação

    fun navigate(screen: Screen) {
        when (screen) {
            is Screen.SeriesDetail -> backStack.add(screen)
            Screen.Home -> { backStack.clear(); backStack.add(Screen.Home) }
            else -> { backStack.clear(); backStack.add(Screen.Home); backStack.add(screen) }
        }
    }

    /** Volta uma tela. Devolve false quando já está no Início (o app então fecha). */
    fun back(): Boolean {
        if (player != null) { player = null; return true }
        if (backStack.size > 1) { backStack.removeAt(backStack.lastIndex); return true }
        return false
    }

    fun play(request: PlayRequest) { player = request }
    fun closePlayer() { player = null }

    // ------------------------------------------------------------------ itens ocultos, favoritos, PIN

    fun saveHidden(categories: Set<String>, channels: Set<String>) {
        prefs.hiddenCategories = categories
        prefs.hiddenChannels = channels
        hiddenCategories = categories
        hiddenChannels = channels
        recomputeVisible()
    }

    private fun recomputeVisible() {
        val hc = hiddenCategories
        val hch = hiddenChannels
        val cats = library.liveCategories.mapNotNull { cat ->
            if (cat.name in hc) null
            else {
                val items = if (hch.isEmpty()) cat.items else cat.items.filter { it.id !in hch }
                if (items.isEmpty()) null else Category(cat.name, items)
            }
        }
        visibleLive = cats
        visibleChannels = cats.flatMap { it.items }
    }

    fun isFavorite(id: String) = id in favorites

    fun toggleFavorite(id: String) {
        val next = if (id in favorites) favorites - id else favorites + id
        favorites = next
        prefs.favorites = next
    }

    fun setPinProtection(enabled: Boolean, pin: String? = null) {
        if (pin != null) prefs.pin = pin
        prefs.pinEnabled = enabled
        pinEnabled = enabled
    }

    fun checkPin(pin: String) = pin == prefs.pin
    val hasPin: Boolean get() = prefs.pin.isNotEmpty()

    // ------------------------------------------------------------------ continuar assistindo

    fun resumePositionFor(url: String): Long = prefs.resumePosition(url)

    fun resumeProgress(url: String): Float {
        val d = prefs.resumeDuration(url)
        return if (d > 0) (prefs.resumePosition(url).toFloat() / d).coerceIn(0f, 1f) else 0f
    }

    fun recordProgress(p: Playable, position: Long, duration: Long) {
        if (p.kind == Kind.LIVE) {
            p.channel?.let { prefs.lastChannelId = it.id }
            return
        }
        if (duration <= 0 || position < 15_000) return
        if (position > duration * 0.95) {
            prefs.clearResume(p.url)
            history = prefs.removeHistory(p.id)
            return
        }
        prefs.saveResume(p.url, position, duration)
        history = prefs.putHistory(
            HistoryItem(
                id = p.id, kind = p.kind, title = p.title, subtitle = p.subtitle, image = p.image, url = p.url,
                seriesKey = p.seriesKey, position = position, duration = duration, updatedAt = System.currentTimeMillis(),
            )
        )
    }

    fun clearHistory() {
        history.forEach { prefs.removeHistory(it.id) }
        history = emptyList()
    }

    /** Abre um item de "Continuar assistindo" com a lista certa (episódios seguem em sequência). */
    fun resumeHistory(item: HistoryItem) {
        if (item.kind == Kind.SERIES) {
            viewModelScope.launch {
                val s = runCatching { ensureEpisodes(item.seriesKey) }.getOrNull()
                val eps = s?.seasons?.flatMap { it.episodes }.orEmpty()
                if (s != null && eps.isNotEmpty()) {
                    val idx = eps.indexOfFirst { it.entry.url == item.url }.coerceAtLeast(0)
                    play(PlayRequest(eps.map { episodePlayable(s, it) }, idx, live = false, startPosition = item.position))
                } else {
                    val p = Playable(item.id, item.title, item.subtitle, item.url, "", "", item.image, item.kind, item.seriesKey)
                    play(PlayRequest(listOf(p), 0, live = false, startPosition = item.position))
                }
            }
            return
        }
        val movie = library.movies.firstOrNull { it.entry.url == item.url }
        val p = movie?.let { moviePlayable(it) } ?: Playable(item.id, item.title, item.subtitle, item.url, "", "", item.image, item.kind)
        play(PlayRequest(listOf(p), 0, live = false, startPosition = item.position))
    }

    // ------------------------------------------------------------------ busca

    private fun buildSearchIndex(lib: Library) {
        val map = HashMap<String, String>(lib.live.size + lib.movies.size + lib.series.size)
        for (c in lib.live) map[c.id] = LibraryBuilder.normalize(c.name)
        for (m in lib.movies) map[m.id] = LibraryBuilder.normalize(m.title)
        for (s in lib.series) map[s.id] = LibraryBuilder.normalize(s.name)
        searchIndex = map
    }

    fun normalized(id: String, fallback: String): String = searchIndex[id] ?: LibraryBuilder.normalize(fallback)

    suspend fun search(query: String, limit: Int = 60): SearchResults = withContext(Dispatchers.Default) {
        val q = LibraryBuilder.normalize(query)
        if (q.length < 2) return@withContext SearchResults.EMPTY
        fun match(id: String, name: String) = normalized(id, name).contains(q)
        SearchResults(
            channels = visibleChannels.asSequence().filter { match(it.id, it.name) }.take(limit).toList(),
            movies = library.movies.asSequence().filter { match(it.id, it.title) }.take(limit).toList(),
            series = library.series.asSequence().filter { match(it.id, it.name) }.take(limit).toList(),
        )
    }

    // ------------------------------------------------------------------ conversões

    fun channelPlayable(c: Channel) = Playable(
        id = c.id, title = c.name, subtitle = "${c.number} · ${c.entry.group}", url = c.entry.url,
        userAgent = c.entry.userAgent, referrer = c.entry.referrer, image = c.entry.logo, kind = Kind.LIVE, channel = c,
    )

    fun moviePlayable(m: Movie) = Playable(
        id = m.id, title = m.title, subtitle = listOfNotNull(m.year.takeIf { it > 0 }?.toString(), m.entry.group).joinToString(" · "),
        url = m.entry.url, userAgent = m.entry.userAgent, referrer = m.entry.referrer, image = m.entry.logo, kind = Kind.MOVIE,
    )

    fun episodePlayable(s: Series, e: Episode) = Playable(
        id = e.id, title = s.name, subtitle = "T${e.season}:E${e.number} · ${e.title}", url = e.entry.url,
        userAgent = e.entry.userAgent, referrer = e.entry.referrer, image = e.entry.logo.ifEmpty { s.cover },
        kind = Kind.SERIES, seriesKey = s.key,
    )

    override fun onCleared() {
        stopPhoneServer()
        super.onCleared()
    }
}
