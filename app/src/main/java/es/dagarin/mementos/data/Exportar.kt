package es.dagarin.mementos.data

import android.content.Context
import es.dagarin.mementos.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Exportar lo tuyo en formatos de otras aplicaciones, sin servidor. Mismas reglas que server/src/exportar.ts. */
object Exportar {
    private fun dia(t: Long) = if (t > 0) Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate().toString() else ""
    private val formula = Regex("^[=+\\-@\\t]")

    /** Una línea de CSV; se entrecomilla lo que lleva separador, comillas o saltos, y lo que parece fórmula no se ejecuta. */
    fun fila(celdas: List<Any?>, sep: Char = ',') = celdas.joinToString(sep.toString()) { c ->
        var s = c?.toString().orEmpty()
        if (formula.containsMatchIn(s)) s = "'$s"
        if (s.any { it == sep || it == '"' || it == '\r' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
    }
    private fun csv(filas: List<List<Any?>>, sep: Char = ',') = filas.joinToString("\r\n") { fila(it, sep) } + "\r\n"
    private fun num(n: Number) = if (n.toLong() == 0L) "" else n.toString()

    fun letterboxd(items: List<MediaItemDiario>): String {
        val filas = mutableListOf<List<Any?>>(listOf("tmdbID", "Title", "Year", "WatchedDate", "Rating10", "Rewatch", "Review"))
        for (x in items.filter { it.tipo == "movie" && it.estado == "visto" }) {
            val base = listOf(num(x.tmdbId), x.titulo, num(x.anio))
            filas += base + listOf(dia(x.vistoEn), num(x.nota), "false", x.comentario)
            for (r in x.volverAVer) filas += base + listOf(dia(r), num(x.nota), "true", "")
        }
        return csv(filas)
    }

    /** CSV del importador de Trakt. Mismas reglas que server/src/exportar.ts. */
    fun trakt(items: List<MediaItemDiario>, ahora: Long = System.currentTimeMillis()): String {
        val filas = mutableListOf<List<Any?>>(listOf("tmdb_id", "media_type", "title", "year", "season", "episode", "watched_at", "watchlisted_at", "rating"))
        fun cuando(t: Long) = if (t > 0) Instant.ofEpochMilli(t).toString() else "unknown"
        for (x in items) {
            if (x.tipo != "movie" && x.tipo != "tv") continue
            if (x.tmdbId <= 0 && x.anio <= 0) continue // sin id ni año Trakt no puede saber cuál es
            fun fila(tipo: String, t: Any, e: Any, visto: String, pendiente: String, nota: Any) {
                filas += listOf(num(x.tmdbId), tipo, x.titulo, num(x.anio), t, e, visto, pendiente, nota)
            }
            val pendiente = if (x.estado == "pendiente") Instant.ofEpochMilli(if (x.updatedAt > 0) x.updatedAt else ahora).toString() else ""
            if (x.tipo == "movie") {
                if (x.estado == "visto") (listOf(x.vistoEn) + x.volverAVer).forEachIndexed { i, t -> fila("movie", "", "", cuando(t), "", if (i == 0) num(x.nota) else "") }
                else if (pendiente.isNotEmpty() || x.nota > 0) fila("movie", "", "", "", pendiente, num(x.nota))
            } else {
                for (k in x.capitulos) {
                    val t = k.substringBefore('x').toIntOrNull() ?: 0; val e = k.substringAfter('x').toIntOrNull() ?: 0
                    if (t != 0 && e != 0) fila("episode", t, e, cuando(x.fechas[k] ?: 0L), "", "")
                }
                val enEspera = if (x.capitulos.isEmpty()) pendiente else ""
                if (x.nota > 0 || enEspera.isNotEmpty()) fila("show", "", "", "", enEspera, num(x.nota))
            }
        }
        return csv(filas)
    }

    private val estante = mapOf("visto" to "read", "viendo" to "currently-reading", "pendiente" to "to-read", "dejada" to "did-not-finish")
    /** Formato de Goodreads (lo importa StoryGraph). La nota de 10 pasa a estrellas de 5. */
    fun goodreads(items: List<MediaItemDiario>): String {
        val filas = mutableListOf<List<Any?>>(listOf("Title", "Author", "ISBN", "ISBN13", "My Rating", "Date Read", "Date Added", "Bookshelves", "Exclusive Shelf", "My Review", "Read Count"))
        for (x in items.filter { it.tipo == "book" }) {
            val isbn = if (x.extId.startsWith("isbn:")) x.extId.removePrefix("isbn:") else ""
            val leido = x.estado == "visto"
            val fecha = if (leido) dia(maxOf(x.vistoEn, x.volverAVer.maxOrNull() ?: 0L)).replace('-', '/') else ""
            val donde = estante[x.estado] ?: "to-read"
            filas += listOf(x.titulo, x.autor, if (isbn.length == 10) isbn else "", if (isbn.length == 13) isbn else "",
                if (x.nota > 0) maxOf(1, (x.nota + 1) / 2) else 0, fecha,
                dia(if (x.vistoEn > 0) x.vistoEn else if (x.updatedAt > 0) x.updatedAt else System.currentTimeMillis()).replace('-', '/'),
                donde, donde, x.comentario, if (leido) 1 + x.volverAVer.size else 0)
        }
        return csv(filas)
    }

    class Escucha(val at: Long, val musica: Boolean, val de: String, val titulo: String, val disco: String, val minutos: Int)

    private val estados = mapOf(
        "tv" to mapOf("pendiente" to "Pendiente", "viendo" to "Viendo", "visto" to "Vista", "dejada" to "Dejada"),
        "movie" to mapOf("pendiente" to "Pendiente", "visto" to "Vista"),
        "book" to mapOf("pendiente" to "Quiero leer", "viendo" to "Leyendo", "visto" to "Leído", "dejada" to "Abandonado"),
    )
    /** Para Excel o Sheets en español: separado por punto y coma, con marca UTF-8. */
    fun hojas(items: List<MediaItemDiario>, escuchas: List<Escucha>): Map<String, String> {
        fun hoja(filas: List<List<Any?>>) = "\uFEFF" + csv(filas, ';')
        fun de(tipo: String) = items.filter { it.tipo == tipo }.sortedBy { it.titulo.lowercase() }
        fun estado(x: MediaItemDiario) = estados[x.tipo]?.get(x.estado) ?: x.estado
        return linkedMapOf(
            "series.csv" to hoja(listOf(listOf("Título", "Año", "Estado", "Capítulos vistos", "Capítulos", "Nota", "Comentario", "Terminada", "Id TMDB")) +
                de("tv").map { listOf(it.titulo, num(it.anio), estado(it), it.capitulos.size, num(it.totalEps), num(it.nota), it.comentario, dia(it.vistoEn), num(it.tmdbId)) }),
            "capitulos.csv" to hoja(listOf(listOf("Serie", "Temporada", "Capítulo", "Visto")) + de("tv").flatMap { x ->
                x.capitulos.map { k -> listOf(x.titulo, k.substringBefore('x'), k.substringAfter('x'), dia(x.fechas[k] ?: 0L)) } }),
            "peliculas.csv" to hoja(listOf(listOf("Título", "Año", "Estado", "Nota", "Comentario", "Vista", "Vuelta a ver", "Id TMDB")) +
                de("movie").map { x -> listOf(x.titulo, num(x.anio), estado(x), num(x.nota), x.comentario, dia(x.vistoEn), x.volverAVer.joinToString(" ") { dia(it) }, num(x.tmdbId)) }),
            "libros.csv" to hoja(listOf(listOf("Título", "Autor", "Año", "Estado", "Nota", "Comentario", "Leído")) +
                de("book").map { listOf(it.titulo, it.autor, num(it.anio), estado(it), num(it.nota), it.comentario, dia(it.vistoEn)) }),
            "escuchas.csv" to hoja(listOf(listOf("Fecha", "Tipo", "Podcast o artista", "Título", "Disco", "Minutos")) +
                escuchas.sortedBy { it.at }.map { listOf(dia(it.at), if (it.musica) "Música" else "Podcast", it.de, it.titulo, it.disco, num(it.minutos)) }),
        )
    }

    class CancionLista(val titulo: String, val artista: String, val album: String, val segundos: Int, val ruta: String, val sufijo: String)
    private fun limpio(s: String) = s.replace(Regex("[\\\\/:*?\"<>|\\r\\n]+"), " ").trim()
    fun m3u(canciones: List<CancionLista>) = "#EXTM3U\n" + canciones.joinToString("") { c ->
        "#EXTINF:${if (c.segundos > 0) c.segundos else -1},${"${c.artista} - ${c.titulo}".replace(Regex("[\\r\\n]+"), " ")}\n" +
            c.ruta.ifBlank { "${limpio(c.artista)}/${limpio(c.album)}/${limpio(c.titulo)}.${c.sufijo.ifBlank { "mp3" }}" } + "\n"
    }
    fun ficherosM3u(listas: List<Pair<String, List<CancionLista>>>): Map<String, String> {
        val out = linkedMapOf<String, String>()
        for ((nombre, canciones) in listas) {
            val base = limpio(nombre).ifBlank { "lista" }
            var n = base; var i = 2
            while ("$n.m3u8" in out) n = "$base ${i++}"
            out["$n.m3u8"] = m3u(canciones)
        }
        return out
    }

    fun zip(ficheros: Map<String, String>): ByteArray {
        val b = ByteArrayOutputStream()
        ZipOutputStream(b).use { z -> for ((nombre, texto) in ficheros) { z.putNextEntry(ZipEntry(nombre)); z.write(texto.toByteArray()); z.closeEntry() } }
        return b.toByteArray()
    }

    /** El contenido del fichero elegido: "trakt", "letterboxd", "goodreads", "csv" o "m3u". */
    suspend fun crear(ctx: Context, que: String): ByteArray = withContext(Dispatchers.IO) {
        val app = ctx.app
        val dao = app.repo.dao
        when (que) {
            "trakt" -> trakt(dao.diarioTodo()).toByteArray()
            "letterboxd" -> letterboxd(dao.diarioTodo()).toByteArray()
            "goodreads" -> goodreads(dao.diarioTodo()).toByteArray()
            "m3u" -> {
                check(app.ajustes.musica.configurado) { "El servidor de música no está configurado (Ajustes → Música)" }
                val f = ficherosM3u(app.musica.listasParaExportar())
                check(f.isNotEmpty()) { "No hay ninguna lista de música" }
                zip(f)
            }
            else -> {
                val pods = dao.podcastsNow().associateBy { it.id }
                val escuchas = dao.allCompletions().mapNotNull { c ->
                    val e = dao.episode(c.episodeId) ?: return@mapNotNull null
                    Escucha(c.at, false, pods[e.podcastId]?.title.orEmpty(), e.title, "", (e.durationSec / 60.0).toInt())
                } + dao.musicListensDesde(0).map { Escucha(it.at, true, it.artista, it.titulo, it.album, (it.ms / 60_000).toInt()) }
                zip(hojas(dao.diarioTodo(), escuchas))
            }
        }
    }
}
