package es.dagarin.mementos.data

import es.dagarin.mementos.playback.ColaGuardada
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class SincroError(mensaje: String) : Exception(mensaje)

/**
 * Sincronización con el servidor de Mementos (opcional: la app funciona igual sin él). Se manda lo que hay en el móvil y el
 * servidor devuelve cómo tiene que quedar (la fusión se hace allí, ver `server/src/sync.ts`). Aquí solo se aplican las
 * diferencias, y nunca encima de algo que haya cambiado mientras tanto. No viajan ajustes, claves ni descargas.
 */
class SincroApi(private val ajustes: Ajustes, private val repo: Repository) {
    private val dao = repo.dao
    private val cli = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).writeTimeout(60, TimeUnit.SECONDS).readTimeout(180, TimeUnit.SECONDS).build()
    private val rapido = cli.newBuilder().connectTimeout(3, TimeUnit.SECONDS).readTimeout(3, TimeUnit.SECONDS).build()
    private val cerrojo = Mutex()
    private val _estado = MutableStateFlow(Estado(false, ajustes.sincroTexto))
    data class Estado(val enMarcha: Boolean, val texto: String)
    val estado: StateFlow<Estado> = _estado

    val conectado get() = ajustes.sincroToken.isNotBlank() && (ajustes.sincroUrlCasa.isNotBlank() || ajustes.sincroUrlFuera.isNotBlank())

    private fun direccion(u: String) = u.trim().trimEnd('/').let { if (it.isBlank() || it.startsWith("http://", true) || it.startsWith("https://", true)) it else "http://$it" }

    /** La dirección que responde: primero la de casa (3 s), después la de fuera. */
    private fun base(casa: String, fuera: String): String {
        val l = listOf(casa, fuera).map { direccion(it) }.filter { it.isNotBlank() }
        if (l.isEmpty()) throw SincroError("Falta la dirección del servidor")
        l.forEachIndexed { i, b ->
            if (b.toHttpUrlOrNull() == null) throw SincroError("La dirección no es válida: $b")
            val c = if (i == 0 && l.size > 1) rapido else cli
            val ok = runCatching { c.newCall(Request.Builder().url("$b/api/version").build()).execute().use { it.isSuccessful && JSONObject(it.body!!.string()).has("version") } }.getOrDefault(false)
            if (ok) return b
        }
        throw SincroError("No llego al servidor de Mementos")
    }

    private val tipoJson = "application/json; charset=utf-8".toMediaType()

    /** Entra con el usuario de la web y guarda solo la sesión (cifrada), nunca la contraseña. */
    suspend fun conectar(casa: String, fuera: String, usuario: String, clave: String) = withContext(Dispatchers.IO) {
        val b = base(casa, fuera)
        val cuerpo = JSONObject().put("usuario", usuario.trim()).put("clave", clave).toString().toRequestBody(tipoJson)
        cli.newCall(Request.Builder().url("$b/api/login").post(cuerpo).build()).execute().use { r ->
            if (r.code == 401) throw SincroError("Usuario o contraseña incorrectos")
            if (!r.isSuccessful) throw SincroError("El servidor respondió ${r.code}")
            val token = r.headers("Set-Cookie").firstNotNullOfOrNull { it.substringBefore(';').takeIf { c -> c.startsWith("mementos_sesion=") }?.substringAfter('=') }
                ?: throw SincroError("El servidor no ha dado sesión")
            // Otra cuenta o servidor: se empieza de cero (la primera vez se une todo y no se borra nada)
            if (direccion(casa) != ajustes.sincroUrlCasa || direccion(fuera) != ajustes.sincroUrlFuera || usuario.trim() != ajustes.sincroUsuario) ajustes.sincroRev = 0
            ajustes.sincroUrlCasa = direccion(casa); ajustes.sincroUrlFuera = direccion(fuera); ajustes.sincroUsuario = usuario.trim(); ajustes.sincroToken = token
        }
    }

    fun desconectar() { ajustes.sincroToken = ""; ajustes.sincroRev = 0; ajustes.sincroDesconocidos = ""; anota("") }

    private fun anota(t: String, marcha: Boolean = false) { ajustes.sincroTexto = t; _estado.value = Estado(marcha, t) }

    /** Sincroniza ya, si está configurado y la última vez fue hace más de [minimoMs]. No falla nunca hacia fuera. */
    suspend fun sincronizar(minimoMs: Long = 0) {
        if (!conectado) return
        cerrojo.withLock {
            if (System.currentTimeMillis() - ajustes.sincroUltima < minimoMs) return
            _estado.value = Estado(true, "Sincronizando…")
            try {
                withContext(Dispatchers.IO) { hacer() }
                ajustes.sincroUltima = System.currentTimeMillis()
                val h = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date())
                anota("Última vez: $h")
            } catch (e: SincroError) {
                anota(e.message ?: "No se ha podido sincronizar")
            } catch (e: java.io.IOException) {
                anota("Sin conexión con el servidor de Mementos")
            } catch (e: Exception) {
                anota("No se ha podido sincronizar: ${e.message}")
            }
        }
    }

    fun iniciarAuto(scope: CoroutineScope) {
        scope.launch {
            delay(4_000)
            while (true) { sincronizar(60_000); delay(6 * 3600_000L) }
        }
    }

    // ── Claves de consulta (TMDB y Google Books): viajan entre la app y el servidor. Las contraseñas, no ──
    private fun peticion(url: String) = Request.Builder().url(url).header("Cookie", "mementos_sesion=${ajustes.sincroToken}").header("x-mementos", "1")

    /** Las notas del diario: se mandan y vuelven juntadas (en cada día gana lo último escrito). */
    private fun sincronizarNotas(b: String) {
        runCatching {
            val notas = repo.notasDia
            val req = peticion("$b/api/notas").post(JSONObject().put("notas", notas.todas()).toString().toRequestBody(tipoJson)).build()
            cli.newCall(req).execute().use { r -> if (r.isSuccessful) notas.unir(JSONObject(r.body!!.string())) }
        }
    }

    private fun sincronizarClaves(b: String) {
        runCatching {
            val j = cli.newCall(peticion("$b/api/claves").build()).execute().use { r -> if (!r.isSuccessful) return; JSONObject(r.body!!.string()) }
            val subir = JSONObject()
            fun una(nombre: String, local: String, poner: (String) -> Unit) {
                val remota = j.optString(nombre)
                val ultima = ajustes.claveSincronizada(nombre)
                when {
                    local == remota -> {}
                    remota.isBlank() -> subir.put(nombre, local)
                    // Sin clave aquí, o la de aquí es la de la última vez y en la web la han cambiado: se toma la de la web
                    local.isBlank() || local == ultima -> poner(remota)
                    else -> subir.put(nombre, local)
                }
                ajustes.guardarClaveSincronizada(nombre, subir.optString(nombre).ifBlank { remota.ifBlank { local } })
            }
            una("tmdb", ajustes.tmdbClave) { ajustes.tmdbClave = it }
            una("gbooks", ajustes.gbooksClave) { ajustes.gbooksClave = it }
            if (subir.length() > 0) cli.newCall(peticion("$b/api/claves").put(subir.toString().toRequestBody(tipoJson)).build()).execute().close()
        }
    }

    // ── Portadas de libros bajadas de Calibre-Web: son archivos del móvil, así que se suben y se bajan ──
    private val nombrePortada = Regex("[a-f0-9]{20}\\.(jpg|png)")
    private fun carpetaPortadas() = java.io.File(ajustes.carpetaApp, "portadas")

    /** `file:…/portadas/abc.jpg` viaja como `/api/portadas/abc.jpg`; las direcciones de internet, tal cual. */
    private fun portadaParaServidor(p: String?): String? {
        if (p == null || !p.startsWith("file:")) return p
        val n = p.substringAfterLast('/')
        return if (nombrePortada.matches(n)) "/api/portadas/$n" else null
    }

    private suspend fun subirPortadas(b: String) {
        runCatching {
            val archivos = dao.diarioTodo().mapNotNull { m -> m.poster?.takeIf { it.startsWith("file:") }?.substringAfterLast('/') }
                .filter { nombrePortada.matches(it) }.map { java.io.File(carpetaPortadas(), it) }.filter { it.exists() }.associateBy { it.name }
            if (archivos.isEmpty()) return
            val cuerpo = JSONObject().put("nombres", JSONArray(archivos.keys.toList())).toString().toRequestBody(tipoJson)
            val faltan = cli.newCall(peticion("$b/api/portadas/faltan").post(cuerpo).build()).execute().use { r ->
                if (!r.isSuccessful) return
                JSONObject(r.body!!.string()).getJSONArray("faltan")
            }
            for (i in 0 until faltan.length()) {
                val f = archivos[faltan.getString(i)] ?: continue
                val tipo = if (f.name.endsWith(".png")) "image/png" else "image/jpeg"
                cli.newCall(peticion("$b/api/portadas/${f.name}").put(f.readBytes().toRequestBody(tipo.toMediaType())).build()).execute().close()
            }
        }
    }

    private fun bajarPortada(b: String, ruta: String): String? {
        val n = ruta.substringAfterLast('/')
        if (!ruta.startsWith("/api/portadas/") || !nombrePortada.matches(n)) return null
        val f = java.io.File(carpetaPortadas().apply { mkdirs() }, n)
        if (f.exists()) return f.toURI().toString()
        return runCatching {
            cli.newCall(peticion("$b$ruta").build()).execute().use { r -> if (!r.isSuccessful) null else { f.writeBytes(r.body!!.bytes()); f.toURI().toString() } }
        }.getOrNull()
    }

    // ── La foto de lo que hay en el móvil ──
    private class Foto(val json: JSONObject, val podcasts: Map<String, Podcast>, val episodios: Map<String, Episode>, val diario: Map<String, MediaItemDiario>,
        val listas: Map<String, PodcastList>, val notas: Map<String, Int>)

    private fun claveEp(feed: String, guid: String) = "$feed\u0001$guid"
    private fun clave(tipo: String, tmdb: Long, titulo: String, autor: String, anio: Int) =
        if (tmdb > 0) "$tipo:$tmdb" else "$tipo:${titulo.trim().lowercase()}|${autor.trim().lowercase()}|${if (tipo == "book") "" else anio.toString()}"
    private fun clave(m: MediaItemDiario) = clave(m.tipo, m.tmdbId, m.titulo, m.autor, m.anio)
    private fun clave(o: JSONObject) = clave(o.optString("tipo"), o.optLong("tmdbId"), o.optString("titulo"), o.optString("autor"), o.optInt("anio"))

    private suspend fun foto(): Foto {
        val pods = dao.podcastsNow()
        val porId = pods.associateBy { it.id }
        val estados = dao.episodesWithState().mapNotNull { e -> porId[e.podcastId]?.let { claveEp(it.feedUrl, e.guid) to e } }.toMap()
        val listas = dao.listsNow()
        val miembros = dao.allListPodcasts()
        val diario = dao.diarioTodo()
        val notas = dao.musicRatedNow(1).filterNot { esDelMovil(it.id) }

        val escucha = JSONArray()
        for (t in dao.allListenTime()) {
            val e = dao.episode(t.episodeId) ?: continue
            val feed = porId[e.podcastId]?.feedUrl ?: continue
            escucha.put(JSONObject().put("feed", feed).put("guid", e.guid).put("day", LocalDate.ofEpochDay(t.day).toString()).put("ms", t.ms))
        }
        val terminados = JSONArray()
        for (c in dao.allCompletions()) {
            val e = dao.episode(c.episodeId) ?: continue
            val feed = porId[e.podcastId]?.feedUrl ?: continue
            terminados.put(JSONObject().put("feed", feed).put("guid", e.guid).put("at", c.at))
        }
        val json = JSONObject()
            .put("podcasts", JSONArray(pods.map { JSONObject().put("feed", it.feedUrl).put("title", it.title).put("inNews", it.inNews) }))
            .put("listas", JSONArray(listas.map { l -> JSONObject().put("nombre", l.name).put("feeds", JSONArray(miembros.filter { it.listId == l.id }.mapNotNull { porId[it.podcastId]?.feedUrl }.sorted())) }))
            .put("episodios", JSONArray(estados.map { (_, e) ->
                JSONObject().put("feed", porId[e.podcastId]!!.feedUrl).put("guid", e.guid).put("pos", e.positionMs).put("played", e.played).put("liked", e.liked)
                    .put("isNew", e.isNew).put("listenedAt", e.listenedAt).put("nota", e.rating).put("cambiado", e.changedAt)
            }))
            .put("diario", JSONArray(diario.map { m ->
                JSONObject().put("tipo", m.tipo).put("tmdbId", m.tmdbId).put("titulo", m.titulo).put("anio", m.anio).put("poster", portadaParaServidor(m.poster) ?: JSONObject.NULL)
                    .put("sinopsis", m.sinopsis).put("estado", m.estado).put("nota", m.nota).put("comentario", m.comentario).put("vistoEn", m.vistoEn)
                    .put("eps", JSONArray(m.capitulos.sorted())).put("totalEps", m.totalEps).put("liked", m.liked).put("estreno", m.estreno)
                    .put("epsFechas", JSONObject(m.fechas.mapValues { it.value })).put("revistas", JSONArray(m.volverAVer)).put("autor", m.autor).put("extId", m.extId)
                    .put("cambiado", m.updatedAt)
            }))
            .put("escucha", escucha)
            .put("terminados", terminados)
            .put("musicaEscuchas", JSONArray(dao.musicListensDesde(0).filterNot { it.songId.startsWith("sp:") || it.songId.startsWith("nd:") || esDelMovil(it.songId) }.map { JSONObject().put("id", it.songId).put("title", it.titulo).put("artist", it.artista).put("at", it.at) }))
            .put("musicaNotas", JSONArray(notas.map { JSONObject().put("id", it.id).put("nota", it.rating).put("title", it.titulo).put("artist", it.artista).put("album", it.album) }))
        return Foto(json, pods.associateBy { it.feedUrl }, estados, diario.associateBy { clave(it) }, listas.associateBy { it.name }, notas.associate { it.id to it.rating })
    }

    private fun lista(o: JSONObject, k: String): List<JSONObject> = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()

    private suspend fun hacer() {
        val b = base(ajustes.sincroUrlCasa, ajustes.sincroUrlFuera)
        sincronizarClaves(b)
        sincronizarNotas(b)
        subirPortadas(b)
        val f = foto()
        val peticion = JSONObject().put("dispositivo", ajustes.sincroDispositivo).put("rev", ajustes.sincroRev).put("estado", f.json)
        if (ajustes.sincroDesconocidos.isNotBlank()) peticion.put("desconocidos", JSONObject(ajustes.sincroDesconocidos))
        val req = Request.Builder().url("$b/api/sync").header("Cookie", "mementos_sesion=${ajustes.sincroToken}").header("x-mementos", "1")
            .post(peticion.toString().toRequestBody(tipoJson)).build()
        val res = cli.newCall(req).execute().use { r ->
            if (r.code == 401) { ajustes.sincroToken = ""; throw SincroError("La sesión ha caducado: vuelve a conectar") }
            if (r.code == 404) throw SincroError("El servidor es antiguo: actualízalo para sincronizar")
            if (!r.isSuccessful) throw SincroError("El servidor respondió ${r.code}")
            JSONObject(r.body!!.string())
        }
        val desconocidos = aplicar(b, f, res.getJSONObject("estado"))
        ajustes.sincroDesconocidos = desconocidos.toString()
        ajustes.sincroRev = res.getLong("rev")
        sincronizarSpotify(b)
        sincronizarCola(b)
        sincronizarColaMusica(b)
        dao.quitarRepetidas()
    }

    // ── Historial importado de Spotify: son decenas de miles de líneas, así que solo viajan si no coinciden. Solo suma ──
    private suspend fun sincronizarSpotify(b: String) {
        runCatching {
            val r = cli.newCall(peticion("$b/api/spotify/resumen").build()).execute().use { if (!it.isSuccessful) return; JSONObject(it.body!!.string()) }
            val mias = dao.spotifyListens()
            if (r.optInt("n") == mias.size && r.optLong("s") == mias.sumOf { it.at / 1000 }) return
            val j = cli.newCall(peticion("$b/api/spotify/listens").build()).execute().use { if (!it.isSuccessful) return; JSONObject(it.body!!.string()) }
            val suyas = lista(j, "listens").map {
                MusicListen(songId = it.optString("id"), titulo = it.optString("title"), artista = it.optString("artist"), at = it.optLong("at"), album = it.optString("album"), ms = it.optLong("ms"))
            }
            Spotify.guardar(dao, suyas.filter { (it.songId.startsWith("sp:") || it.songId.startsWith("nd:")) && it.at > 0 })
            val tiene = suyas.mapTo(HashSet()) { "${it.songId}\u0001${it.at}" }
            val faltan = mias.filterNot { "${it.songId}\u0001${it.at}" in tiene }
            if (faltan.isNotEmpty()) {
                val cuerpo = JSONObject().put("listens", JSONArray(faltan.map {
                    JSONObject().put("id", it.songId).put("title", it.titulo).put("artist", it.artista).put("album", it.album).put("at", it.at).put("ms", it.ms)
                })).toString().toRequestBody(tipoJson)
                cli.newCall(peticion("$b/api/spotify/listens").post(cuerpo).build()).execute().close()
            }
        }
    }

    // ── La cola de podcasts: viaja aparte y gana el último cambio ──
    private val colaPrefs get() = ajustes.prefsCola

    /** Cuando cambia la cola (o empieza a sonar algo): solo se manda ella, sin esperar a la sincronización completa. */
    /** Al escribir la nota de un día se manda ya, sin esperar a la siguiente sincronización. */
    suspend fun sincronizarSoloNotas() {
        if (!conectado) return
        cerrojo.withLock { runCatching { withContext(Dispatchers.IO) { sincronizarNotas(base(ajustes.sincroUrlCasa, ajustes.sincroUrlFuera)) } } }
    }

    suspend fun sincronizarSoloCola() {
        if (!conectado) return
        cerrojo.withLock { runCatching { withContext(Dispatchers.IO) { val b = base(ajustes.sincroUrlCasa, ajustes.sincroUrlFuera); sincronizarCola(b); sincronizarColaMusica(b) } } }
    }

    private suspend fun sincronizarCola(b: String) {
        runCatching {
            val feeds = dao.podcastsNow().associate { it.id to it.feedUrl }
            val at = ColaGuardada.at(colaPrefs)
            val items = JSONArray()
            for (id in ColaGuardada.visibles(colaPrefs)) {
                val e = dao.episode(id) ?: continue
                items.put(JSONObject().put("feed", feeds[e.podcastId] ?: continue).put("guid", e.guid))
            }
            val cuerpo = JSONObject().put("at", at).put("items", items).toString().toRequestBody(tipoJson)
            val res = cli.newCall(peticion("$b/api/cola").post(cuerpo).build()).execute().use { r -> if (!r.isSuccessful) return; JSONObject(r.body!!.string()) }
            val suya = res.optLong("at")
            // Si mientras tanto ha cambiado aquí, se queda lo de aquí
            if (suya <= at || ColaGuardada.at(colaPrefs) != at) return
            val l = lista(res, "items")
            val porFeed = dao.podcastsNow().associate { it.feedUrl to it.id }
            val ids = l.mapNotNull { o -> porFeed[o.optString("feed")]?.let { dao.episodeByGuid(it, o.optString("guid"))?.id } }
            // Si no conozco ninguno (aún no se han actualizado esos podcasts), se reintenta la próxima vez
            if (ids.isEmpty() && l.isNotEmpty()) return
            val cargar = repo.colaRemota
            if (cargar != null) cargar(ids, suya)
            // Con el reproductor sin arrancar solo se guarda, salvo que aquí haya música más reciente
            else if (colaPrefs.getString("ultimoTipo", null) != "musica" || ColaGuardada.musicaAt(colaPrefs) < suya) ColaGuardada.poner(colaPrefs, ids, suya)
        }
    }

    private suspend fun sincronizarColaMusica(b: String) {
        runCatching {
            val antes = ColaGuardada.musicaAt(colaPrefs)
            val at = ColaGuardada.musicaAtEnvio(colaPrefs)
            val todas = ColaGuardada.musicaCola(colaPrefs)
            val mias = todas.filterNot { esDelMovil(it.id) }
            val idxMio = todas.take(colaPrefs.getInt("musicaIdx", 0)).count { !esDelMovil(it.id) }.coerceAtMost((mias.size - 1).coerceAtLeast(0))
            val cuerpo = JSONObject().put("at", at).put("canciones", JSONArray(mias.map { it.aJson() }))
                .put("idx", idxMio).put("pos", colaPrefs.getLong("musicaPos", 0)).toString().toRequestBody(tipoJson)
            // Un servidor antiguo no tiene esta ruta: se deja para cuando se actualice
            val res = cli.newCall(peticion("$b/api/cola/musica").post(cuerpo).build()).execute().use { r -> if (!r.isSuccessful) return; JSONObject(r.body!!.string()) }
            val suya = res.optLong("at")
            if (suya <= at || ColaGuardada.musicaAt(colaPrefs) != antes) return
            val canciones = lista(res, "canciones").map { cancionDeJson(it) }.filter { it.id.isNotBlank() }
            val idx = res.optInt("idx")
            val pos = res.optLong("pos")
            val cargar = repo.colaMusicaRemota
            if (cargar != null) cargar(canciones, idx, pos, suya)
            // Con el reproductor sin arrancar solo se guarda, salvo que aquí haya un podcast más reciente
            else if (colaPrefs.getString("ultimoTipo", null) != "podcast" || ColaGuardada.at(colaPrefs) < suya) ColaGuardada.ponerMusica(colaPrefs, canciones, idx, pos, suya)
        }
    }

    private suspend fun aplicar(base: String, f: Foto, r: JSONObject): JSONObject {
        val sinPodcasts = JSONArray()
        val sinEpisodios = JSONArray()
        // 1) Suscripciones
        val pods = lista(r, "podcasts").associateBy { it.getString("feed") }
        for ((feed, o) in pods) {
            val ya = f.podcasts[feed]
            if (ya == null) {
                val id = runCatching { repo.addFeed(feed) }.getOrNull()
                if (id == null) sinPodcasts.put(feed) else dao.setInNews(id, o.optBoolean("inNews", true))
            } else if (ya.inNews != o.optBoolean("inNews", true)) repo.setInNews(ya.id, o.optBoolean("inNews", true))
        }
        for ((feed, p) in f.podcasts) if (feed !in pods) repo.removePodcast(p.id)
        val ids = dao.podcastsNow().associate { it.feedUrl to it.id }

        // 2) Listas
        val listas = lista(r, "listas").associateBy { it.getString("nombre") }
        val actuales = dao.listsNow().associateBy { it.name }
        for ((nombre, o) in listas) {
            val id = actuales[nombre]?.id ?: repo.createList(nombre)
            val quiero = o.getJSONArray("feeds").let { a -> (0 until a.length()).mapNotNull { ids[a.getString(it)] } }.toSet()
            val hay = dao.allListPodcasts().filter { it.listId == id }.map { it.podcastId }.toSet()
            (hay - quiero).forEach { dao.removeFromList(id, it) }
            dao.addToList((quiero - hay).map { ListPodcast(id, it) })
        }
        for ((nombre, l) in f.listas) if (nombre !in listas) repo.deleteList(l.id)

        // 3) Episodios (solo si aquí siguen como cuando se mandaron)
        val eps = lista(r, "episodios").associateBy { claveEp(it.getString("feed"), it.getString("guid")) }
        for (k in eps.keys + f.episodios.keys) {
            val o = eps[k]
            val (feed, guid) = k.split('\u0001', limit = 2).let { it[0] to it[1] }
            val pid = ids[feed]
            val actual = pid?.let { dao.episodeByGuid(it, guid) }
            if (actual == null) { if (o != null) sinEpisodios.put(k); continue }
            val antes = f.episodios[k]
            val pos = o?.optLong("pos") ?: 0; val oido = o?.optBoolean("played") ?: false; val gusta = o?.optBoolean("liked") ?: false
            val nuevo = o?.optBoolean("isNew") ?: false; val fecha = o?.optLong("listenedAt") ?: 0; val nota = o?.optInt("nota") ?: 0
            if (actual.positionMs == pos && actual.played == oido && actual.liked == gusta && actual.isNew == nuevo && actual.listenedAt == fecha && actual.rating == nota) continue
            val tocado = if (antes == null) actual.positionMs > 0 || actual.played || actual.liked || actual.rating > 0
            else actual.positionMs != antes.positionMs || actual.played != antes.played || actual.liked != antes.liked || actual.rating != antes.rating
            // Lo que no se aplica (porque suena o ha cambiado mientras tanto) se avisa: así la próxima vez no pisa lo del servidor
            val enMarcha = actual.id == repo.playingId && repo.sonandoDesde > 0 && android.os.SystemClock.elapsedRealtime() - repo.sonandoDesde > 10_000
            val cambiadoAqui = if (actual.id == repo.playingId && antes != null)
                kotlin.math.abs(actual.positionMs - antes.positionMs) > 15_000 || actual.played != antes.played || actual.liked != antes.liked || actual.rating != antes.rating
            else tocado
            if (cambiadoAqui || enMarcha) { sinEpisodios.put(k); continue }
            dao.sincroEpisodio(actual.id, pos, oido, gusta, nuevo, fecha, nota, o?.optLong("cambiado") ?: System.currentTimeMillis())
            if (actual.id == repo.playingId && pos != actual.positionMs) repo.alCambiarPosicion?.invoke(actual.id, if (oido) 0 else pos)
        }

        // 4) Diario
        val fichas = lista(r, "diario").associateBy { clave(it) }
        val ahora = dao.diarioTodo().associateBy { clave(it) }
        for ((k, o) in fichas) {
            val ya = ahora[k]
            val antes = f.diario[k]
            if (ya != antes) continue // cambiado o creado mientras se sincronizaba: la próxima vez
            val capitulos = o.optJSONArray("eps")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
            val fechas = o.optJSONObject("epsFechas")?.let { x -> x.keys().asSequence().associateWith { x.optLong(it) } }.orEmpty()
            val nueva = MediaItemDiario(
                id = ya?.id ?: 0, tipo = o.getString("tipo"), tmdbId = o.optLong("tmdbId"), titulo = o.getString("titulo"), anio = o.optInt("anio"),
                poster = o.optString("poster").takeIf { it.isNotBlank() && it != "null" } ?: ya?.poster,
                sinopsis = o.optString("sinopsis"), estado = o.optString("estado", "pendiente"), nota = o.optInt("nota"), comentario = o.optString("comentario"),
                vistoEn = o.optLong("vistoEn"), eps = capitulos.joinToString(","), totalEps = o.optInt("totalEps"),
                updatedAt = o.optLong("cambiado").takeIf { it > 0 } ?: System.currentTimeMillis(),
                liked = o.optBoolean("liked"), estreno = o.optString("estreno"), epsFechas = fechasATexto(fechas),
                revistas = o.optJSONArray("revistas")?.let { a -> (0 until a.length()).map { a.getLong(it) }.joinToString(",") }.orEmpty(),
                autor = o.optString("autor"), extId = o.optString("extId"),
            )
            // Las portadas guardadas en el servidor (/api/portadas/…) se bajan al móvil, con el mismo nombre
            val p = nueva.poster
            val limpia = if (p != null && (p.startsWith("/api/") || p.startsWith("file:"))) nueva.copy(poster = bajarPortada(base, p) ?: ya?.poster) else nueva
            if (ya == null) dao.diarioInsert(limpia) else if (limpia != ya) dao.diarioUpdate(limpia)
        }
        for ((k, m) in f.diario) if (k !in fichas && ahora[k] == m) dao.diarioBorrar(m.id)

        // 5) Lo que se suma: tiempo, terminados, escuchas de música
        for (o in lista(r, "escucha")) {
            val pid = ids[o.getString("feed")] ?: continue
            val e = dao.episodeByGuid(pid, o.getString("guid")) ?: continue
            val dia = runCatching { LocalDate.parse(o.getString("day")).toEpochDay() }.getOrNull() ?: continue
            dao.putListenTime(ListenTime(dia, e.id, pid, o.getLong("ms")))
        }
        for (o in lista(r, "terminados")) {
            val pid = ids[o.getString("feed")] ?: continue
            val e = dao.episodeByGuid(pid, o.getString("guid")) ?: continue
            val at = o.getLong("at")
            if (dao.completionExists(e.id, at) == 0) dao.insertCompletion(Completion(episodeId = e.id, podcastId = pid, at = at))
        }
        for (o in lista(r, "musicaEscuchas")) {
            val id = o.optString("id"); val at = o.optLong("at")
            if (id.isNotBlank() && at > 0 && dao.musicListenExiste(id, at) == 0) dao.insertMusicListen(MusicListen(songId = id, titulo = o.optString("title"), artista = o.optString("artist"), at = at))
        }
        // 6) Notas de canciones
        val notas = lista(r, "musicaNotas").associateBy { it.getString("id") }
        for ((id, o) in notas) if (f.notas[id] != o.getInt("nota")) {
            dao.insertMusicSong(MusicSong(id = id, titulo = o.optString("title"), artista = o.optString("artist"), album = o.optString("album")))
            dao.setMusicRating(id, o.getInt("nota"))
        }
        for (id in f.notas.keys) if (id !in notas) dao.setMusicRating(id, 0)

        repo.cleanDownloads()
        return JSONObject().put("podcasts", sinPodcasts).put("episodios", sinEpisodios)
    }
}
