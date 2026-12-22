package es.dagarin.mementos.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ResultadoTmdb(val tmdbId: Long, val tipo: String, val titulo: String, val anio: Int, val poster: String?, val sinopsis: String, val estreno: String = "")
data class TemporadaTmdb(val n: Int, val capitulos: Int, val poster: String? = null)
data class DetalleTmdb(val temporadas: List<TemporadaTmdb>) { val totalEps get() = temporadas.sumOf { it.capitulos } }
/** Temporadas y próxima emisión de una serie, para la vista de lista (se guardan en memoria 12 horas). */
data class InfoSerie(val temporadas: Int, val proxima: String, val proximaT: Int, val proximaE: Int, val capsPorTemporada: Map<Int, Int> = emptyMap(),
    /** La fecha es la de estreno previsto de la temporada (el capítulo aún no trae día). */ val prevista: Boolean = false,
    /** Carátula de cada temporada (TMDB), si la tiene. */ val posters: Map<Int, String> = emptyMap(),
    /** La fecha no es de TMDB sino de Trakt (segunda fuente, solo cuando TMDB no da ninguna). */ val fuenteTrakt: Boolean = false)
data class DondeVer(val link: String, val suscripcion: List<String>, val alquiler: List<String>, val compra: List<String>) { val vacio get() = suscripcion.isEmpty() && alquiler.isEmpty() && compra.isEmpty() }
data class CapInfo(val titulo: String, val sinopsis: String, val fecha: String, val duracion: Int, val imagen: String?, val nota: Double)
data class Estreno(val tmdbId: Long, val tipo: String, val titulo: String, val poster: String?, val fecha: String, val detalle: String, val pendiente: Boolean)
data class TempInfo(val nombre: String, val sinopsis: String, val fecha: String, val poster: String?, val capitulos: Int)
data class CapituloTmdb(val n: Int, val titulo: String, val fecha: String = "")

class TmdbError(mensaje: String) : Exception(mensaje)

/**
 * Búsqueda en TMDB (títulos, sinopsis y carátulas en español). La clave la pega Daniel en Ajustes; se guarda cifrada en el móvil.
 * Sirve la «clave de la API» (32 caracteres, va en la dirección) y el «token de acceso» (largo, va en una cabecera).
 */
class TmdbApi(private val ajustes: Ajustes) {
    /** Segunda fuente de fechas (Trakt): fecha del próximo capítulo (día en España), su temporada y su número. Solo se usa si TMDB no da fecha. */
    var fechaDeReserva: (suspend (Long) -> Triple<String, Int, Int>?)? = null
    private val cli = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()

    val configurado get() = ajustes.tmdbClave.isNotBlank()

    private suspend fun pedir(ruta: String, params: Map<String, String> = emptyMap()): JSONObject = withContext(Dispatchers.IO) {
        val k = ajustes.tmdbClave
        if (k.isBlank()) throw TmdbError("Falta la clave de TMDB (Ajustes → Series y películas)")
        val b = "https://api.themoviedb.org/3$ruta".toHttpUrl().newBuilder().addQueryParameter("language", "es-ES")
        params.forEach { (a, v) -> b.addQueryParameter(a, v) }
        val rb = Request.Builder().header("Accept", "application/json")
        if (k.length > 40) rb.header("Authorization", "Bearer $k") else b.addQueryParameter("api_key", k)
        try {
            cli.newCall(rb.url(b.build()).build()).execute().use { r ->
                if (r.code == 401) throw TmdbError("TMDB no acepta la clave. Revísala en Ajustes → Series y películas")
                if (!r.isSuccessful) throw TmdbError("TMDB respondió ${r.code}")
                JSONObject(r.body?.string().orEmpty())
            }
        } catch (e: java.io.IOException) { throw TmdbError("No se pudo conectar con TMDB") }
    }

    /** Respuesta tal cual de TMDB (para la pantalla Mementos). */
    suspend fun crudo(ruta: String, params: Map<String, String> = emptyMap()): JSONObject = pedir(ruta, params)

    private fun anio(f: String?) = f?.take(4)?.toIntOrNull() ?: 0
    private fun poster(p: String?) = p?.takeIf { it.isNotBlank() && it != "null" }?.let { "https://image.tmdb.org/t/p/w342$it" }

    suspend fun buscar(q: String, tipo: String): List<ResultadoTmdb> {
        if (q.isBlank()) return emptyList()
        val j = pedir("/search/$tipo", mapOf("query" to q.trim(), "include_adult" to "false"))
        val a = j.optJSONArray("results") ?: return emptyList()
        return (0 until minOf(a.length(), 20)).mapNotNull { i ->
            val r = a.getJSONObject(i)
            val titulo = (if (tipo == "tv") r.optString("name") else r.optString("title"))
            val id = r.optLong("id")
            if (id <= 0 || titulo.isBlank()) null
            else ResultadoTmdb(id, tipo, titulo, anio(if (tipo == "tv") r.optString("first_air_date") else r.optString("release_date")),
                poster(r.optString("poster_path")), r.optString("overview"), r.optString(if (tipo == "tv") "first_air_date" else "release_date"))
        }
    }

    private val cacheInfo = java.util.concurrent.ConcurrentHashMap<Long, Pair<Long, InfoSerie>>()
    /** Olvida lo guardado de una serie (al añadirla) para que el calendario la lea de TMDB al momento. */
    fun olvidarInfo(id: Long) { cacheInfo.remove(id) }
    suspend fun infoSerie(id: Long): InfoSerie? {
        cacheInfo[id]?.let { (t, v) -> if (System.currentTimeMillis() - t < 12 * 3600_000L) return v }
        val j = runCatching { pedir("/tv/$id") }.getOrNull() ?: return null
        val a = j.optJSONArray("seasons")
        val n = j.optJSONObject("next_episode_to_air")
        var fecha = n?.optString("air_date").orEmpty().takeIf { it != "null" }.orEmpty()
        val sn = n?.optInt("season_number") ?: 0
        var prevista = false
        var deTrakt = false; var sn2 = sn; var en2 = n?.optInt("episode_number") ?: 0
        // El capítulo puede venir sin día aunque la temporada ya tenga estreno previsto (caso «Silo» T4)
        if (fecha.isBlank() && sn > 0) {
            val d = runCatching { pedir("/tv/$id/season/$sn") }.getOrNull()?.optString("air_date").orEmpty()
            if (d.isNotBlank() && d != "null") { fecha = d; prevista = true }
        }
        // Serie nueva sin «próximo capítulo» en TMDB (caso de una serie que estrena en enero): se usa el estreno de su primera temporada futura o el de la serie
        if (fecha.isBlank()) {
            val hoyS = java.time.LocalDate.now().toString()
            val temp = (0 until (a?.length() ?: 0)).map { a!!.getJSONObject(it) }
                .filter { it.optInt("season_number") > 0 && it.optString("air_date").let { d -> d.isNotBlank() && d != "null" && d >= hoyS } }
                .minByOrNull { it.optString("air_date") }
            val fa = j.optString("first_air_date").takeIf { it.isNotBlank() && it != "null" && it >= hoyS }.orEmpty()
            if (temp != null) { fecha = temp.optString("air_date"); if (sn == 0) { sn2 = temp.optInt("season_number"); en2 = 1 }; prevista = true }
            else if (fa.isNotBlank()) { fecha = fa; if (sn == 0) { sn2 = 1; en2 = 1 } }
        }
        // Ni el capítulo ni la temporada traen día: se mira en Trakt (si está conectado). TMDB manda siempre.
        if (fecha.isBlank()) runCatching { fechaDeReserva?.invoke(id) }.getOrNull()?.let { (f, t, e) -> fecha = f; sn2 = t; en2 = e; prevista = true; deTrakt = true }
        val v = InfoSerie(
            (0 until (a?.length() ?: 0)).map { a!!.getJSONObject(it) }.count { it.optInt("season_number") > 0 && (it.optInt("episode_count") > 0 || it.optString("air_date").isNotBlank()) },
            fecha, sn2, en2,
            (0 until (a?.length() ?: 0)).map { a!!.getJSONObject(it) }.filter { it.optInt("season_number") > 0 && it.optInt("episode_count") > 0 }.associate { it.getInt("season_number") to it.getInt("episode_count") },
            prevista,
            (0 until (a?.length() ?: 0)).map { a!!.getJSONObject(it) }.filter { it.optInt("season_number") > 0 && it.optString("poster_path").let { x -> x.isNotBlank() && x != "null" } }
                .associate { it.getInt("season_number") to (poster(it.optString("poster_path")) ?: "") }.filterValues { it.isNotBlank() },
            deTrakt)
        cacheInfo[id] = System.currentTimeMillis() to v
        return v
    }

    suspend fun detalleSerie(id: Long): DetalleTmdb {
        val a = pedir("/tv/$id").optJSONArray("seasons") ?: return DetalleTmdb(emptyList())
        return DetalleTmdb((0 until a.length()).map { a.getJSONObject(it) }
            .filter { it.optInt("season_number") > 0 && it.optInt("episode_count") > 0 }
            .map { TemporadaTmdb(it.getInt("season_number"), it.getInt("episode_count"), poster(it.optString("poster_path"))) })
    }

    /** Ficha de TMDB con título, carátula y estreno (y, en series, sus temporadas). */
    suspend fun ficha(tipo: String, id: Long): Pair<ResultadoTmdb, DetalleTmdb?> {
        val j = pedir("/$tipo/$id")
        val r = ResultadoTmdb(id, tipo, (if (tipo == "tv") j.optString("name") else j.optString("title")), anio(if (tipo == "tv") j.optString("first_air_date") else j.optString("release_date")),
            poster(j.optString("poster_path")), j.optString("overview"), if (tipo == "tv") j.optString("first_air_date") else j.optString("release_date"))
        val d = if (tipo == "tv") j.optJSONArray("seasons")?.let { a -> DetalleTmdb((0 until a.length()).map { a.getJSONObject(it) }
            .filter { it.optInt("season_number") > 0 && it.optInt("episode_count") > 0 }.map { TemporadaTmdb(it.getInt("season_number"), it.getInt("episode_count"), poster(it.optString("poster_path"))) }) } ?: DetalleTmdb(emptyList()) else null
        return r to d
    }

    private val cacheDonde = mutableMapOf<String, Pair<Long, DondeVer>>()

    /** Dónde verla en España (TMDB / JustWatch): suscripción, alquiler y compra. */
    suspend fun dondeVer(tipo: String, id: Long): DondeVer? {
        val k = "$tipo/$id"
        cacheDonde[k]?.let { (t, v) -> if (System.currentTimeMillis() - t < 12 * 3600_000L) return v }
        val es = runCatching { pedir("/$tipo/$id/watch/providers") }.getOrNull()?.optJSONObject("results")?.optJSONObject("ES") ?: return null
        fun nombres(c: String) = es.optJSONArray(c)?.let { a -> (0 until a.length()).map { a.getJSONObject(it).optString("provider_name") } }.orEmpty()
        val v = DondeVer(es.optString("link"), nombres("flatrate"), nombres("rent"), nombres("buy"))
        cacheDonde[k] = System.currentTimeMillis() to v
        return v
    }

    /** Información de un capítulo (título, sinopsis, fecha, duración, imagen y nota media). */
    suspend fun capitulo(id: Long, t: Int, e: Int): CapInfo {
        val j = pedir("/tv/$id/season/$t/episode/$e")
        return CapInfo(j.optString("name"), j.optString("overview"), j.optString("air_date").takeIf { it != "null" }.orEmpty(), j.optInt("runtime"),
            j.optString("still_path").takeIf { it.isNotBlank() && it != "null" }?.let { "https://image.tmdb.org/t/p/w300$it" }, j.optDouble("vote_average", 0.0))
    }

    suspend fun infoTemporada(id: Long, n: Int): TempInfo {
        val j = pedir("/tv/$id/season/$n")
        return TempInfo(j.optString("name"), j.optString("overview"), j.optString("air_date").takeIf { it != "null" }.orEmpty(),
            j.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }?.let { "https://image.tmdb.org/t/p/w342$it" }, j.optJSONArray("episodes")?.length() ?: 0)
    }

    suspend fun temporada(id: Long, n: Int): List<CapituloTmdb> {
        val a = pedir("/tv/$id/season/$n").optJSONArray("episodes") ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it) }.map { CapituloTmdb(it.optInt("episode_number"), it.optString("name"), it.optString("air_date")) }
    }
}

/** Reglas del diario: mismas que en el servidor (nota entera de 0 a 10, una serie con todos los capítulos está vista, fecha por capítulo). */
object Diario {
    suspend fun crear(dao: MementosDao, m: MediaItemDiario): MediaItemDiario {
        if (m.tmdbId > 0) dao.diarioPorTmdb(m.tipo, m.tmdbId)?.let { return it }
        if (m.tipo == "book") dao.diarioLibro(m.extId, m.titulo, m.autor)?.let { return it }
        val ahora = System.currentTimeMillis()
        // Un libro leído importado puede quedar sin fecha (-1 = sin fecha a propósito): no se inventa «hoy»
        val sinFecha = m.tipo == "book" && m.vistoEn < 0
        val nuevo = m.copy(nota = m.nota.coerceIn(0, 10), vistoEn = if (sinFecha) 0L else if (m.estado == "visto" && m.vistoEn == 0L) ahora else m.vistoEn, updatedAt = ahora)
        return nuevo.copy(id = dao.diarioInsert(nuevo))
    }

    /** Guarda [m] con los cambios ya hechos: ajusta fecha de visionado y estado de las series según sus capítulos. */
    suspend fun guardar(dao: MementosDao, antes: MediaItemDiario, m: MediaItemDiario): MediaItemDiario {
        val ahora = System.currentTimeMillis()
        var n = m.copy(nota = m.nota.coerceIn(0, 10), updatedAt = ahora)
        val sinFecha = n.tipo == "book" && n.vistoEn < 0 // un libro leído sin fecha: no se inventa «hoy»
        if (sinFecha) n = n.copy(vistoEn = 0)
        if (n.estado == "visto" && n.vistoEn == 0L && !sinFecha && !(n.tipo == "book" && antes.estado == "visto")) n = n.copy(vistoEn = ahora)
        // «Dejada» guarda la fecha de lo último que viste (el último capítulo con fecha); los demás estados que no son «visto» no tienen fecha
        if (n.estado != antes.estado && n.estado == "dejada") n = n.copy(vistoEn = n.fechas.values.maxOrNull() ?: 0L)
        else if (n.estado != antes.estado && n.estado != "visto") n = n.copy(vistoEn = 0)
        n = n.copy(epsFechas = fechasATexto(n.fechas.filterKeys { it in n.capitulos }))
        if (n.tipo == "tv" && n.eps != antes.eps) {
            val vistos = n.capitulos.size
            if (n.totalEps > 0 && vistos >= n.totalEps) n = n.copy(estado = "visto", vistoEn = n.fechas.values.maxOrNull() ?: n.vistoEn.takeIf { it > 0 } ?: ahora)
            else if (n.estado == "dejada") n = n.copy(vistoEn = n.fechas.values.maxOrNull() ?: n.vistoEn) // una serie dejada sigue dejada aunque marques o quites capítulos
            else if (vistos > 0 && n.totalEps > 0 && (n.estado == "pendiente" || n.estado == "visto")) n = n.copy(estado = "viendo", vistoEn = 0)
            else if (vistos > 0 && n.estado == "pendiente") n = n.copy(estado = "viendo")
        }
        dao.diarioUpdate(n)
        return n
    }
}
