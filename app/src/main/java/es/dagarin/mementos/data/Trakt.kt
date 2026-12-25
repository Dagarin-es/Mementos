package es.dagarin.mementos.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class SubidaTrakt(val estado: String = "libre", val hechos: Int = 0, val total: Int = 0, val mensaje: String = "")
data class CodigoTrakt(val deviceCode: String, val userCode: String, val url: String, val intervalo: Int, val caduca: Int)
data class ProgresoTrakt(val estado: String = "libre", val hechos: Int = 0, val total: Int = 0, val nuevos: Int = 0, val actualizados: Int = 0, val sinId: Int = 0, val mensaje: String = "", val detalle: String = "")
class TraktError(mensaje: String) : Exception(mensaje)

/** Lo que dice Trakt de un título, ya junto: visto, nota, pendiente y capítulos con su fecha. */
class PlanTrakt(val tipo: String, val tmdbId: Long, val titulo: String, val anio: Int) {
    var estado = "pendiente"; var nota = 0; var vistoEn = 0L
    /** Trakt dice que has visto todos los capítulos ya emitidos (aired_episodes de Trakt, sin especiales). */
    var completa = false
    /** Trakt la tiene como «dropped» (dejada de ver). */
    var dejada = false
    val eps = mutableListOf<String>(); val fechas = mutableMapOf<String, Long>()
}

/**
 * Trakt: conexión por código de dispositivo, traer lo ya visto y puntuado, y enviar lo nuevo. Sin servidor de Mementos.
 * El Client ID/Secret de la aplicación de Daniel y la sesión se guardan cifrados (Ajustes). Nunca se borra nada de Trakt salvo una nota que se quita.
 */
class TraktApi(private val ajustes: Ajustes, private val tmdb: TmdbApi, private val dao: MementosDao) {
    private val cli = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val api = "https://api.trakt.tv"
    private val json = "application/json".toMediaType()
    private val _progreso = MutableStateFlow(ProgresoTrakt())
    val progreso: StateFlow<ProgresoTrakt> = _progreso

    val tieneApp get() = ajustes.traktId.isNotBlank()
    private var verificador: Pair<String, String>? = null // deviceCode → verifier PKCE
    private fun b64(b: ByteArray) = android.util.Base64.encodeToString(b, android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP)
    /** El secreto solo se manda si la app lo tiene (las apps nuevas de Trakt usan PKCE y no lo tienen). */
    private fun conSecreto(o: JSONObject) = o.apply { if (ajustes.traktSecreto.isNotBlank()) put("client_secret", ajustes.traktSecreto) }
    val conectado get() = ajustes.traktSesion.isNotBlank()
    private val cacheProximo = mutableMapOf<Long, Pair<Long, Triple<String, Int, Int>?>>()

    init { tmdb.fechaDeReserva = { id -> proximoEpisodio(id) } }

    /** Próximo capítulo según Trakt (`/shows/{id}/next_episode`), con el día en hora de España. Caché de 12 h. */
    private suspend fun proximoEpisodio(tmdbId: Long): Triple<String, Int, Int>? {
        if (!conectado || !tieneApp) return null
        cacheProximo[tmdbId]?.let { (cuando, v) -> if (System.currentTimeMillis() - cuando < 12 * 3600_000L) return v }
        val v = runCatching {
            val busq = JSONArray(pedirTexto("/search/tmdb/$tmdbId?type=show").first)
            val trakt = busq.optJSONObject(0)?.optJSONObject("show")?.optJSONObject("ids")?.optLong("trakt") ?: 0L
            if (trakt <= 0) null else {
                val txt = pedirTexto("/shows/$trakt/next_episode?extended=full").first
                if (txt.isBlank()) null else {
                    val e = JSONObject(txt); val f = e.optString("first_aired")
                    if (f.isBlank() || f == "null") null
                    else Triple(java.time.OffsetDateTime.parse(f).atZoneSameInstant(java.time.ZoneId.of("Europe/Madrid")).toLocalDate().toString(), e.optInt("season"), e.optInt("number"))
                }
            }
        }.getOrNull()
        cacheProximo[tmdbId] = System.currentTimeMillis() to v
        return v
    }
    val usuario get() = runCatching { JSONObject(ajustes.traktSesion).optString("usuario") }.getOrDefault("")

    private fun req(ruta: String, token: String? = null) = Request.Builder().url(api + ruta)
        .header("Content-Type", "application/json").header("trakt-api-version", "2").header("trakt-api-key", ajustes.traktId)
        .apply { if (token != null) header("Authorization", "Bearer $token") }

    private suspend fun post(ruta: String, cuerpo: JSONObject, token: String? = null): Pair<Int, String> = withContext(Dispatchers.IO) {
        try { cli.newCall(req(ruta, token).post(cuerpo.toString().toRequestBody(json)).build()).execute().use { it.code to it.body?.string().orEmpty() } }
        catch (e: java.io.IOException) { throw TraktError("No se pudo conectar con Trakt") }
    }

    // ── Conexión ──
    suspend fun pedirCodigo(): CodigoTrakt {
        if (ajustes.traktId.isBlank()) throw TraktError("Falta el Client ID de Trakt")
        val cuerpo = JSONObject().put("client_id", ajustes.traktId)
        val ver = b64(java.security.SecureRandom().let { r -> ByteArray(48).also { r.nextBytes(it) } })
        if (ajustes.traktSecreto.isBlank()) cuerpo.put("code_challenge", b64(java.security.MessageDigest.getInstance("SHA-256").digest(ver.toByteArray()))).put("code_challenge_method", "S256")
        val (c, b) = post("/oauth/device/code", cuerpo)
        if (c != 200) throw TraktError("Trakt respondió $c al pedir el código. Revisa el Client ID")
        val j = JSONObject(b)
        verificador = j.getString("device_code") to ver
        return CodigoTrakt(j.getString("device_code"), j.getString("user_code"), j.getString("verification_url"), j.optInt("interval", 5), j.optInt("expires_in", 600))
    }

    /** "pendiente", "ok", "caducado" o "denegado". */
    suspend fun sondear(deviceCode: String): String {
        val cuerpo = JSONObject().put("code", deviceCode).put("client_id", ajustes.traktId)
        if (ajustes.traktSecreto.isNotBlank()) conSecreto(cuerpo) else verificador?.takeIf { it.first == deviceCode }?.let { cuerpo.put("code_verifier", it.second) }
        val (c, b) = post("/oauth/device/token", cuerpo)
        return when (c) {
            200 -> {
                val j = JSONObject(b)
                val ses = JSONObject().put("access_token", j.getString("access_token")).put("refresh_token", j.getString("refresh_token"))
                    .put("expires_at", j.optLong("created_at", System.currentTimeMillis() / 1000) + j.optLong("expires_in", 7_776_000)).put("usuario", "")
                runCatching { withContext(Dispatchers.IO) { cli.newCall(req("/users/settings", ses.getString("access_token")).build()).execute().use { r ->
                    if (r.isSuccessful) ses.put("usuario", JSONObject(r.body?.string().orEmpty()).optJSONObject("user")?.optString("username").orEmpty()) } } }
                ajustes.traktSesion = ses.toString()
                "ok"
            }
            400, 429 -> "pendiente"
            418 -> "denegado"
            404, 409, 410 -> "caducado"
            else -> throw TraktError("Trakt respondió $c")
        }
    }

    suspend fun desconectar() {
        runCatching { val s = JSONObject(ajustes.traktSesion); post("/oauth/revoke", conSecreto(JSONObject().put("token", s.getString("access_token")).put("client_id", ajustes.traktId))) }
        ajustes.traktSesion = ""
    }

    private suspend fun token(): String {
        val s = runCatching { JSONObject(ajustes.traktSesion) }.getOrNull() ?: throw TraktError("Trakt no está conectado")
        if (s.optLong("expires_at") - System.currentTimeMillis() / 1000 > 86_400) return s.getString("access_token")
        val (c, b) = post("/oauth/token", conSecreto(JSONObject().put("refresh_token", s.getString("refresh_token")).put("client_id", ajustes.traktId)
            .put("redirect_uri", "urn:ietf:wg:oauth:2.0:oob").put("grant_type", "refresh_token")))
        if (c != 200) { ajustes.traktSesion = ""; throw TraktError("La sesión de Trakt ha caducado: vuelve a conectar") }
        val j = JSONObject(b)
        s.put("access_token", j.getString("access_token")).put("refresh_token", j.getString("refresh_token"))
            .put("expires_at", j.optLong("created_at", System.currentTimeMillis() / 1000) + j.optLong("expires_in", 7_776_000))
        ajustes.traktSesion = s.toString()
        return s.getString("access_token")
    }

    /** Pide una ruta: devuelve el texto y el número de páginas que dice Trakt. Si Trakt pide esperar (429), espera y reintenta. */
    private suspend fun pedirTexto(ruta: String): Pair<String, Int> {
        val tk = token()
        var intento = 0
        while (true) {
            val res = withContext(Dispatchers.IO) {
                try { cli.newCall(req(ruta, tk).build()).execute().use { r ->
                    Triple(r.code, r.body?.string().orEmpty(), (r.header("X-Pagination-Page-Count")?.toIntOrNull() ?: 0) to (r.header("Retry-After")?.toLongOrNull() ?: 5L)) } }
                catch (e: java.io.IOException) { throw TraktError("No se pudo conectar con Trakt") }
            }
            if (res.first == 429 && intento < 3) { intento++; kotlinx.coroutines.delay(minOf(30L, res.third.second) * 1000); continue }
            if (res.first !in 200..299) throw TraktError("Trakt respondió ${res.first} en $ruta")
            return res.second to res.third.first
        }
    }
    private suspend fun getObj(ruta: String): JSONObject = JSONObject(pedirTexto(ruta).first)

    /** Desde julio de 2026 Trakt pagina las listas (sin `page` solo da la primera, 100 elementos): se piden todas las páginas. */
    private suspend fun getTodo(ruta: String): JSONArray {
        val todo = JSONArray(); var antes = ""
        for (pagina in 1..200) {
            val (txt, paginas) = pedirTexto("$ruta${if (ruta.contains("?")) "&" else "?"}page=$pagina&limit=100")
            val j = JSONArray(txt); if (j.length() == 0) break
            val huella = j.get(0).toString(); if (huella == antes) break // el servidor no pagina: devolvió lo mismo
            antes = huella
            for (i in 0 until j.length()) todo.put(j.get(i))
            if (paginas > 0 && pagina >= paginas) break
            if (paginas == 0 && j.length() < 100) break
        }
        return todo
    }

    /** Desde 2026 la lista de series vistas ya no trae los capítulos: se piden por el progreso de cada serie (con los emitidos), 4 a la vez. */
    private suspend fun rellenarSinCapitulos(vs: JSONArray): Int {
        val faltan = (0 until vs.length()).map { vs.getJSONObject(it) }.filter { e ->
            val ts = e.optJSONArray("seasons")
            val tiene = (0 until (ts?.length() ?: 0)).any { j -> val t = ts!!.getJSONObject(j); t.optInt("number") > 0 && (t.optJSONArray("episodes")?.length() ?: 0) > 0 }
            !tiene && (e.optJSONObject("show")?.optJSONObject("ids")?.optLong("trakt") ?: 0L) > 0
        }
        val i = AtomicInteger(0); val hechas = AtomicInteger(0)
        coroutineScope {
            repeat(4) { launch(Dispatchers.IO) {
                while (true) {
                    val k = i.getAndIncrement(); if (k >= faltan.size) break
                    val e = faltan[k]; val show = e.getJSONObject("show")
                    runCatching {
                        val pr = getObj("/shows/${show.getJSONObject("ids").getLong("trakt")}/progress/watched?specials=false&hidden=true")
                        val seasons = JSONArray(); val ts = pr.optJSONArray("seasons") ?: JSONArray()
                        for (a in 0 until ts.length()) {
                            val t = ts.getJSONObject(a); val eps = JSONArray(); val cs = t.optJSONArray("episodes") ?: JSONArray()
                            for (b in 0 until cs.length()) { val c = cs.getJSONObject(b); if (c.optBoolean("completed")) eps.put(JSONObject().put("number", c.optInt("number")).put("last_watched_at", c.optString("last_watched_at"))) }
                            if (eps.length() > 0) seasons.put(JSONObject().put("number", t.optInt("number")).put("episodes", eps))
                        }
                        if (pr.optInt("aired") > 0) show.put("aired_episodes", pr.optInt("aired"))
                        if (seasons.length() > 0) { e.put("seasons", seasons); hechas.incrementAndGet() }
                    }
                }
            } }
        }
        return hechas.get()
    }

    // ── Traer ──
    private fun ms(s: String?) = runCatching { Instant.parse(s).toEpochMilli() }.getOrDefault(0L)
    private fun lista(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it) }

    /** Junta lo que dice Trakt en una entrada por título con id de TMDB; los demás se cuentan aparte. */
    fun planDe(vp: JSONArray, vs: JSONArray, np: JSONArray, ns: JSONArray, pp: JSONArray, ps: JSONArray, dj: JSONArray = JSONArray()): Pair<List<PlanTrakt>, Int> {
        val mapa = linkedMapOf<String, PlanTrakt>(); var sinId = 0
        fun entrada(tipo: String, x: JSONObject?): PlanTrakt? {
            val id = x?.optJSONObject("ids")?.optLong("tmdb") ?: 0L
            if (x == null || id <= 0) { sinId++; return null }
            return mapa.getOrPut("$tipo:$id") { PlanTrakt(tipo, id, x.optString("title"), x.optInt("year")) }
        }
        lista(pp).forEach { entrada("movie", it.optJSONObject("movie")) }
        lista(ps).forEach { entrada("tv", it.optJSONObject("show")) }
        lista(vp).forEach { e -> entrada("movie", e.optJSONObject("movie"))?.let { it.estado = "visto"; it.vistoEn = ms(e.optString("last_watched_at")).takeIf { t -> t > 0 } ?: ms(e.optString("last_updated_at")) } }
        lista(vs).forEach { e ->
            val p = entrada("tv", e.optJSONObject("show")) ?: return@forEach
            p.estado = "viendo"
            lista(e.optJSONArray("seasons") ?: JSONArray()).forEach { t ->
                val tn = t.optInt("number"); if (tn == 0) return@forEach // los especiales no cuentan
                lista(t.optJSONArray("episodes") ?: JSONArray()).forEach { c ->
                    val k = "${tn}x${c.optInt("number")}"; p.eps.add(k); val f = ms(c.optString("last_watched_at")); if (f > 0) p.fechas[k] = f
                }
            }
            p.vistoEn = ms(e.optString("last_watched_at"))
            val emitidos = e.optJSONObject("show")?.optInt("aired_episodes") ?: 0
            if (emitidos > 0 && p.eps.size >= emitidos) { p.completa = true; p.estado = "visto"; p.vistoEn = p.fechas.values.maxOrNull() ?: p.vistoEn }
        }
        lista(dj).forEach { e -> val x = e.optJSONObject("show") ?: e; if ((x.optJSONObject("ids")?.optLong("tmdb") ?: 0L) > 0) entrada("tv", x)?.dejada = true }
        lista(np).forEach { e -> entrada("movie", e.optJSONObject("movie"))?.let { it.nota = e.optInt("rating"); if (it.estado == "pendiente") { it.estado = "visto"; it.vistoEn = ms(e.optString("rated_at")) } } }
        lista(ns).forEach { e -> entrada("tv", e.optJSONObject("show"))?.let { it.nota = e.optInt("rating"); if (it.estado == "pendiente") { it.estado = "visto"; it.vistoEn = ms(e.optString("rated_at")) } } }
        return mapa.values.toList() to sinId
    }

    /** "nuevo", "actualizado" o "igual". Lo que ya tienes manda: solo se rellena lo que falta. */
    suspend fun aplicar(p: PlanTrakt): String {
        val ya = dao.diarioPorTmdb(p.tipo, p.tmdbId)
        if (ya == null) {
            val (meta, det) = runCatching { tmdb.ficha(p.tipo, p.tmdbId) }.getOrNull() ?: (ResultadoTmdb(p.tmdbId, p.tipo, p.titulo, p.anio, null, "") to null)
            val total = det?.totalEps ?: 0
            var estado = p.estado; var visto = p.vistoEn
            if (p.tipo == "tv" && p.eps.isNotEmpty()) {
                if (p.completa) { estado = "visto"; visto = p.vistoEn }
                else if (total > 0 && p.eps.size >= total) { estado = "visto"; visto = p.fechas.values.maxOrNull() ?: visto }
                else { estado = if (p.estado == "visto" && total == 0) "visto" else "viendo"; if (estado != "visto") visto = 0 }
            }
            if (p.tipo == "tv" && p.dejada && estado != "visto") { estado = "dejada"; visto = p.fechas.values.maxOrNull() ?: 0L }
            Diario.crear(dao, MediaItemDiario(tipo = p.tipo, tmdbId = p.tmdbId, titulo = meta.titulo.ifBlank { p.titulo }, anio = if (meta.anio > 0) meta.anio else p.anio,
                poster = meta.poster, sinopsis = meta.sinopsis, estreno = meta.estreno, estado = estado, nota = p.nota,
                vistoEn = if (estado == "visto") (if (visto > 0) visto else System.currentTimeMillis()) else if (estado == "dejada") visto else 0, eps = p.eps.joinToString(","), epsFechas = fechasATexto(p.fechas), totalEps = total))
            return "nuevo"
        }
        var n = ya
        if (n.nota == 0 && p.nota > 0) n = n.copy(nota = p.nota)
        if (p.tipo == "movie") { if (n.estado == "pendiente" && p.estado == "visto") n = n.copy(estado = "visto", vistoEn = if (p.vistoEn > 0) p.vistoEn else System.currentTimeMillis()) }
        else if (p.eps.isNotEmpty()) {
            val eps = (n.capitulos + p.eps).toList()
            if (eps.size != n.capitulos.size) n = n.copy(eps = eps.joinToString(","), epsFechas = fechasATexto(p.fechas + n.fechas))
        } else if (n.estado == "pendiente" && p.estado == "visto") n = n.copy(estado = "visto", vistoEn = if (p.vistoEn > 0) p.vistoEn else System.currentTimeMillis())
        // Trakt dice que la serie está completa y aquí sigue en «viendo»: pasa a «vista» con la fecha del último capítulo
        if (p.tipo == "tv" && p.completa && n.estado != "visto" && n.estado != "dejada") n = n.copy(estado = "visto", vistoEn = n.fechas.values.maxOrNull() ?: p.vistoEn.takeIf { it > 0 } ?: System.currentTimeMillis())
        // Trakt la tiene como «dropped»: aquí pasa a «dejada» (si no estaba ya vista)
        if (p.tipo == "tv" && p.dejada && (n.estado == "pendiente" || n.estado == "viendo")) n = n.copy(estado = "dejada", vistoEn = n.fechas.values.maxOrNull() ?: 0L)
        if (n == ya) return "igual"
        dao.diarioUpdate(n.copy(updatedAt = System.currentTimeMillis())) // sin las reglas de Diario.guardar: aquí manda lo que dice Trakt
        return "actualizado"
    }

    /** Trae todo de Trakt; el avance se ve en [progreso] aunque salgas de la pantalla. */
    suspend fun traer() {
        if (_progreso.value.estado == "corriendo") return
        _progreso.value = ProgresoTrakt("corriendo", mensaje = "Leyendo Trakt…")
        try {
            var resumen = ""; var rellenadas = 0
            val (plan, sinId) = coroutineScope {
                val r = listOf("/sync/watched/movies", "/sync/watched/shows?extended=full", "/sync/ratings/movies", "/sync/ratings/shows", "/sync/watchlist/movies", "/sync/watchlist/shows").map { async { getTodo(it) } }.map { it.await() }
                val dj = runCatching { getTodo("/users/hidden/dropped?type=show") }.getOrDefault(JSONArray())
                rellenadas = rellenarSinCapitulos(r[1])
                resumen = "Trakt: ${r[0].length()} películas vistas, ${r[1].length()} series con capítulos vistos, ${r[2].length() + r[3].length()} notas, ${r[4].length() + r[5].length()} pendientes."
                planDe(r[0], r[1], r[2], r[3], r[4], r[5], dj)
            }
            val series = plan.filter { it.tipo == "tv" }
            resumen += " Completas según Trakt: ${series.count { it.completa }}. En el plan: ${plan.size - series.size} películas y ${series.size} series." + (if (rellenadas > 0) " Capítulos pedidos aparte a Trakt para $rellenadas series." else "")
            var errores = 0; var primero = ""
            _progreso.value = _progreso.value.copy(total = plan.size, sinId = sinId, mensaje = "Añadiendo al diario…", detalle = resumen)
            val i = AtomicInteger(0)
            coroutineScope {
                repeat(4) { launch(Dispatchers.IO) {
                    while (true) {
                        val k = i.getAndIncrement(); if (k >= plan.size) break
                        val r = runCatching { aplicar(plan[k]) }.getOrElse { e -> synchronized(this) { errores++; if (primero.isEmpty()) primero = "${plan[k].titulo}: ${e.message}" }; "igual" }
                        _progreso.value = _progreso.value.let { it.copy(hechos = it.hechos + 1, nuevos = it.nuevos + if (r == "nuevo") 1 else 0, actualizados = it.actualizados + if (r == "actualizado") 1 else 0) }
                    }
                } }
            }
            _progreso.value = _progreso.value.copy(estado = "listo", mensaje = "", detalle = resumen + if (errores > 0) " Con error: $errores (primero: $primero)." else ""); ajustes.traktUltima = System.currentTimeMillis()
        } catch (e: Exception) { _progreso.value = _progreso.value.copy(estado = "error", mensaje = e.message ?: "Error") }
    }

    /** Sincronización automática: al abrir la app y cada 30 min se mira si pasaron 6 horas desde la última. */
    fun iniciarAuto(scope: kotlinx.coroutines.CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(20_000)
            while (true) {
                if (conectado && System.currentTimeMillis() - ajustes.traktUltima > 6 * 3600_000L - 60_000L) runCatching { traer() }
                kotlinx.coroutines.delay(30 * 60_000L)
            }
        }
    }

    // ── Subir todo (exportar) ──
    private val _subida = MutableStateFlow(SubidaTrakt())
    val subida: StateFlow<SubidaTrakt> = _subida

    private class Tanda(val ruta: String, val que: String) { val cuerpo = JSONObject(); var cuantos = 0 }
    private class Envio(val clave: String, val v: JSONObject, val n: Int)

    /** Sube a Trakt lo que está en Mementos y allí no. Antes lee lo que Trakt ya tiene, para no duplicar. Nunca borra. */
    suspend fun subirTodo() {
        if (_subida.value.estado == "corriendo") return
        _subida.value = SubidaTrakt("corriendo", mensaje = "Leyendo lo que ya tiene Trakt…")
        val puestos = mutableMapOf("vistos" to 0, "notas" to 0, "pendientes" to 0, "dejadas" to 0)
        fun resumen() = "Subidos: ${puestos["vistos"]} visionados, ${puestos["notas"]} notas, ${puestos["pendientes"]} pendientes y ${puestos["dejadas"]} dejadas."
        try {
            val r = coroutineScope { listOf("/sync/watched/movies", "/sync/watched/shows?extended=full", "/sync/ratings/movies", "/sync/ratings/shows", "/sync/watchlist/movies", "/sync/watchlist/shows").map { async { getTodo(it) } }.map { it.await() } }
            rellenarSinCapitulos(r[1])
            val dj = runCatching { getTodo("/users/hidden/dropped?type=show") }.getOrDefault(JSONArray()) // si no se puede leer, se vuelven a mandar
            fun tmdbDe(e: JSONObject) = (e.optJSONObject("movie") ?: e.optJSONObject("show"))?.optJSONObject("ids")?.optLong("tmdb") ?: 0L
            fun ids(a: JSONArray) = lista(a).map(::tmdbDe).toSet()
            val vistasPelis = ids(r[0]); val vistasSeries = ids(r[1]); val notasPelis = ids(r[2]); val notasSeries = ids(r[3]); val pendPelis = ids(r[4]); val pendSeries = ids(r[5]); val dejadas = ids(dj)
            val caps = mutableSetOf<String>()
            lista(r[1]).forEach { e -> lista(e.optJSONArray("seasons") ?: JSONArray()).forEach { t -> lista(t.optJSONArray("episodes") ?: JSONArray()).forEach { c -> caps += "${tmdbDe(e)}:${t.optInt("number")}x${c.optInt("number")}" } } }
            fun cuando(t: Long) = if (t > 0) Instant.ofEpochMilli(t).toString() else "released"
            val hist = mutableListOf<Envio>(); val notas = mutableListOf<Envio>(); val pend = mutableListOf<Envio>(); val dej = mutableListOf<Envio>()
            for (d in dao.diarioTodo()) {
                if (d.tmdbId <= 0 || (d.tipo != "movie" && d.tipo != "tv")) continue
                fun ficha() = JSONObject().put("ids", JSONObject().put("tmdb", d.tmdbId))
                if (d.tipo == "movie") {
                    if (d.estado == "visto" && d.tmdbId !in vistasPelis) (listOf(d.vistoEn) + d.volverAVer).forEach { hist += Envio("movies", ficha().put("watched_at", cuando(it)), 1) }
                    if (d.nota > 0 && d.tmdbId !in notasPelis) notas += Envio("movies", ficha().put("rating", d.nota), 1)
                    if (d.estado == "pendiente" && d.tmdbId !in pendPelis && d.tmdbId !in vistasPelis) pend += Envio("movies", ficha(), 1)
                } else {
                    val porTemp = sortedMapOf<Int, JSONArray>(); var n = 0
                    for (k in d.capitulos) {
                        val t = k.substringBefore('x').toIntOrNull() ?: 0; val e = k.substringAfter('x').toIntOrNull() ?: 0
                        if (t == 0 || e == 0 || "${d.tmdbId}:$k" in caps) continue
                        porTemp.getOrPut(t) { JSONArray() }.put(JSONObject().put("number", e).put("watched_at", cuando(d.fechas[k] ?: 0L))); n++
                    }
                    if (n > 0) hist += Envio("shows", ficha().put("seasons", JSONArray(porTemp.map { (t, eps) -> JSONObject().put("number", t).put("episodes", eps) })), n)
                    if (d.estado == "dejada" && d.tmdbId !in dejadas) dej += Envio("shows", ficha().put("hidden_at", Instant.now().toString()), 1)
                    if (d.nota > 0 && d.tmdbId !in notasSeries) notas += Envio("shows", ficha().put("rating", d.nota), 1)
                    if (d.estado == "pendiente" && d.capitulos.isEmpty() && d.tmdbId !in pendSeries && d.tmdbId !in vistasSeries) pend += Envio("shows", ficha(), 1)
                }
            }
            fun tandas(ruta: String, que: String, l: List<Envio>): List<Tanda> {
                val out = mutableListOf<Tanda>(); var n = 0
                for (x in l) {
                    if (out.isEmpty() || n + x.n > 100) { out += Tanda(ruta, que); n = 0 }
                    val a = out.last()
                    (a.cuerpo.optJSONArray(x.clave) ?: JSONArray().also { a.cuerpo.put(x.clave, it) }).put(x.v)
                    a.cuantos += x.n; n += x.n
                }
                return out
            }
            val envios = tandas("/sync/history", "vistos", hist) + tandas("/sync/ratings", "notas", notas) + tandas("/sync/watchlist", "pendientes", pend) + tandas("/users/hidden/dropped", "dejadas", dej)
            _subida.value = SubidaTrakt("corriendo", 0, envios.size, "Subiendo…")
            val limite = mutableSetOf<String>(); var noEstan = 0
            for (s in envios) {
                if (s.que !in limite) {
                    var intento = 0
                    while (true) {
                        val (c, b) = post(s.ruta, s.cuerpo, token())
                        if (c == 429 && intento < 4) { intento++; kotlinx.coroutines.delay(10_000); continue }
                        if (c == 420) { limite += s.que; break }
                        if (c !in 200..299) throw TraktError("Trakt respondió $c al subir ${s.que}")
                        val faltan = runCatching { JSONObject(b).optJSONObject("not_found")?.let { nf -> nf.keys().asSequence().sumOf { nf.optJSONArray(it)?.length() ?: 0 } } ?: 0 }.getOrDefault(0)
                        noEstan += faltan; puestos[s.que] = puestos.getValue(s.que) + maxOf(0, s.cuantos - faltan)
                        break
                    }
                    kotlinx.coroutines.delay(1100) // Trakt admite un envío por segundo
                }
                _subida.value = _subida.value.copy(hechos = _subida.value.hechos + 1)
            }
            _subida.value = _subida.value.copy(estado = "listo", mensaje = (if (envios.isEmpty()) "Trakt ya lo tenía todo." else resumen()) +
                (if (noEstan > 0) " Trakt no reconoce $noEstan." else "") +
                (if (limite.isNotEmpty()) " Trakt no admite más ${limite.joinToString(" ni ")} en tu cuenta (límite de las cuentas gratuitas)." else ""))
        } catch (e: Exception) { _subida.value = _subida.value.copy(estado = "error", mensaje = "${e.message ?: "Error"}. ${resumen()}") }
    }

    // ── Enviar ──
    private fun iso(t: Long) = Instant.ofEpochMilli(if (t > 0) t else System.currentTimeMillis()).toString()

    /** Qué hay que mandar a Trakt al cambiar una ficha: película vista, capítulos nuevos con su fecha y la nota. */
    fun cargas(antes: MediaItemDiario?, d: MediaItemDiario): List<Pair<String, JSONObject>> {
        if (d.tmdbId <= 0) return emptyList()
        val out = mutableListOf<Pair<String, JSONObject>>()
        fun ids() = JSONObject().put("tmdb", d.tmdbId)
        if (d.tipo == "movie" && d.estado == "visto" && antes?.estado != "visto")
            out += "/sync/history" to JSONObject().put("movies", JSONArray().put(JSONObject().put("ids", ids()).put("watched_at", iso(d.vistoEn))))
        if (d.tipo == "tv") {
            val nuevos = d.capitulos - (antes?.capitulos ?: emptySet())
            val porTemp = sortedMapOf<Int, JSONArray>()
            for (k in nuevos) { val (t, e) = k.split("x").map { it.toIntOrNull() ?: 0 }.let { it.getOrElse(0) { 0 } to it.getOrElse(1) { 0 } }; if (t == 0 || e == 0) continue
                porTemp.getOrPut(t) { JSONArray() }.put(JSONObject().put("number", e).put("watched_at", iso(d.fechas[k] ?: 0))) }
            if (porTemp.isNotEmpty()) out += "/sync/history" to JSONObject().put("shows", JSONArray().put(JSONObject().put("ids", ids())
                .put("seasons", JSONArray(porTemp.map { (n, eps) -> JSONObject().put("number", n).put("episodes", eps) }))))
        }
        // «Dejada»: en Trakt se oculta de «Dropped»/progreso (el historial se conserva); nunca se marca como pendiente. Al volver a verla, se quita de ahí.
        if (d.tipo == "tv" && d.estado == "dejada" && antes?.estado != "dejada") out += "/users/hidden/dropped" to JSONObject().put("shows", JSONArray().put(JSONObject().put("ids", ids()).put("hidden_at", iso(0))))
        if (d.tipo == "tv" && d.estado != "dejada" && antes?.estado == "dejada") out += "/users/hidden/dropped/remove" to JSONObject().put("shows", JSONArray().put(JSONObject().put("ids", ids())))
        val clave = if (d.tipo == "movie") "movies" else "shows"
        if (d.nota != (antes?.nota ?: 0)) {
            if (d.nota > 0) out += "/sync/ratings" to JSONObject().put(clave, JSONArray().put(JSONObject().put("ids", ids()).put("rating", d.nota).put("rated_at", iso(0))))
            else out += "/sync/ratings/remove" to JSONObject().put(clave, JSONArray().put(JSONObject().put("ids", ids())))
        }
        return out
    }

    /** Lo que contesta Trakt, en una línea que se pueda leer en Ajustes. Mismas reglas que server/src/trakt.ts. */
    private fun respuesta(titulo: String, ruta: String, codigo: Int, cuerpo: String): String {
        val j = runCatching { JSONObject(cuerpo) }.getOrNull()
        fun contar(o: JSONObject?) = o?.keys()?.asSequence()?.sumOf { o.optJSONArray(it)?.length() ?: o.optInt(it) } ?: 0
        val que = when { ruta == "/users/hidden/dropped" -> "dejada"; ruta == "/users/hidden/dropped/remove" -> "quitar de dejadas"; "ratings" in ruta -> "nota"; else -> "visionado" }
        if (codigo !in 200..299) return "«$titulo» ($que): Trakt ha respondido con el error $codigo."
        if (contar(j?.optJSONObject("not_found")) > 0) return "«$titulo» ($que): Trakt no reconoce el título."
        val cambios = if (j?.has("added") == true || j?.has("deleted") == true) ", cambios: ${contar(j.optJSONObject("added")) + contar(j.optJSONObject("deleted"))}" else ""
        return "«$titulo» ($que): Trakt la ha aceptado ($codigo$cambios)."
    }

    /** Manda los cambios a Trakt si está conectado. Si Trakt no responde, el diario no se resiente; lo que conteste queda en Ajustes. */
    suspend fun empujar(antes: MediaItemDiario?, d: MediaItemDiario) {
        if (!conectado) return
        runCatching { val tk = token(); for ((ruta, cuerpo) in cargas(antes, d)) {
            val (codigo, texto) = post(ruta, cuerpo, tk)
            // Se apunta lo de las dejadas siempre, y del resto solo lo que falla
            val linea = respuesta(d.titulo, ruta, codigo, texto)
            if (ruta.startsWith("/users/hidden/dropped") || codigo !in 200..299 || "no reconoce" in linea) ajustes.traktEnvio = linea
        } }.onFailure { ajustes.traktEnvio = "«${d.titulo}»: no se ha podido enviar a Trakt (${it.message})." }
    }
}
