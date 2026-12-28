package es.dagarin.mementos.data

import android.content.Context
import es.dagarin.mementos.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * Los datos de la pantalla Mementos, sacados del propio móvil (sin servidor). Mismo formato que `GET /api/mementos/datos`;
 * las cifras las calcula la página (web/src/mementos/calculo.ts). Lo que se pide a TMDB y al servidor de música se guarda una vez.
 */
class MementosDatos(private val ctx: Context) {
    /** Lo más que se espera a la red por carátulas antes de enseñar lo que haya. */
    private val PLAZO_MUSICA = 8_000L
    private val app get() = ctx.app
    private val fichero get() = File(ctx.filesDir, "mementos-extra.json")
    /** Lo ya consultado, común a todas las pantallas: la búsqueda por detrás sigue aunque se salga de Mementos. */
    private val guardado: JSONObject by lazy { synchronized(Companion) { comun ?: runCatching { JSONObject(fichero.readText()) }.getOrDefault(JSONObject()).also { comun = it } } }

    private companion object {
        var comun: JSONObject? = null
        val rellenando = java.util.concurrent.atomic.AtomicBoolean(false)
    }

    private fun guardar() = synchronized(guardado) { runCatching { fichero.writeText(guardado.toString()) } }

    /** Apple solo admite unas 20 consultas por minuto: lo que falta se completa por detrás y sale la próxima vez que se abra. */
    private fun rellenar(faltan: List<Pair<String, String>>) {
        if (faltan.isEmpty() || !rellenando.compareAndSet(false, true)) return
        app.ambito.launch(Dispatchers.IO) {
            var fallos = 0
            var consultas = 0
            try {
                for ((artista, album) in faltan) {
                    val apple = java.util.concurrent.atomic.AtomicInteger(1)
                    fallos = if (disco(artista, album, apple) == null) fallos + 1 else 0
                    if (fallos >= 5) break // Apple o la red no responden: otro día
                    if (apple.get() < 1) {
                        if (++consultas % 10 == 0) guardar()
                        kotlinx.coroutines.delay(3_500)
                    }
                }
            } finally {
                guardar()
                rellenando.set(false)
            }
        }
    }

    private suspend fun extra(clave: String, pedir: suspend () -> JSONObject): JSONObject? {
        // Las carátulas de disco del servidor de música cambian si se reorganiza: se vuelven a mirar a diario
        synchronized(guardado) { guardado.optJSONObject(clave) }?.let {
            val dias = if (it.optString("caratula").startsWith("sub:")) 1L else 30L
            if (System.currentTimeMillis() - it.optLong("_en") < dias * 86_400_000) return it
        }
        val v = runCatching { pedir() }.getOrNull() ?: return synchronized(guardado) { guardado.optJSONObject(clave) }
        v.put("_en", System.currentTimeMillis())
        synchronized(guardado) { guardado.put(clave, v) }
        return v
    }

    private fun nombres(a: JSONArray?, max: Int = 20) = JSONArray((0 until minOf(a?.length() ?: 0, max)).map { a!!.getJSONObject(it).optString("name") }.filter { it.isNotBlank() })

    private suspend fun fichaTmdb(tipo: String, id: Long) = extra("ficha:$tipo:$id") {
        val j = app.tmdb.crudo("/$tipo/$id", mapOf("append_to_response" to if (tipo == "tv") "aggregate_credits" else "credits"))
        val duracion = if (tipo == "movie") j.optInt("runtime")
        else j.optJSONArray("episode_run_time")?.optInt(0)?.takeIf { it > 0 } ?: j.optJSONObject("last_episode_to_air")?.optInt("runtime") ?: 0
        JSONObject().put("generos", nombres(j.optJSONArray("genres"))).put("duracion", duracion)
            .put("reparto", nombres(j.optJSONObject(if (tipo == "tv") "aggregate_credits" else "credits")?.optJSONArray("cast"), 8))
            .put("presupuesto", j.optLong("budget")).put("recaudacion", j.optLong("revenue"))
            .put("tituloOriginal", j.optString(if (tipo == "tv") "original_name" else "original_title"))
    }

    private suspend fun temporada(id: Long, n: Int) = extra("temp:$id:$n") {
        val l = app.tmdb.temporada(id, n)
        JSONObject().put("emision", JSONObject(l.associate { "${n}x${it.n}" to it.fecha }))
    }

    private suspend fun cancion(id: String) = extra("cancion:$id") {
        val s = app.musica.cancionCruda(id)
        JSONObject().put("segundos", s.optInt("duration")).put("genero", s.optString("genre")).put("album", s.optString("album")).put("caratula", s.optString("coverArt"))
    }

    /** Carátula y género de un disco escuchado en Spotify: primero el servidor de música y, si no está, Apple. */
    private suspend fun disco(artista: String, album: String, apple: java.util.concurrent.atomic.AtomicInteger, nuevas: java.util.concurrent.atomic.AtomicInteger? = null, plazo: Long = Long.MAX_VALUE): JSONObject? = extra("sp-disco:$artista|$album") {
        check(System.currentTimeMillis() < plazo && (nuevas == null || nuevas.getAndDecrement() > 0)) { "Otro día" }
        fun llano(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).filter { it in 'a'..'z' || it in '0'..'9' }
        if (app.ajustes.musica.configurado) {
            val a = runCatching { app.musica.disco(artista, album) { llano(it) } }.getOrNull()
            if (a != null) return@extra a
        }
        // Apple limita las consultas: unas pocas cada vez, el resto la próxima
        check(apple.getAndDecrement() > 0) { "Otro día" }
        val u = android.net.Uri.parse("https://itunes.apple.com/search").buildUpon()
            .appendQueryParameter("term", "$artista $album").appendQueryParameter("entity", "album").appendQueryParameter("country", "es").appendQueryParameter("limit", "5").build()
        val c = java.net.URL(u.toString()).openConnection().apply { connectTimeout = 5_000; readTimeout = 8_000 }
        val l = JSONObject(c.getInputStream().use { it.readBytes().toString(Charsets.UTF_8) }).optJSONArray("results") ?: JSONArray()
        val todos = (0 until l.length()).map { l.getJSONObject(it) }
        val a = todos.firstOrNull { llano(it.optString("artistName")) == llano(artista) } ?: todos.firstOrNull()
        JSONObject().put("caratula", a?.optString("artworkUrl100").orEmpty().replace("100x100bb", "600x600bb")).put("genero", a?.optString("primaryGenreName").orEmpty())
    }

    private fun sinTildes(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).filter { it in 'a'..'z' || it in '0'..'9' }

    /** Páginas de un libro: por su ISBN si lo tiene y, si no, por título y autor. 0 = no se sabe. */
    private suspend fun paginas(titulo: String, autor: String, extId: String): Int = extra("paginas:$extId|$titulo|$autor") {
        val api = app.libros
        val isbn = if (extId.startsWith("isbn:")) extId.removePrefix("isbn:") else ""
        var n = if (isbn.isNotEmpty()) api.buscar(isbn).firstOrNull { it.paginas > 0 }?.paginas ?: 0 else 0
        if (n == 0) n = api.buscar("$titulo $autor").firstOrNull { it.paginas > 0 && sinTildes(it.titulo).startsWith(sinTildes(titulo)) }?.paginas ?: 0
        JSONObject().put("n", n)
    }?.optInt("n") ?: 0

    /** La categoría que declara el podcast en la cabecera de su feed (antes del primer episodio). */
    private suspend fun categoria(feed: String): String = extra("categoria:$feed") {
        val c = java.net.URL(feed).openConnection().apply { connectTimeout = 5_000; readTimeout = 8_000; setRequestProperty("User-Agent", "Mementos (podcast)") }
        val cabecera = StringBuilder()
        c.getInputStream().reader().use { r ->
            val buf = CharArray(8192)
            while (cabecera.length < 300_000 && !cabecera.contains("<item")) { val n = r.read(buf); if (n < 0) break; cabecera.append(buf, 0, n) }
        }
        val texto = cabecera.toString().substringBefore("<item")
        val m = Regex("<itunes:category[^>]*?\\stext\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(texto)
        JSONObject().put("c", m?.groupValues?.get(1)?.replace("&amp;", "&")?.trim().orEmpty())
    }?.optString("c").orEmpty()

    /** La de la biblioteca que es esa canción: la del mismo disco si está; si no, cualquiera con carátula. */
    private fun enBiblioteca(mapa: Map<String, List<Cancion>>, m: MusicListen): Cancion? {
        val l = mapa[Casar.clave(m.artista, m.titulo)] ?: (if (m.album.isBlank()) null else mapa[Casar.claveEnDisco(m.album, m.titulo)]) ?: return null
        return l.firstOrNull { it.caratula != null && it.album.equals(m.album, ignoreCase = true) } ?: l.firstOrNull { it.caratula != null }
    }

    /** La carátula que cada canción tiene ahora en el servidor de música. Manda sobre cualquiera guardada de antes. */
    private fun actuales(mios: Map<String, List<Cancion>>): Map<String, String> =
        mios.values.flatten().mapNotNull { c -> c.caratula?.takeIf { it.isNotBlank() && !esDelMovil(c.id) }?.let { c.id to it } }.toMap()

    /**
     * El servidor de música puede cambiar el identificador de una canción (al reorganizar la biblioteca). Lo apuntado con el
     * antiguo, y lo guardado sobre él, ya no vale: se busca la misma por artista y título. `null` = el identificador sigue valiendo.
     */
    private fun relevo(mios: Map<String, List<Cancion>>): (MusicListen) -> Cancion? {
        val vivas = mios.values.flatten().mapTo(HashSet()) { it.id }
        return { m -> if (vivas.isEmpty() || m.songId.startsWith("sp:") || esDelMovil(m.songId) || m.songId in vivas) null else enBiblioteca(mios, m) }
    }

    /** Carátula de cada canción escuchada (para el calendario): la del móvil, la apuntada, la del servidor de música o, en Spotify, la del disco. */
    suspend fun caratulas(escuchas: List<MusicListen>): Map<String, String> = withContext(Dispatchers.IO) {
        val unicas = escuchas.distinctBy { it.songId }
        val apuntadas = unicas.map { it.songId }.chunked(500).flatMap { app.repo.dao.musicSongs(it) }.associateBy { it.id }
        val permiso = Semaphore(4)
        val apple = java.util.concurrent.atomic.AtomicInteger(6)
        val fallos = java.util.concurrent.atomic.AtomicInteger(0)
        val mios = if (unicas.isNotEmpty()) app.musica.bibliotecaPorTitulo() else emptyMap()
        val cambiada = relevo(mios)
        val hoy = actuales(mios)
        val salida = coroutineScope {
            // Lo de Spotify se cruza sin red: va todo. Lo demás pregunta al servidor de música, con tope
            (unicas.filter { it.songId.startsWith("sp:") } + unicas.filter { !it.songId.startsWith("sp:") }.take(200)).map { m ->
                async {
                    permiso.withPermit {
                        val id = m.songId
                        val arte: String? = (hoy[id] ?: cambiada(m)?.caratula)?.let { app.musica.caratula(it, 300) } ?: when {
                            esDelMovil(id) -> app.local.indice.value.porId[id]?.let { app.local.cancion(it).caratula }?.let { app.musica.caratula(it, 300) }
                            id.startsWith("sp:") -> enBiblioteca(mios, m)?.let { app.musica.caratula(it.caratula, 300) } ?: if (m.album.isBlank()) null else disco(m.artista, m.album, apple)?.optString("caratula")?.ifBlank { null }
                                ?.let { if (it.startsWith("sub:")) app.musica.caratula(it.removePrefix("sub:"), 300) else it }
                            else -> (apuntadas[id]?.caratula
                                ?: (if (app.ajustes.musica.configurado && fallos.get() < 8) cancion(id).also { if (it == null) fallos.incrementAndGet() } else synchronized(guardado) { guardado.optJSONObject("cancion:$id") })
                                    ?.optString("caratula")?.ifBlank { null })?.let { app.musica.caratula(it, 300) }
                        }
                        id to arte
                    }
                }
            }.awaitAll()
        }
        synchronized(guardado) { runCatching { fichero.writeText(guardado.toString()) } }
        salida.mapNotNull { (id, a) -> a?.let { id to it } }.toMap()
    }

    suspend fun datos(desde: Long, hasta: Long): String = withContext(Dispatchers.IO) {
        val dao = app.repo.dao
        fun en(t: Long) = t in desde until hasta
        val pods = dao.podcastsNow()
        val porId = pods.associateBy { it.id }

        val terminados = JSONArray()
        for (c in dao.allCompletions()) {
            val e = dao.episode(c.episodeId) ?: continue
            val p = porId[e.podcastId] ?: continue
            terminados.put(JSONObject().put("epId", c.episodeId).put("feed", p.feedUrl).put("titulo", e.title).put("at", c.at).put("publicado", e.pubDate).put("imagen", e.imageUrl ?: JSONObject.NULL))
        }
        val escucha = JSONArray()
        for (t in dao.allListenTime()) {
            val e = dao.episode(t.episodeId) ?: continue
            val p = porId[e.podcastId] ?: continue
            escucha.put(JSONObject().put("feed", p.feedUrl).put("dia", LocalDate.ofEpochDay(t.day).toString()).put("ms", t.ms))
        }

        // Series, películas y libros; a TMDB solo lo que tiene actividad en el periodo
        val diario = dao.diarioTodo()
        val permiso = Semaphore(4)
        val extras = coroutineScope {
            diario.filter { m -> m.tipo != "book" && m.tmdbId > 0 && app.tmdb.configurado && (en(m.vistoEn) || m.volverAVer.any(::en) || m.fechas.values.any(::en)) }
                .take(200).map { m ->
                    async {
                        permiso.withPermit {
                            val x = fichaTmdb(m.tipo, m.tmdbId)?.let { JSONObject(it.toString()) } ?: JSONObject()
                            if (m.tipo == "tv") {
                                val emision = JSONObject()
                                for (n in m.fechas.filterValues(::en).keys.mapNotNull { it.substringBefore('x').toIntOrNull() }.toSet()) {
                                    val t = temporada(m.tmdbId, n)?.optJSONObject("emision") ?: continue
                                    t.keys().forEach { emision.put(it, t.getString(it)) }
                                }
                                x.put("emision", emision)
                            }
                            m.id to x
                        }
                    }
                }.awaitAll().toMap()
        }
        val paginas = diario.filter { it.tipo == "book" && it.estado == "visto" && (en(it.vistoEn) || it.volverAVer.any(::en)) }
            .take(30).associate { it.id to paginas(it.titulo, it.autor, it.extId) }
        val fichas = JSONArray(diario.map { m ->
            val o = extras[m.id] ?: JSONObject()
            val poster = m.poster?.let { if (it.startsWith("/")) "file://$it" else it }
            o.put("id", m.id).put("tipo", m.tipo).put("titulo", m.titulo).put("anio", m.anio).put("poster", poster ?: JSONObject.NULL).put("estado", m.estado).put("nota", m.nota)
                .put("vistoEn", m.vistoEn).put("epsFechas", JSONObject(m.fechas.mapValues { it.value })).put("revistas", JSONArray(m.volverAVer)).put("autor", m.autor)
                .put("estreno", m.estreno).put("updatedAt", m.updatedAt)
            paginas[m.id]?.takeIf { it > 0 }?.let { o.put("paginas", it) }
            o
        })

        // Música. Puede haber más de cien mil escuchas (historial de Spotify): enteras solo van las del periodo y las del año
        // anterior; de lo más antiguo basta un resumen por artista. Y nada de esperar a la red: lo que no llegue a tiempo, otro día.
        val todas = dao.musicListensDesde(0).map { it.copy(songId = it.songId.removePrefix("nd:")) }
        val escuchas = todas.filter { it.at >= desde - 370L * 86_400_000 && it.at < hasta }
        val plazo = System.currentTimeMillis() + PLAZO_MUSICA
        fun aTiempo() = System.currentTimeMillis() < plazo
        val indice = if (escuchas.isEmpty()) null else app.ambito.async { app.musica.bibliotecaPorTitulo() }
        val mios = indice?.let { kotlinx.coroutines.withTimeoutOrNull(PLAZO_MUSICA) { runCatching { it.await() }.getOrNull() } }.orEmpty()
        val halladas = HashMap<Triple<String, String, String>, java.util.Optional<Cancion>>()
        fun mia(m: MusicListen) = halladas.getOrPut(Triple(m.artista, m.titulo, m.album)) { java.util.Optional.ofNullable(enBiblioteca(mios, m)) }.orElse(null)

        val cambiada = relevo(mios)
        val hoy = actuales(mios)
        val relevos = HashMap<String, Cancion?>()
        fun nueva(m: MusicListen): Cancion? = if (relevos.containsKey(m.songId)) relevos[m.songId] else cambiada(m).also { relevos[m.songId] = it }
        val ids = escuchas.asReversed().filter { en(it.at) && !it.songId.startsWith("sp:") && nueva(it) == null }.map { it.songId }.distinct()
        val canciones = coroutineScope {
            val fallos = java.util.concurrent.atomic.AtomicInteger(0)
            ids.map { id ->
                async {
                    permiso.withPermit {
                        val x = if (esDelMovil(id)) app.local.indice.value.porId[id]?.let { s ->
                            JSONObject().put("segundos", s.segundos).put("genero", "").put("album", s.album).put("caratula", app.local.cancion(s).caratula.orEmpty())
                        } else if (app.ajustes.musica.configurado && fallos.get() < 8 && aTiempo()) cancion(id).also { if (it == null) fallos.incrementAndGet() }
                        else synchronized(guardado) { guardado.optJSONObject("cancion:$id") }
                        id to x
                    }
                }
            }.awaitAll().toMap()
        }
        val locales = ids.chunked(500).flatMap { dao.musicSongs(it) }.associateBy { it.id }
        fun suArte(m: MusicListen) = hoy[m.songId] ?: nueva(m)?.caratula ?: canciones[m.songId]?.optString("caratula")?.ifBlank { null } ?: locales[m.songId]?.caratula ?: mia(m)?.caratula
        // Lo que sigue sin carátula (Spotify, o canciones que ya no tienen ese id): por disco, empezando por lo más escuchado
        val porDisco = escuchas.filter { en(it.at) && it.album.isNotBlank() && suArte(it) == null }
            .groupingBy { it.artista to it.album }.eachCount().entries.sortedByDescending { it.value }
        val apple = java.util.concurrent.atomic.AtomicInteger(18)
        val nuevas = java.util.concurrent.atomic.AtomicInteger(80)
        val discos = coroutineScope {
            porDisco.map { (k, _) -> async { permiso.withPermit { k to disco(k.first, k.second, apple, nuevas, plazo) } } }.awaitAll().toMap()
        }
        rellenar(porDisco.map { it.key }.filter { discos[it] == null })
        val direcciones = HashMap<String, String?>()
        fun direccion(arte: String?) = if (arte == null) null else direcciones.getOrPut(arte) { app.musica.caratula(arte, 400) }
        fun portada(m: MusicListen): String? = direccion(suArte(m))
            ?: discos[m.artista to m.album]?.optString("caratula")?.ifBlank { null }?.let { if (it.startsWith("sub:")) direccion(it.removePrefix("sub:")) else it }
        val musica = JSONArray()
        for (m in escuchas) {
            val c = canciones[m.songId]
            val l = locales[m.songId]
            val relevada = nueva(m)
            musica.put(JSONObject().put("id", relevada?.id ?: m.songId).put("titulo", m.titulo).put("artista", m.artista).put("album", m.album.ifBlank { null } ?: l?.album?.ifBlank { null } ?: c?.optString("album").orEmpty())
                .put("genero", c?.optString("genero")?.ifBlank { null } ?: discos[m.artista to m.album]?.optString("genero").orEmpty()).put("at", m.at)
                .put("segundos", (m.ms / 1000).toInt().takeIf { it > 0 } ?: relevada?.segundos?.takeIf { it > 0 } ?: c?.optInt("segundos")?.takeIf { it > 0 } ?: l?.segundos ?: 0)
                .put("caratula", portada(m) ?: JSONObject.NULL))
        }
        val artistas = JSONArray(todas.groupBy { it.artista }.map { (a, l) ->
            JSONObject().put("artista", a).put("n", l.size).put("primero", l.minOf { it.at }).put("ultimo", l.maxOf { it.at }).put("caratula", direccion(mia(l.last())?.caratula) ?: JSONObject.NULL)
        })

        // De qué va cada podcast escuchado en el periodo
        val oidos = (0 until escucha.length()).map { escucha.getJSONObject(it) }
            .filter { en(LocalDate.parse(it.getString("dia")).atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()) }
            .map { it.getString("feed") }.toSet()
        val temas = coroutineScope { oidos.take(40).map { f -> async { permiso.withPermit { f to categoria(f) } } }.awaitAll().toMap() }

        synchronized(guardado) { runCatching { fichero.writeText(guardado.toString()) } }
        JSONObject()
            .put("podcasts", JSONArray(pods.map { JSONObject().put("id", it.id).put("feed", it.feedUrl).put("titulo", it.title).put("imagen", it.imageUrl ?: JSONObject.NULL).put("categoria", temas[it.feedUrl].orEmpty()) }))
            .put("terminados", terminados).put("escucha", escucha).put("musica", musica).put("artistas", artistas).put("fichas", fichas)
            .put("notas", app.notasDia.textos())
            .toString()
    }
}
