package es.dagarin.mementos.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject

data class Cancion(
    val id: String, val titulo: String, val artista: String, val album: String, val albumId: String?,
    val pista: Int, val anio: Int, val segundos: Int, val caratula: String?,
)
data class AlbumM(val id: String, val nombre: String, val artista: String, val artistaId: String?, val anio: Int, val caratula: String?, val canciones: Int, val segundos: Int, val creado: String = "")
data class ArtistaM(val id: String, val nombre: String, val caratula: String?, val albumes: Int)
/** Una portada del montón de polaroids, con la primera canción de la playlist que la lleva. */
data class PortadaCancion(val caratula: String, val titulo: String, val artista: String)

data class ListaM(val id: String, val nombre: String, val canciones: Int, val segundos: Int, val caratula: String?)
/** La ficha de una canción en JSON, con los mismos nombres que en la web: así viaja en la cola compartida. */
fun Cancion.aJson(): JSONObject = JSONObject().put("id", id).put("titulo", titulo).put("artista", artista).put("album", album)
    .put("albumId", albumId ?: JSONObject.NULL).put("pista", pista).put("anio", anio).put("segundos", segundos).put("caratula", caratula ?: JSONObject.NULL)

fun cancionDeJson(o: JSONObject) = Cancion(
    o.optString("id"), o.optString("titulo"), o.optString("artista"), o.optString("album"), if (o.isNull("albumId")) null else o.optString("albumId").ifEmpty { null },
    o.optInt("pista"), o.optInt("anio"), o.optInt("segundos"), if (o.isNull("caratula")) null else o.optString("caratula").ifEmpty { null },
)

data class ResultadoBusqueda(val artistas: List<ArtistaM>, val albumes: List<AlbumM>, val canciones: List<Cancion>)

/**
 * Biblioteca de música por Subsonic/OpenSubsonic. Elige la dirección de casa (si hay wifi y responde) o la de fuera.
 * La sal es fija (guardada) para que las direcciones de carátulas y audio sean estables y se puedan guardar en caché.
 */
class MusicaApi(private val context: Context, private val ajustes: Ajustes, val local: MusicaLocal) {

    private val prefs = context.getSharedPreferences("musica-api", Context.MODE_PRIVATE)
    private val sal: String get() = prefs.getString("sal", null) ?: Subsonic.sal().also { prefs.edit().putString("sal", it).apply() }
    private var baseElegida: String? = null
    private var baseEn = 0L

    /** Hay servidor de música. */
    val configurado get() = ajustes.musica.configurado
    /** Hay música que enseñar: del servidor, del móvil o de los dos. */
    val hayMusica get() = configurado || local.hay || local.carpeta != null

    private fun red(): ConnectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    /** Wifi o cable (red sin límite de datos). */
    fun enWifi(): Boolean = !red().isActiveNetworkMetered

    private fun urlBase(): String? {
        val c = ajustes.musica
        return baseElegida ?: (c.urlLocal.takeIf { it.isNotBlank() && enWifi() } ?: c.urlExterna.takeIf { it.isNotBlank() } ?: c.urlLocal.takeIf { it.isNotBlank() })
    }

    /** Decide qué dirección usar: la de casa si hay wifi y responde en pocos segundos; si no, la de fuera. */
    private suspend fun resolverBase(): String? = withContext(Dispatchers.IO) {
        val ahora = System.currentTimeMillis()
        if (baseElegida != null && ahora - baseEn < 120_000) return@withContext baseElegida
        val c = ajustes.musica
        val pass = ajustes.musicaPassword
        val opciones = listOfNotNull(
            c.urlLocal.takeIf { it.isNotBlank() && (enWifi() || c.urlExterna.isBlank()) },
            c.urlExterna.takeIf { it.isNotBlank() },
        )
        var elegida: String? = null
        for (o in opciones) {
            val r = Subsonic.ping(Subsonic.cliente(c, if (opciones.size > 1) 3 else c.timeoutSeg), "", o, c.usuario, pass)
            if (r.ok) { elegida = Subsonic.normalizar(o); break }
        }
        baseElegida = elegida ?: urlBaseSinCache(); baseEn = ahora
        baseElegida
    }
    private fun urlBaseSinCache(): String? { val c = ajustes.musica; return (c.urlExterna.ifBlank { c.urlLocal }).takeIf { it.isNotBlank() }?.let { Subsonic.normalizar(it) } }

    private fun url(metodo: String, base: String?, extra: Map<String, String> = emptyMap()): HttpUrl? {
        val c = ajustes.musica
        return Subsonic.urlLlamada(base ?: return null, metodo, c.usuario, ajustes.musicaPassword, sal, extra)
    }

    // ── Listas guardadas en el móvil (para el coche) ──
    private val renovadas = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val porDetras = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    private fun archivoLista(metodo: String, extra: Map<String, String>): java.io.File {
        val c = ajustes.musica
        val clave = listOf(c.usuario, c.urlLocal, c.urlExterna, metodo, extra.toSortedMap().toString()).joinToString("|")
        val h = java.security.MessageDigest.getInstance("SHA-1").digest(clave.toByteArray()).joinToString("") { "%02x".format(it) }
        return java.io.File(context.noBackupFilesDir, "listas").apply { mkdirs() }.resolve("$h.json")
    }

    /** Con [DeLoGuardado] (el coche) contesta lo guardado al momento y lo renueva por detrás; sin él, siempre el servidor. */
    private suspend fun llamar(metodo: String, extra: Map<String, String> = emptyMap(), repetidos: List<Pair<String, String>> = emptyList()): JSONObject {
        if (metodo !in GUARDABLES) return pedir(metodo, extra, repetidos)
        val coche = kotlin.coroutines.coroutineContext[DeLoGuardado.Clave]
        val f = withContext(Dispatchers.IO) { archivoLista(metodo, extra) }
        if (coche != null) {
            val guardada = withContext(Dispatchers.IO) { runCatching { JSONObject(f.readText()) }.getOrNull() }
            if (guardada != null) {
                val ahora = System.currentTimeMillis()
                if (ahora - (renovadas[f.name] ?: 0) > 60_000) {
                    renovadas[f.name] = ahora
                    porDetras.launch {
                        val nueva = runCatching { pedir(metodo, extra, repetidos) }.getOrNull() ?: return@launch
                        if (nueva.toString() == guardada.toString()) return@launch
                        runCatching { f.writeText(nueva.toString()) }
                        albumesSrv = null; artistasSrv = null; listasSrv = null
                        withContext(Dispatchers.Main) { coche.alCambiar() }
                    }
                }
                return guardada
            }
        }
        return pedir(metodo, extra, repetidos).also { r -> withContext(Dispatchers.IO) { runCatching { f.writeText(r.toString()) } } }
    }

    private suspend fun pedir(metodo: String, extra: Map<String, String>, repetidos: List<Pair<String, String>>): JSONObject = withContext(Dispatchers.IO) {
        val u = (url(metodo, resolverBase(), extra) ?: error("Falta configurar el servidor de música"))
            .let { b -> if (repetidos.isEmpty()) b else b.newBuilder().apply { repetidos.forEach { (k, v) -> addQueryParameter(k, v) } }.build() }
        val c = ajustes.musica
        Subsonic.cliente(c).newCall(Request.Builder().url(u).header("Accept", "application/json").build()).execute().use { r ->
            if (!r.isSuccessful) error("El servidor contestó HTTP ${r.code}")
            val resp = JSONObject(r.body?.string().orEmpty()).getJSONObject("subsonic-response")
            if (resp.optString("status") != "ok") error(resp.optJSONObject("error")?.optString("message")?.ifEmpty { null } ?: "Error del servidor de música")
            resp
        }
    }

    /** Elige ya la dirección del servidor (casa o fuera): las de las carátulas se montan sin preguntar. */
    suspend fun prepararBase() { if (configurado) runCatching { resolverBase() } }

    /** Carátula (id de Subsonic) a este tamaño en píxeles. */
    fun caratula(id: String?, tam: Int = 400): String? = id?.let {
        if (esDelMovil(it)) local.uriCaratula(it.removePrefix(PREFIJO_LOCAL))
        else url("getCoverArt", urlBase(), mapOf("id" to it, "size" to tam.toString()))?.toString()
    }

    /** Audio de una canción con la calidad elegida para la red actual (wifi o datos). */
    fun streamUrl(id: String): String? {
        val calidad = Subsonic.parametrosCalidad(ajustes.musica, enWifi())
        // Convertido al vuelo no se sabe cuánto ocupa; pidiendo el tamaño estimado se puede pintar la barra y saltar
        val estimado = if (calidad.isEmpty()) calidad else calidad + ("estimateContentLength" to "true")
        return url("stream", urlBase(), mapOf("id" to id) + estimado)?.toString()
    }

    /** El audio de una canción, ya abierto (con la misma conexión y certificado que el resto). Quien lo pide lo cierra. */
    suspend fun abrirAudio(id: String): java.io.InputStream = withContext(Dispatchers.IO) {
        val u = url("stream", resolverBase(), mapOf("id" to id) + Subsonic.parametrosCalidad(ajustes.musica, enWifi())) ?: error("Falta configurar el servidor de música")
        val r = Subsonic.cliente(ajustes.musica).newCall(Request.Builder().url(u).build()).execute()
        val tipo = r.header("Content-Type").orEmpty()
        // Un error de Subsonic llega con 200 y en texto
        if (!r.isSuccessful || tipo.startsWith("application/json") || tipo.startsWith("text/")) { r.close(); error("El servidor no da la canción") }
        r.body!!.byteStream()
    }

    // ── Lectura ──
    private fun JSONObject.i(k: String) = optInt(k, 0)
    private fun JSONObject.s(k: String) = optString(k, "")
    private fun JSONArray?.objs(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    private fun cancion(o: JSONObject) = Cancion(
        o.s("id"), o.s("title"), o.s("artist"), o.s("album"), o.s("albumId").ifEmpty { null },
        o.i("track"), o.i("year"), o.i("duration"), o.s("coverArt").ifEmpty { o.s("id") },
    )
    private fun album(o: JSONObject) = AlbumM(
        o.s("id"), o.s("name").ifEmpty { o.s("title") }, o.s("artist"), o.s("artistId").ifEmpty { null }, o.i("year"),
        o.s("coverArt").ifEmpty { null }, o.i("songCount"), o.i("duration"), o.s("created"),
    )

    private suspend fun albumesDelServidor(): List<AlbumM> {
        val todos = ArrayList<AlbumM>()
        var off = 0
        while (true) {
            val l = llamar("getAlbumList2", mapOf("type" to "alphabeticalByName", "size" to "500", "offset" to off.toString()))
                .optJSONObject("albumList2")?.optJSONArray("album").objs().map(::album)
            todos += l
            if (l.size < 500 || todos.size > 10_000) break
            off += 500
        }
        return todos
    }

    /** Lo del servidor; si falla (sin red) y hay música en el móvil, se sigue solo con la del móvil. */
    private suspend fun <T> delServidor(vacio: T, pide: suspend () -> T): T {
        if (!configurado) return vacio
        return try { pide() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { if (local.hay) vacio else throw e }
    }

    // ── La música del móvil, con la misma forma que la del servidor ──
    private fun albumLocal(grupo: String, c: List<LocalSong>): AlbumM {
        val artistas = c.map { it.artistaDisco.ifBlank { it.artista } }.distinct()
        val artista = if (artistas.size == 1) artistas[0] else "Varios artistas"
        return AlbumM(
            MusicaLocal.albumLocalId(grupo), c[0].album, artista, MusicaLocal.artistaLocalId(artista), c.maxOf { it.anio },
            c.firstOrNull { it.caratula.isNotBlank() }?.let { PREFIJO_LOCAL + it.caratula }, c.size, c.sumOf { it.segundos },
            java.time.Instant.ofEpochMilli(c.maxOf { it.modificado }).toString(),
        )
    }
    private fun claveAlbum(a: AlbumM) = llano(a.nombre) + "|" + llano(a.artista)
    private fun albumesDelMovil(): List<AlbumM> = local.indice.value.albumes.map { albumLocal(it.key, it.value) }
    private fun enOrden(c: List<LocalSong>) = c.sortedWith(compareBy<LocalSong> { it.pista }.thenBy { it.ruta.lowercase() }).map { local.cancion(it) }

    /** Todos los álbumes: los del servidor y, además, los del móvil que no estén ya allí. */
    suspend fun albumes(): List<AlbumM> {
        local.listo()
        val suyos = delServidor(emptyList()) { albumesSrv ?: albumesDelServidor().also { albumesSrv = it } }
        val ya = suyos.mapTo(HashSet()) { claveAlbum(it) }
        return suyos + albumesDelMovil().filterNot { claveAlbum(it) in ya }
    }

    suspend fun albumesDelAnio(anio: Int): List<AlbumM> =
        llamar("getAlbumList2", mapOf("type" to "byYear", "fromYear" to "$anio", "toYear" to "$anio", "size" to "200"))
            .optJSONObject("albumList2")?.optJSONArray("album").objs().map(::album)

    suspend fun artistas(): List<ArtistaM> {
        local.listo()
        val suyos = delServidor(emptyList()) {
            artistasSrv ?: llamar("getArtists").optJSONObject("artists")?.optJSONArray("index").objs()
                .flatMap { it.optJSONArray("artist").objs() }
                .map { ArtistaM(it.s("id"), it.s("name"), it.s("coverArt").ifEmpty { null }, it.i("albumCount")) }.also { artistasSrv = it }
        }
        val ya = suyos.mapTo(HashSet()) { llano(it.nombre) }
        val mios = albumesDelMovil().groupBy { llano(it.artista) }.filterKeys { it !in ya }
            .map { (_, l) -> ArtistaM(MusicaLocal.artistaLocalId(l[0].artista), l[0].artista, l.firstNotNullOfOrNull { it.caratula }, l.size) }
        return suyos + mios
    }

    suspend fun albumesDeArtista(id: String): Pair<ArtistaM, List<AlbumM>> {
        local.listo()
        if (id.startsWith("loc-ar:")) {
            val l = albumesDelMovil().filter { MusicaLocal.artistaLocalId(it.artista) == id }
            val nombre = l.firstOrNull()?.artista ?: "Artista"
            return ArtistaM(id, nombre, l.firstNotNullOfOrNull { it.caratula }, l.size) to l
        }
        val a = llamar("getArtist", mapOf("id" to id)).getJSONObject("artist")
        val suyos = a.optJSONArray("album").objs().map(::album)
        val ya = suyos.mapTo(HashSet()) { llano(it.nombre) }
        val mios = albumesDelMovil().filter { llano(it.artista) == llano(a.s("name")) && llano(it.nombre) !in ya }
        return ArtistaM(a.s("id"), a.s("name"), a.s("coverArt").ifEmpty { null }, suyos.size + mios.size) to suyos + mios
    }

    suspend fun album(id: String): Pair<AlbumM, List<Cancion>> {
        local.listo()
        if (id.startsWith("loc-al:")) {
            val c = local.indice.value.albumes[id.removePrefix("loc-al:")] ?: error("Ese álbum ya no está en el móvil")
            return albumLocal(c[0].grupo, c) to enOrden(c)
        }
        val a = llamar("getAlbum", mapOf("id" to id)).getJSONObject("album")
        val ficha = album(a)
        val suyas = a.optJSONArray("song").objs().map(::cancion)
        // Las del móvil de ese mismo disco que el servidor no tiene, al final
        val ya = suyas.mapTo(HashSet()) { llano(it.titulo) }
        val mias = local.indice.value.albumes.values.filter { claveAlbum(albumLocal(it[0].grupo, it)) == claveAlbum(ficha) }.flatten()
        return ficha to suyas + enOrden(mias.filterNot { llano(it.titulo) in ya })
    }

    private suspend fun listasDelServidor(): List<ListaM> =
        llamar("getPlaylists").optJSONObject("playlists")?.optJSONArray("playlist").objs()
            .map { ListaM(it.s("id"), it.s("name"), it.i("songCount"), it.i("duration"), it.s("coverArt").ifEmpty { null }) }

    /** Las playlists del móvil y las del servidor. */
    suspend fun listas(): List<ListaM> {
        local.listo()
        return local.listas() + delServidor(emptyList()) { listasSrv ?: listasDelServidor().also { listasSrv = it } }
    }

    /** Las listas con sus canciones y la ruta de cada una en el servidor, para exportarlas como M3U. */
    suspend fun listasParaExportar(): List<Pair<String, List<Exportar.CancionLista>>> = listasDelServidor().map { l ->
        val p = llamar("getPlaylist", mapOf("id" to l.id)).getJSONObject("playlist")
        l.nombre to p.optJSONArray("entry").objs().map { Exportar.CancionLista(it.s("title"), it.s("artist"), it.s("album"), it.i("duration"), it.s("path"), it.s("suffix")) }
    }

    /** Canciones al azar de toda la biblioteca (widget «Aleatorio»). */
    suspend fun aleatorias(n: Int = 60): List<Cancion> =
        llamar("getRandomSongs", mapOf("size" to "$n")).optJSONObject("randomSongs")?.optJSONArray("song").objs().map(::cancion)

    suspend fun lista(id: String): Pair<ListaM, List<Cancion>> {
        if (MusicaLocal.esListaDelMovil(id)) return local.lista(id)
        val p = llamar("getPlaylist", mapOf("id" to id)).getJSONObject("playlist")
        return ListaM(p.s("id"), p.s("name"), p.i("songCount"), p.i("duration"), p.s("coverArt").ifEmpty { null }) to p.optJSONArray("entry").objs().map(::cancion)
    }

    /**
     * Letra: primero la del servidor de música (OpenSubsonic) y, si no hay, LRCLIB directamente (sin servidor de Mementos).
     * Devuelve null si no se encuentra en ninguno.
     */
    val letrasGuardadas = LetrasGuardadas(java.io.File(context.filesDir, "letras"))
    private val turnoLetras = kotlinx.coroutines.sync.Semaphore(2)

    /** Letra con caché en el móvil: si ya se pidió, no se vuelve a descargar. Con `limitar`, de dos en dos (para las listas). */
    suspend fun letra(c: Cancion, limitar: Boolean = false): LetraCancion? {
        when (letrasGuardadas.estado(c.id)) { true -> letrasGuardadas.leer(c.id)?.let { return it }; false -> return null; null -> {} }
        val r = if (limitar) turnoLetras.withPermit { letraDeRed(c) } else letraDeRed(c)
        if (r.second != null || r.first) letrasGuardadas.guardar(c.id, r.second)
        return r.second
    }

    /** Letra del servidor de música y, si no, de LRCLIB. Devuelve (¿respuesta fiable?, letra): con fallos de red no se recuerda «sin letra». */
    private suspend fun letraDeRed(c: Cancion): Pair<Boolean, LetraCancion?> {
        runCatching { Letras.deSubsonic(llamar("getLyricsBySongId", mapOf("id" to c.id))) }.getOrNull()?.let { return true to it }
        return withContext(Dispatchers.IO) {
            // cliente normal (el de Subsonic puede aceptar certificados propios solo para tus direcciones)
            val cli = okhttp3.OkHttpClient.Builder().connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS).readTimeout(10, java.util.concurrent.TimeUnit.SECONDS).build()
            var fiable = true
            fun pide(u: HttpUrl): String? = try {
                cli.newCall(Request.Builder().url(u).header("User-Agent", "Mementos/0.14 (https://dagarin.es)").build()).execute().use { r ->
                    if (r.isSuccessful) r.body?.string() else { if (r.code != 404) fiable = false; null }
                }
            } catch (e: Exception) { fiable = false; null }
            val base = "https://lrclib.net/api/".toHttpUrlOrNull() ?: return@withContext false to null
            val exacta = base.newBuilder().addPathSegment("get")
                .addQueryParameter("track_name", c.titulo).addQueryParameter("artist_name", c.artista)
                .addQueryParameter("album_name", c.album).apply { if (c.segundos > 0) addQueryParameter("duration", c.segundos.toString()) }.build()
            pide(exacta)?.let { runCatching { Letras.deLrclib(JSONObject(it)) }.getOrNull() }?.let { return@withContext true to it }
            val busca = base.newBuilder().addPathSegment("search").addQueryParameter("track_name", c.titulo).addQueryParameter("artist_name", c.artista).build()
            val arr = pide(busca)?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return@withContext fiable to null
            val cand = (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { c.segundos <= 0 || kotlin.math.abs(it.optDouble("duration", 0.0) - c.segundos) <= 5 }
            val l = cand.firstNotNullOfOrNull { runCatching { Letras.deLrclib(it)?.takeIf { x -> x.sincronizada } }.getOrNull() }
                ?: cand.firstNotNullOfOrNull { runCatching { Letras.deLrclib(it) }.getOrNull() }
            fiable to l
        }
    }

    /** La canción tal cual la da el servidor (género, duración, carátula): para la pantalla Mementos. */
    private var indiceBiblioteca: Pair<Long, Map<String, List<Cancion>>>? = null
    /** Todas las canciones (servidor de música y móvil) por artista y título, para reconocer lo escuchado en Spotify. Se relee cada 6 h. */
    suspend fun bibliotecaPorTitulo(): Map<String, List<Cancion>> {
        indiceBiblioteca?.let { if (System.currentTimeMillis() - it.first < 6 * 3_600_000L) return it.second }
        local.listo()
        val todas = ArrayList<Cancion>()
        val delServidorOk = !configurado || runCatching {
            var desde = 0
            while (desde < 100_000) {
                val l = llamar("search3", mapOf("query" to "", "artistCount" to "0", "albumCount" to "0", "songCount" to "500", "songOffset" to "$desde"))
                    .optJSONObject("searchResult3")?.optJSONArray("song").objs().map(::cancion)
                todas += l
                if (l.size < 500) break
                desde += 500
            }
        }.isSuccess
        todas += local.indice.value.canciones.map { local.cancion(it) }
        val mapa = todas.flatMap { c -> listOf(Casar.clave(c.artista, c.titulo) to c, Casar.claveEnDisco(c.album, c.titulo) to c) }
            .groupBy({ it.first }, { it.second })
        if (delServidorOk && todas.isNotEmpty()) indiceBiblioteca = System.currentTimeMillis() to mapa
        return mapa
    }

    /** Carátula («sub:id») y género del disco de ese artista, si está en el servidor de música. */
    suspend fun disco(artista: String, album: String, llano: (String) -> String): JSONObject? {
        val l = llamar("search3", mapOf("query" to album, "albumCount" to "10", "songCount" to "0", "artistCount" to "0")).optJSONObject("searchResult3")?.optJSONArray("album") ?: return null
        val a = (0 until l.length()).map { l.getJSONObject(it) }.firstOrNull { llano(it.optString("name")) == llano(album) && llano(it.optString("artist")) == llano(artista) } ?: return null
        val arte = a.optString("coverArt").ifBlank { return null }
        return JSONObject().put("caratula", "sub:$arte").put("genero", a.optString("genre"))
    }

    suspend fun cancionCruda(id: String): JSONObject = llamar("getSong", mapOf("id" to id)).getJSONObject("song")

    suspend fun cancionPorId(id: String): Cancion {
        if (esDelMovil(id)) {
            local.listo()
            return local.indice.value.porId[id]?.let { local.cancion(it) } ?: error("Esa canción ya no está en el móvil")
        }
        return cancion(llamar("getSong", mapOf("id" to id)).getJSONObject("song"))
    }

    /** La misma canción en el servidor (para una del móvil que ya no está). `null` si no la tiene; falla si no se puede preguntar. */
    suspend fun igualEnServidor(c: Cancion): Cancion? {
        if (!configurado) return null
        val l = llamar("search3", mapOf("query" to c.titulo, "artistCount" to "0", "albumCount" to "0", "songCount" to "60"))
            .optJSONObject("searchResult3")?.optJSONArray("song").objs().map(::cancion)
            .filter { c.segundos <= 0 || it.segundos <= 0 || kotlin.math.abs(it.segundos - c.segundos) <= 3 }
        return l.firstOrNull { claveCancion(it.titulo, it.artista, it.album) == claveCancion(c.titulo, c.artista, c.album) }
            ?: l.firstOrNull { claveCancion(it.titulo, it.artista, "") == claveCancion(c.titulo, c.artista, "") }
    }

    /** Una canción del móvil que ya no se puede oír: ni el archivo ni (si ya se probó, o no hay servidor) la del servidor. */
    fun yaNoEsta(c: Cancion): Boolean = esDelMovil(c.id) && local.gemela(c) == null && (!configurado || local.marcadaPerdida(c.id))

    /** Busca en el servidor y en el móvil; con [soloMovil], solo en el móvil. Lo que está en los dos sale una vez. */
    suspend fun buscar(q: String, soloMovil: Boolean = false): ResultadoBusqueda {
        local.listo()
        val r = if (soloMovil) null else delServidor(null) {
            llamar("search3", mapOf("query" to q, "artistCount" to "20", "albumCount" to "40", "songCount" to "60")).optJSONObject("searchResult3")
        }
        var artistas = r?.optJSONArray("artist").objs().map { ArtistaM(it.s("id"), it.s("name"), it.s("coverArt").ifEmpty { null }, it.i("albumCount")) }
        var albumes = r?.optJSONArray("album").objs().map(::album)
        var canciones = r?.optJSONArray("song").objs().map(::cancion)
        if (soloMovil || local.hay) {
            val trozos = q.split(' ').map { llano(it) }.filter { it.isNotEmpty() }
            fun casa(vararg campos: String): Boolean { val t = llano(campos.joinToString(" ")); return trozos.all { it in t } }
            val indice = local.indice.value
            val ya = canciones.mapNotNullTo(HashSet()) { local.gemela(it)?.id }
            canciones = canciones + indice.canciones.filter { it.id !in ya && casa(it.titulo, it.artista, it.album) }.take(60).map { local.cancion(it) }
            val mios = albumesDelMovil()
            val yaAl = albumes.mapTo(HashSet()) { claveAlbum(it) }
            albumes = albumes + mios.filter { claveAlbum(it) !in yaAl && casa(it.nombre, it.artista) }.take(40)
            val yaAr = artistas.mapTo(HashSet()) { llano(it.nombre) }
            artistas = artistas + mios.filter { casa(it.artista) }.groupBy { llano(it.artista) }.filterKeys { it !in yaAr }
                .map { (_, l) -> ArtistaM(MusicaLocal.artistaLocalId(l[0].artista), l[0].artista, l.firstNotNullOfOrNull { it.caratula }, l.size) }.take(20)
        }
        return ResultadoBusqueda(artistas, albumes, canciones)
    }

    // ── Escritura de playlists (Subsonic) ──
    /** Crea una playlist con estas canciones. */
    suspend fun crearLista(nombre: String, ids: List<String>) {
        llamar("createPlaylist", mapOf("name" to nombre), ids.map { "songId" to it }); olvidarListas()
    }
    suspend fun anadirALista(listaId: String, ids: List<String>) {
        llamar("updatePlaylist", mapOf("playlistId" to listaId), ids.map { "songIdToAdd" to it }); olvidarListas()
    }
    suspend fun crearListaMovil(nombre: String, canciones: List<Cancion>) { local.crear(nombre, canciones); olvidarListas() }
    suspend fun anadirAListaMovil(listaId: String, canciones: List<Cancion>) { local.anadir(listaId, canciones); olvidarListas() }
    suspend fun renombrarLista(listaId: String, nombre: String) {
        if (MusicaLocal.esListaDelMovil(listaId)) local.renombrar(listaId, nombre) else llamar("updatePlaylist", mapOf("playlistId" to listaId, "name" to nombre))
        olvidarListas()
    }
    suspend fun quitarDeLista(listaId: String, indice: Int) {
        if (MusicaLocal.esListaDelMovil(listaId)) local.quitar(listaId, indice) else llamar("updatePlaylist", mapOf("playlistId" to listaId, "songIndexToRemove" to indice.toString()))
        olvidarListas()
    }
    /** Guardar la playlist entera con el nuevo orden (Subsonic no tiene «mover»). */
    suspend fun ordenarLista(listaId: String, ids: List<String>) {
        if (MusicaLocal.esListaDelMovil(listaId)) local.ordenar(listaId, ids) else llamar("createPlaylist", mapOf("playlistId" to listaId), ids.map { "songId" to it })
        olvidarListas()
    }
    suspend fun borrarLista(listaId: String) {
        if (MusicaLocal.esListaDelMovil(listaId)) local.borrar(listaId) else llamar("deletePlaylist", mapOf("id" to listaId))
        olvidarListas()
    }
    /** Avisa al servidor de que se ha escuchado una canción. */
    /** De mi escala de 10 a las 5 estrellas de Subsonic: 10→5, 8→4, 1→1; 0 quita la nota. */
    fun notaANavidrome(nota: Int): Int = if (nota <= 0) 0 else ((nota + 1) / 2).coerceIn(1, 5)
    /** Avisa al servidor de música de la nota de una canción. */
    suspend fun valorar(id: String, nota: Int) { if (!esDelMovil(id) && configurado) llamar("setRating", mapOf("id" to id, "rating" to notaANavidrome(nota).toString())) }

    /**
     * Guarda la nota de una canción en el móvil (creando su ficha si no existía) y avisa al servidor de música.
     * Devuelve false si no se pudo avisar al servidor; la nota queda guardada igualmente.
     */
    suspend fun valorarCancion(dao: MementosDao, c: Cancion, nota: Int): Boolean {
        dao.insertMusicSong(MusicSong(c.id, c.titulo, c.artista, c.album, c.albumId, c.pista, c.anio, c.segundos, c.caratula))
        dao.setMusicRating(c.id, nota.coerceIn(0, 10))
        return runCatching { valorar(c.id, nota) }.isSuccess
    }

    suspend fun scrobble(id: String) { if (!esDelMovil(id)) llamar("scrobble", mapOf("id" to id, "submission" to "true", "time" to System.currentTimeMillis().toString())) }

    /** Los ids de canciones de cada playlist (se lee cada una una vez), para saber en cuáles está una canción. */
    private val contenidoListas = HashMap<String, Set<String>>()
    suspend fun listasDe(songId: String): List<String> {
        val todas = listasCache ?: listas().also { listasCache = it }
        todas.filter { it.id !in contenidoListas }.forEach { l -> runCatching { contenidoListas[l.id] = lista(l.id).second.map { it.id }.toSet() } }
        return todas.filter { contenidoListas[it.id]?.contains(songId) == true }.map { it.nombre }
    }
    private fun olvidarListas() { listasSrv = null; listasCache = null; contenidoListas.clear(); portadasListas.clear() }

    // ── Descargas ──
    /** Archivo de una canción descargada, si existe. */
    fun rutaLocal(id: String): java.io.File? = java.io.File(context.filesDir, "musica/${id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }}.audio").takeIf { it.exists() }
    fun archivoDescarga(id: String): java.io.File = java.io.File(context.filesDir, "musica").apply { mkdirs() }.resolve("${id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }}.audio")

    /** Descarga el archivo original de la canción (con el cliente que acepta el certificado propio). */
    suspend fun descargar(id: String, destino: java.io.File) = withContext(Dispatchers.IO) {
        val u = url("download", resolverBase(), mapOf("id" to id)) ?: error("Falta configurar el servidor de música")
        val tmp = java.io.File(destino.path + ".part")
        Subsonic.cliente(ajustes.musica).newCall(Request.Builder().url(u).build()).execute().use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code}")
            if (r.header("Content-Type").orEmpty().contains("json")) error("El servidor no dio el archivo")
            tmp.outputStream().use { o -> r.body!!.byteStream().use { it.copyTo(o) } }
        }
        if (!tmp.renameTo(destino)) { tmp.delete(); error("No se pudo guardar el archivo") }
    }

    // ── Historial de escuchas (API propia de Navidrome ≥ 0.64) ──
    /** Todas las escuchas que Navidrome tiene apuntadas de este usuario: id de la canción y momento (en segundos). */
    suspend fun historialNavidrome(): List<Pair<String, Long>> = withContext(Dispatchers.IO) {
        val c = ajustes.musica
        val base = (resolverBase() ?: error("Falta configurar el servidor de música")).trimEnd('/')
        val cli = Subsonic.cliente(c)
        val login = Request.Builder().url("$base/auth/login")
            .post(JSONObject().put("username", c.usuario).put("password", ajustes.musicaPassword).toString().toRequestBody("application/json".toMediaType())).build()
        val token = cli.newCall(login).execute().use { r ->
            if (!r.isSuccessful) error("No se pudo entrar en la API de Navidrome (HTTP ${r.code})")
            JSONObject(r.body?.string().orEmpty()).optString("token")
        }
        if (token.isBlank()) error("Navidrome no devolvió ficha de acceso")
        val todas = ArrayList<Pair<String, Long>>()
        var i = 0
        while (i < 1_000_000) {
            val req = Request.Builder().url("$base/api/scrobble?_start=$i&_end=${i + 500}&_sort=submission_time&_order=ASC").header("x-nd-authorization", "Bearer $token").build()
            val pagina = cli.newCall(req).execute().use { r ->
                if (r.code == 404) error("Tu Navidrome no ofrece el historial: hace falta la versión 0.64 o posterior")
                if (!r.isSuccessful) error("Navidrome respondió HTTP ${r.code}")
                JSONArray(r.body?.string().orEmpty())
            }
            for (k in 0 until pagina.length()) pagina.getJSONObject(k).let { todas.add(it.optString("mediaFileId") to it.optLong("submissionTime")) }
            if (pagina.length() < 500) break
            i += 500
        }
        todas
    }

    // ── Carátula propia de una playlist (API propia de Navidrome ≥ 0.61; experimental) ──
    /** Intenta subir `png` como carátula de la playlist. Devuelve lo que contestó el servidor, para enseñarlo tal cual. */
    suspend fun subirCaratulaLista(listaId: String, png: ByteArray): String = withContext(Dispatchers.IO) {
        val c = ajustes.musica
        val base = (resolverBase() ?: error("Falta configurar el servidor de música")).trimEnd('/')
        val cli = Subsonic.cliente(c)
        val login = Request.Builder().url("$base/auth/login")
            .post(JSONObject().put("username", c.usuario).put("password", ajustes.musicaPassword).toString().toRequestBody("application/json".toMediaType())).build()
        val token = cli.newCall(login).execute().use { r ->
            if (!r.isSuccessful) return@withContext "No se pudo entrar en la API de Navidrome (HTTP ${r.code})"
            runCatching { JSONObject(r.body?.string().orEmpty()).optString("token") }.getOrDefault("")
        }
        if (token.isBlank()) return@withContext "Navidrome no devolvió ficha de acceso"
        val cuerpo = okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
            .addFormDataPart("image", "portada.png", png.toRequestBody("image/png".toMediaType())).build()
        val subida = Request.Builder().url("$base/api/playlist/$listaId/image")
            .header("x-nd-authorization", "Bearer $token").post(cuerpo).build()
        cli.newCall(subida).execute().use { r -> "HTTP ${r.code}: " + r.body?.string().orEmpty().take(200) }
    }

    private fun letraPolaroid(): android.graphics.Typeface? =
        runCatching { androidx.core.content.res.ResourcesCompat.getFont(context, es.dagarin.mementos.R.font.caveat) }.getOrNull()

    /** Dibuja el montón de polaroids de una playlist y lo sube a Navidrome. Devuelve la respuesta del servidor (empieza por «HTTP 2» si salió bien). */
    suspend fun subirPolaroids(lista: ListaM): String {
        val fotos = portadasDeLista(lista.id).mapNotNull { p -> (bytesCaratula(p.caratula) ?: bytesCaratula(p.caratula))?.let { p to it } }
        if (fotos.isEmpty()) return "Sin portadas con las que dibujarla"
        return subirCaratulaLista(lista.id, componerPolaroids(fotos, letraPolaroid()))
    }

    /** Bytes de una carátula (para componer la de una playlist). */
    suspend fun bytesCaratula(id: String, tam: Int = 300): ByteArray? = withContext(Dispatchers.IO) {
        val u = url("getCoverArt", resolverBase(), mapOf("id" to id, "size" to tam.toString())) ?: return@withContext null
        runCatching { Subsonic.cliente(ajustes.musica).newCall(Request.Builder().url(u).build()).execute().use { if (it.isSuccessful) it.body?.bytes() else null } }.getOrNull()
    }

    // ── Caché en memoria (para volver atrás sin esperar) ──
    @Volatile var albumesCache: List<AlbumM>? = null
    @Volatile var artistasCache: List<ArtistaM>? = null
    @Volatile var listasCache: List<ListaM>? = null
    private val portadasListas = HashMap<String, List<PortadaCancion>>()
    @Volatile private var albumesSrv: List<AlbumM>? = null
    @Volatile private var artistasSrv: List<ArtistaM>? = null
    @Volatile private var listasSrv: List<ListaM>? = null

    init {
        // Al cambiar lo del móvil se vuelve a mezclar, sin pedir otra vez lo del servidor
        local.alCambiar = { albumesCache = null; artistasCache = null; listasCache = null; contenidoListas.clear(); portadasListas.clear() }
    }

    /** Hasta 4 carátulas distintas de los discos de la playlist, para dibujar su mosaico de polaroids. */
    suspend fun portadasDeLista(id: String): List<PortadaCancion> = portadasListas[id] ?: run {
        val (_, canciones) = lista(id)
        canciones.mapNotNull { c -> c.caratula?.let { PortadaCancion(it, c.titulo, c.artista) } }
            .distinctBy { it.caratula }.take(4).also { portadasListas[id] = it }
    }

    fun olvidar() { albumesSrv = null; artistasSrv = null; listasSrv = null; contenidoListas.clear(); albumesCache = null; artistasCache = null; listasCache = null; baseElegida = null; portadasListas.clear() }
}

/** Marca una lectura para el coche: vale lo guardado y [alCambiar] avisa si al renovarlo ha cambiado. */
class DeLoGuardado(val alCambiar: () -> Unit) : kotlin.coroutines.AbstractCoroutineContextElement(Clave) {
    companion object Clave : kotlin.coroutines.CoroutineContext.Key<DeLoGuardado>
}

private val GUARDABLES = setOf("getAlbumList2", "getArtists", "getArtist", "getAlbum", "getPlaylists", "getPlaylist")
