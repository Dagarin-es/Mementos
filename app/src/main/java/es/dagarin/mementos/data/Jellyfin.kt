package es.dagarin.mementos.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class JellyfinError(mensaje: String) : Exception(mensaje)
data class BibliotecaJf(val id: String, val nombre: String, val tipo: String) // tipo: "movie" | "tv"
data class UsuarioJf(val id: String, val nombre: String)

/** Lo que dice Jellyfin de un título (cruzado por el id de TMDB). */
class PlanJf(val tipo: String, val tmdbId: Long, val titulo: String, val anio: Int) {
    var visto = false; var ultima = 0L
    /** Jellyfin dice que la serie está entera vista. */
    var completa = false
    val eps = mutableSetOf<String>(); val fechas = mutableMapOf<String, Long>()
    var aMedias = false
}

/** Por dónde va lo que está a medias: capítulo («2x5», vacío en películas), segundos vistos, duración y cuándo. */
data class PuntoJf(val ep: String, val pos: Long, val dur: Long, val at: Long)

/**
 * Jellyfin (0.25): trae lo visto y lo que hay en las bibliotecas elegidas. Directo desde el móvil, sin servidor.
 * Lo visto entra solo si aquí no estaba (nunca pisa fechas); lo que hay sin ver entra como «Pendiente»;
 * si Jellyfin da una fecha de visionado más reciente que la que ya conocía de un título visto, se anota «La he vuelto a ver».
 * La clave de API va cifrada y fuera de la copia de seguridad. Nunca se escribe nada en Jellyfin.
 */
class JellyfinApi(private val ajustes: Ajustes, private val tmdb: TmdbApi, private val dao: MementosDao) {
    private val cli = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val rapido = cli.newBuilder().connectTimeout(3, TimeUnit.SECONDS).readTimeout(3, TimeUnit.SECONDS).build()
    private val _progreso = MutableStateFlow(ProgresoTrakt())
    val progreso: StateFlow<ProgresoTrakt> = _progreso

    val configurado get() = (ajustes.jfUrlCasa.isNotBlank() || ajustes.jfUrlFuera.isNotBlank()) && ajustes.jfClave.isNotBlank()
    val listo get() = configurado && ajustes.jfUsuarioId.isNotBlank() && ajustes.jfBibliotecas.isNotEmpty()

    /** La dirección que responde: primero la de casa (3 s), después la de fuera. */
    private suspend fun base(): String = withContext(Dispatchers.IO) {
        for ((i, b) in listOf(ajustes.jfUrlCasa, ajustes.jfUrlFuera).filter { it.isNotBlank() }.withIndex()) {
            val c = if (i == 0 && ajustes.jfUrlFuera.isNotBlank()) rapido else cli
            val ok = runCatching { c.newCall(Request.Builder().url("$b/System/Info/Public").build()).execute().use { it.isSuccessful } }.getOrDefault(false)
            if (ok) return@withContext b
        }
        throw JellyfinError("No llego a Jellyfin (ni en casa ni fuera). Revisa las direcciones")
    }

    private suspend fun get(base: String, ruta: String): JSONObject = withContext(Dispatchers.IO) {
        val host = base.toHttpUrl().host
        val k = ajustes.jfClave
        fun pedir(url: String, conCabeceras: Boolean): Pair<Int, String> {
            val rb = Request.Builder().url(url).header("Accept", "application/json")
            // La cabecera oficial y la antigua (X-Emby-Token), por si el servidor solo entiende una
            if (conCabeceras) rb.header("Authorization", "MediaBrowser Client=\"Mementos\", Device=\"Mementos\", DeviceId=\"mementos\", Version=\"0.25\", Token=\"${k.replace("\"", "")}\"").header("X-Emby-Token", k)
            return cli.newCall(rb.build()).execute().use { it.code to it.body?.string().orEmpty() }
        }
        try {
            var (c, t) = pedir(base + ruta, true)
            if (c == 401 || c == 403) { // último recurso: la clave como parámetro de la dirección
                val (c2, t2) = pedir(base + ruta + (if (ruta.contains("?")) "&" else "?") + "api_key=" + java.net.URLEncoder.encode(k, "UTF-8"), false)
                if (c2 in 200..299) { c = c2; t = t2 }
            }
            if (c == 401 || c == 403) throw JellyfinError("$host respondió $c: no acepta la clave de API. Si es Jellyfin, revisa que sea una clave de Panel → Claves de API; si hay un proxy con acceso (Authelia…) delante, es él quien la rechaza")
            if (c !in 200..299) throw JellyfinError("Jellyfin respondió $c en ${ruta.substringBefore('?')}")
            if (t.startsWith("[")) JSONObject().put("Items", JSONArray(t)) else JSONObject(t)
        } catch (e: java.io.IOException) { throw JellyfinError("No se pudo conectar con Jellyfin ($host)") }
    }
    private fun lista(a: JSONArray?) = (0 until (a?.length() ?: 0)).map { a!!.getJSONObject(it) }

    // ── Conexión ──
    suspend fun usuarios(): List<UsuarioJf> { val b = base(); return lista(get(b, "/Users").optJSONArray("Items")).map { UsuarioJf(it.getString("Id"), it.optString("Name")) } }
    suspend fun bibliotecas(): List<BibliotecaJf> {
        val b = base()
        return lista(get(b, "/Users/${ajustes.jfUsuarioId}/Views").optJSONArray("Items")).mapNotNull {
            val t = when (it.optString("CollectionType")) { "movies" -> "movie"; "tvshows" -> "tv"; else -> null } ?: return@mapNotNull null
            BibliotecaJf(it.getString("Id"), it.optString("Name"), t)
        }
    }

    // ── Leer ──
    private fun ms(s: String?) = if (s.isNullOrBlank() || s == "null") 0L else runCatching { Instant.parse(s).toEpochMilli() }.getOrDefault(0L)
    private fun tmdbDe(o: JSONObject) = o.optJSONObject("ProviderIds")?.let { p -> p.optString("Tmdb").ifBlank { p.optString("tmdb") } }?.toLongOrNull() ?: 0L

    /** Pide todas las páginas de una consulta de elementos. */
    private suspend fun todos(base: String, params: String): List<JSONObject> {
        val out = mutableListOf<JSONObject>(); var inicio = 0
        while (true) {
            val j = get(base, "/Users/${ajustes.jfUsuarioId}/Items?$params&StartIndex=$inicio&Limit=500")
            val l = lista(j.optJSONArray("Items")); out += l
            inicio += l.size
            if (l.isEmpty() || inicio >= j.optInt("TotalRecordCount", inicio)) break
        }
        return out
    }

    /** Une lo de las bibliotecas elegidas en una entrada por título con id de TMDB; los demás se cuentan aparte. */
    suspend fun leer(): Pair<List<PlanJf>, Int> {
        val b = base()
        val elegidas = bibliotecas().filter { it.id in ajustes.jfBibliotecas }
        if (elegidas.isEmpty()) throw JellyfinError("No hay bibliotecas elegidas")
        val mapa = linkedMapOf<String, PlanJf>(); var sinId = 0
        for (bib in elegidas) {
            if (bib.tipo == "movie") {
                for (m in todos(b, "ParentId=${bib.id}&Recursive=true&IncludeItemTypes=Movie&Fields=ProviderIds&EnableUserData=true")) {
                    val id = tmdbDe(m); if (id <= 0) { sinId++; continue }
                    val ud = m.optJSONObject("UserData")
                    mapa.getOrPut("movie:$id") { PlanJf("movie", id, m.optString("Name"), m.optInt("ProductionYear")) }.apply {
                        visto = ud?.optBoolean("Played") == true; ultima = maxOf(ultima, ms(ud?.optString("LastPlayedDate")))
                    }
                }
            } else {
                val porSerie = mutableMapOf<String, PlanJf>()
                for (s in todos(b, "ParentId=${bib.id}&Recursive=true&IncludeItemTypes=Series&Fields=ProviderIds&EnableUserData=true")) {
                    val id = tmdbDe(s); if (id <= 0) { sinId++; continue }
                    val p = mapa.getOrPut("tv:$id") { PlanJf("tv", id, s.optString("Name"), s.optInt("ProductionYear")) }
                    p.completa = p.completa || s.optJSONObject("UserData")?.optBoolean("Played") == true
                    porSerie[s.getString("Id")] = p
                }
                for (e in todos(b, "ParentId=${bib.id}&Recursive=true&IncludeItemTypes=Episode&IsPlayed=true&Fields=SeriesId&EnableUserData=true")) {
                    val p = porSerie[e.optString("SeriesId")] ?: continue
                    val t = e.optInt("ParentIndexNumber", -1); val n = e.optInt("IndexNumber", -1)
                    if (t <= 0 || n <= 0) continue // los especiales no cuentan
                    val k = "${t}x$n"; p.eps += k
                    val f = ms(e.optJSONObject("UserData")?.optString("LastPlayedDate")); if (f > 0) { p.fechas[k] = f; p.ultima = maxOf(p.ultima, f) }
                }
                porSerie.values.forEach { it.visto = it.eps.isNotEmpty() || it.completa }
            }
        }
        return mapa.values.toList() to sinId
    }

    // ── A medias ──
    private fun puntosGuardados(): Map<String, PuntoJf> = runCatching {
        JSONObject(ajustes.jfPuntos).let { j -> j.keys().asSequence().associateWith { k -> j.getJSONObject(k).let { PuntoJf(it.optString("ep"), it.optLong("pos"), it.optLong("dur"), it.optLong("at")) } } }
    }.getOrDefault(emptyMap())
    private val _puntos by lazy { MutableStateFlow(puntosGuardados()) }
    val puntos: StateFlow<Map<String, PuntoJf>> get() = _puntos
    private var puntosAl = 0L

    private suspend fun leerPuntos(b: String, elegidas: List<BibliotecaJf>): Map<String, PuntoJf> {
        val items = elegidas.flatMap { bib -> todos(b, "ParentId=${bib.id}&Recursive=true&IncludeItemTypes=${if (bib.tipo == "movie") "Movie" else "Episode"}&Filters=IsResumable&Fields=ProviderIds,SeriesId&EnableUserData=true") }
        val series = mutableMapOf<String, Long>()
        for (g in items.filter { it.optString("Type") == "Episode" }.map { it.optString("SeriesId") }.distinct().chunked(50))
            for (s in todos(b, "Ids=${g.joinToString(",")}&Fields=ProviderIds")) series[s.getString("Id")] = tmdbDe(s)
        val out = mutableMapOf<String, PuntoJf>()
        for (e in items) {
            val ud = e.optJSONObject("UserData") ?: continue
            val pos = ud.optLong("PlaybackPositionTicks") / 10_000_000L; val dur = e.optLong("RunTimeTicks") / 10_000_000L
            if (pos <= 0 || dur <= 0) continue
            var ep = ""
            val k = if (e.optString("Type") == "Episode") {
                val id = series[e.optString("SeriesId")] ?: 0L; val t = e.optInt("ParentIndexNumber", -1); val n = e.optInt("IndexNumber", -1)
                if (id <= 0 || t <= 0 || n <= 0) continue
                ep = "${t}x$n"; "tv:$id"
            } else { val id = tmdbDe(e); if (id <= 0) continue; "movie:$id" }
            val p = PuntoJf(ep, pos, dur, ms(ud.optString("LastPlayedDate")))
            if (p.at >= (out[k]?.at ?: 0L)) out[k] = p
        }
        ajustes.jfPuntos = JSONObject().also { j -> out.forEach { (k, p) -> j.put(k, JSONObject().put("ep", p.ep).put("pos", p.pos).put("dur", p.dur).put("at", p.at)) } }.toString()
        _puntos.value = out
        return out
    }

    /** Al abrir el diario: vuelve a leer solo lo que está a medias (como mucho una vez por minuto). Lo pendiente empezado pasa a «viendo». */
    suspend fun refrescarPuntos() {
        if (!listo) { _puntos.value = emptyMap(); return }
        if (System.currentTimeMillis() - puntosAl < 60_000L || _progreso.value.estado == "corriendo") return
        puntosAl = System.currentTimeMillis()
        runCatching {
            val b = base()
            for (k in leerPuntos(b, bibliotecas().filter { it.id in ajustes.jfBibliotecas }).keys) {
                val ya = dao.diarioPorTmdb(k.substringBefore(':'), k.substringAfter(':').toLong()) ?: continue
                if (ya.estado == "pendiente") dao.diarioUpdate(ya.copy(estado = "viendo", updatedAt = System.currentTimeMillis()))
            }
        }
    }

    // ── Aplicar ──
    private fun cargarVistas(): MutableMap<String, Long> =
        runCatching { JSONObject(ajustes.jfVistas).let { j -> j.keys().asSequence().associateWith { j.getLong(it) }.toMutableMap() } }.getOrDefault(mutableMapOf())
    private fun dia(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

    /**
     * "nuevo", "actualizado" o "igual". [previa] = última fecha que dio Jellyfin la vez anterior (0 = primera vez que se ve este título):
     * solo así se nota una repetición, y la primera sincronización nunca inventa «vuelto a ver».
     */
    suspend fun aplicar(p: PlanJf, previa: Long): String {
        val ya = dao.diarioPorTmdb(p.tipo, p.tmdbId)
        if (ya == null) {
            val (meta, det) = runCatching { tmdb.ficha(p.tipo, p.tmdbId) }.getOrNull() ?: (ResultadoTmdb(p.tmdbId, p.tipo, p.titulo, p.anio, null, "") to null)
            val total = det?.totalEps ?: 0
            var estado = "pendiente"; var visto = 0L
            if (p.tipo == "movie") { if (p.visto) { estado = "visto"; visto = p.ultima } }
            else if (p.eps.isNotEmpty() || p.completa) {
                if (p.completa || (total > 0 && p.eps.size >= total)) { estado = "visto"; visto = p.fechas.values.maxOrNull() ?: p.ultima }
                else estado = "viendo"
            }
            if (estado == "pendiente" && p.aMedias) estado = "viendo"
            Diario.crear(dao, MediaItemDiario(tipo = p.tipo, tmdbId = p.tmdbId, titulo = meta.titulo.ifBlank { p.titulo }, anio = if (meta.anio > 0) meta.anio else p.anio,
                poster = meta.poster, sinopsis = meta.sinopsis, estreno = meta.estreno, estado = estado,
                vistoEn = if (estado == "visto") (if (visto > 0) visto else System.currentTimeMillis()) else 0L,
                eps = p.eps.joinToString(","), epsFechas = fechasATexto(p.fechas), totalEps = total))
            return "nuevo"
        }
        var n = ya
        if (p.tipo == "movie") {
            if ((n.estado == "pendiente" || n.estado == "viendo") && p.visto) n = n.copy(estado = "visto", vistoEn = if (p.ultima > 0) p.ultima else System.currentTimeMillis())
        } else if (p.eps.isNotEmpty()) {
            val eps = (n.capitulos + p.eps).toList()
            if (eps.size != n.capitulos.size) {
                n = n.copy(eps = eps.joinToString(","), epsFechas = fechasATexto(p.fechas + n.fechas))
                if (n.estado == "pendiente") n = n.copy(estado = "viendo")
            }
        }
        if (p.aMedias && n.estado == "pendiente") n = n.copy(estado = "viendo")
        // Serie entera vista según Jellyfin (o por el total de TMDB) y aquí sigue en «viendo»: pasa a «vista» con la fecha del último capítulo
        if (p.tipo == "tv" && n.estado == "viendo" && (p.completa || (n.totalEps > 0 && n.capitulos.size >= n.totalEps)))
            n = n.copy(estado = "visto", vistoEn = n.fechas.values.maxOrNull() ?: p.ultima.takeIf { it > 0 } ?: System.currentTimeMillis())
        // Repetición: ya estaba vista aquí y Jellyfin da una fecha más reciente que la de la vez anterior (y de otro día distinto)
        if (ya.estado == "visto" && previa > 0 && p.ultima > previa) {
            val d = dia(p.ultima)
            val conocidos = (n.volverAVer + n.vistoEn + n.fechas.values).filter { it > 0 }.map { dia(it) }
            if (d !in conocidos) n = n.copy(revistas = (n.volverAVer + p.ultima).sorted().joinToString(","))
        }
        if (n == ya) return "igual"
        dao.diarioUpdate(n.copy(updatedAt = System.currentTimeMillis())) // sin las reglas de Diario.guardar: aquí manda lo que dice Jellyfin solo para rellenar
        return "actualizado"
    }

    /** Trae todo de Jellyfin; el avance se ve en [progreso] aunque salgas de la pantalla. */
    suspend fun traer() {
        if (_progreso.value.estado == "corriendo") return
        if (!listo) { _progreso.value = ProgresoTrakt("error", mensaje = "Falta conectar Jellyfin y elegir bibliotecas"); return }
        _progreso.value = ProgresoTrakt("corriendo", mensaje = "Leyendo Jellyfin…")
        try {
            val (plan, sinId) = leer()
            val b = base()
            val aMedias = leerPuntos(b, bibliotecas().filter { it.id in ajustes.jfBibliotecas })
            plan.forEach { it.aMedias = "${it.tipo}:${it.tmdbId}" in aMedias }
            puntosAl = System.currentTimeMillis()
            val vistas = cargarVistas()
            val resumen = "Jellyfin: ${plan.count { it.tipo == "movie" }} películas y ${plan.count { it.tipo == "tv" }} series con id de TMDB; ${plan.count { it.visto }} con algo visto."
            _progreso.value = _progreso.value.copy(total = plan.size, sinId = sinId, mensaje = "Añadiendo al diario…", detalle = resumen)
            var errores = 0; var primero = ""
            val i = AtomicInteger(0); val nuevasVistas = java.util.Collections.synchronizedMap(vistas.toMutableMap())
            coroutineScope {
                repeat(4) { launch(Dispatchers.IO) {
                    while (true) {
                        val k = i.getAndIncrement(); if (k >= plan.size) break
                        val p = plan[k]; val clave = "${p.tipo}:${p.tmdbId}"
                        val r = runCatching { aplicar(p, vistas[clave] ?: 0L) }.getOrElse { e -> synchronized(this) { errores++; if (primero.isEmpty()) primero = "${p.titulo}: ${e.message}" }; "igual" }
                        if (p.ultima > 0) nuevasVistas[clave] = p.ultima
                        _progreso.value = _progreso.value.let { it.copy(hechos = it.hechos + 1, nuevos = it.nuevos + if (r == "nuevo") 1 else 0, actualizados = it.actualizados + if (r == "actualizado") 1 else 0) }
                    }
                } }
            }
            ajustes.jfVistas = JSONObject(nuevasVistas.toMap()).toString()
            ajustes.jfUltima = System.currentTimeMillis()
            _progreso.value = _progreso.value.copy(estado = "listo", mensaje = "", detalle = resumen + if (errores > 0) " Con error: $errores (primero: $primero)." else "")
        } catch (e: Exception) { _progreso.value = _progreso.value.copy(estado = "error", mensaje = e.message ?: "Error") }
    }

    /** Sincronización automática: al abrir la app y cada 30 min se mira si pasaron 6 horas desde la última. */
    fun iniciarAuto(scope: kotlinx.coroutines.CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(40_000)
            while (true) {
                if (ajustes.jfAuto && listo && System.currentTimeMillis() - ajustes.jfUltima > 6 * 3600_000L - 60_000L) runCatching { traer() }
                kotlinx.coroutines.delay(30 * 60_000L)
            }
        }
    }
}
