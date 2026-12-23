package es.dagarin.mementos.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.util.concurrent.TimeUnit

data class ResultadoLibro(val extId: String, val titulo: String, val autor: String, val anio: Int, val poster: String?, val sinopsis: String, val isbn: String = "", val paginas: Int = 0)
data class LibroCalibre(val extId: String, val titulo: String, val autor: String, val anio: Int, val poster: String?, val sinopsis: String, val leido: Boolean)
data class ResultadoDisco(val id: String, val titulo: String, val artista: String, val anio: Int, val tipo: String, val caratula: String)
data class ResultadoImportacion(val total: Int, val nuevos: Int, val existentes: Int, val avisos: List<String>)

/**
 * Libros (0.22): búsqueda en castellano (Google Books con Open Library de apoyo) e importación desde Calibre-Web por OPDS.
 * Todo directo desde el móvil, sin servidor. La contraseña de Calibre-Web va cifrada y fuera de la copia de seguridad.
 */
class LibrosApi(private val appCtx: Context, private val ajustes: Ajustes, private val dao: MementosDao) {
    private val cli = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    val calibreConfigurado get() = ajustes.calibreUrlCasa.isNotBlank() || ajustes.calibreUrlFuera.isNotBlank()

    private fun get(url: String, usuario: String = "", clave: String = ""): String {
        val rb = Request.Builder().url(url).header("Accept", "application/json, application/atom+xml, application/xml")
        if (usuario.isNotBlank()) rb.header("Authorization", Credentials.basic(usuario, clave))
        cli.newCall(rb.build()).execute().use { r ->
            if (r.code == 401) throw Exception("Calibre-Web no acepta el usuario o la contraseña")
            if (!r.isSuccessful) throw Exception("${url.toHttpUrl().host} respondió ${r.code}")
            return r.body?.string().orEmpty()
        }
    }

    // ---------- Búsqueda ----------
    /** Fuentes que han fallado en la última búsqueda (vacío = todo bien). */
    var ultimoAviso = ""
        private set

    suspend fun buscar(q: String): List<ResultadoLibro> = withContext(Dispatchers.IO) {
        ultimoAviso = ""
        val texto = q.trim(); if (texto.isEmpty()) return@withContext emptyList()
        val out = mutableListOf<ResultadoLibro>()
        val fallos = LinkedHashMap<String, String>()
        val isbn = texto.replace(Regex("[\\s-]"), "")
        val esIsbn = isbn.matches(Regex("\\d{13}|\\d{9}[\\dXx]"))
        // Un ISBN se busca como tal; lo demás, por el título y tal cual (en castellano y sin filtro: los recién salidos no traen idioma)
        val consultas = if (esIsbn) listOf("isbn:$isbn" to false) else listOf("intitle:$texto" to false, texto to true, texto to false)
        for ((c, soloEs) in consultas) runCatching {
            val b = "https://www.googleapis.com/books/v1/volumes".toHttpUrl().newBuilder().addQueryParameter("q", c)
                .addQueryParameter("maxResults", "20").addQueryParameter("printType", "books")
            if (soloEs) b.addQueryParameter("langRestrict", "es")
            ajustes.gbooksClave.takeIf { it.isNotBlank() }?.let { b.addQueryParameter("key", it) }
            out += resultadosGoogle(JSONObject(get(b.build().toString())))
        }.onFailure { fallos["Google Books"] = motivo(it) }
        if (out.size < 8) runCatching {
            val b = "https://openlibrary.org/search.json".toHttpUrl().newBuilder().addQueryParameter("limit", "20")
                .addQueryParameter("fields", "key,title,author_name,first_publish_year,cover_i,isbn,number_of_pages_median")
            if (esIsbn) b.addQueryParameter("isbn", isbn) else b.addQueryParameter("q", texto).addQueryParameter("language", "spa")
            out += resultadosOpenLibrary(JSONObject(get(b.build().toString())))
        }.onFailure { fallos["Open Library"] = motivo(it) }
        ultimoAviso = fallos.entries.joinToString(" · ") { "${it.key}: ${it.value}" }
        if (out.isEmpty() && ultimoAviso.isNotEmpty()) throw Exception("No he podido buscar libros. $ultimoAviso")
        out.distinctBy { it.titulo.lowercase() + "|" + it.autor.lowercase() }
    }

    private fun motivo(e: Throwable): String {
        val t = e.message.orEmpty()
        return when {
            "429" in t -> "cupo agotado (error 429); pon tu clave en Ajustes → Series y películas "
            "400" in t || "403" in t -> "no acepta la clave ($t)"
            else -> t.ifBlank { "no responde" }
        }
    }

    /** MusicBrainz (solo consulta, para la búsqueda «Fuera»): discos y sencillos con su carátula de Cover Art Archive. */
    suspend fun buscarDiscos(q: String): List<ResultadoDisco> = withContext(Dispatchers.IO) {
        val url = "https://musicbrainz.org/ws/2/release-group".toHttpUrl().newBuilder().addQueryParameter("query", q.trim()).addQueryParameter("fmt", "json").addQueryParameter("limit", "20").build()
        val rq = Request.Builder().url(url).header("User-Agent", "Mementos/0.22 (mementos@dagarin.com)").build()
        val j = cli.newCall(rq).execute().use { r -> if (!r.isSuccessful) throw Exception("MusicBrainz respondió ${r.code}"); JSONObject(r.body?.string().orEmpty()) }
        val a = j.optJSONArray("release-groups") ?: return@withContext emptyList()
        (0 until minOf(a.length(), 20)).mapNotNull { k ->
            val g = a.getJSONObject(k); val t = g.optString("title"); if (t.isBlank()) return@mapNotNull null
            val ac = g.optJSONArray("artist-credit")
            val artista = ac?.let { x -> (0 until x.length()).map { x.getJSONObject(it).optString("name") } }.orEmpty().joinToString(", ")
            ResultadoDisco(g.optString("id"), t, artista, anioDe(g.optString("first-release-date")), g.optString("primary-type"), "https://coverartarchive.org/release-group/${g.optString("id")}/front-250")
        }
    }

    // ---------- Calibre-Web ----------
    private fun recorrer(base: String, ruta: String, tope: Int = 200): List<LibroCalibre> {
        val out = mutableListOf<LibroCalibre>(); var url: String? = base + ruta; var n = 0
        while (url != null && n++ < tope) {
            val (libros, sig) = parseOpds(get(url, ajustes.calibreUsuario, ajustes.calibreClave), url)
            out += libros
            url = sig?.takeIf { it != url }
        }
        return out
    }

    /** Todos los libros de Calibre-Web, marcando los leídos por el usuario con el que se conecta. */
    fun leerCalibre(base: String): Pair<List<LibroCalibre>, List<String>> {
        val avisos = mutableListOf<String>()
        val todos = recorrer(base, "/opds/books/letter/00")
        val leidos = runCatching { recorrer(base, "/opds/readbooks").map { it.extId }.toSet() }
            .getOrElse { avisos += "No he podido leer la lista de leídos (${it.message}); todos entran como «Quiero leer»"; emptySet() }
        return todos.map { it.copy(leido = it.extId in leidos) } to avisos
    }

    /** Las carátulas de Calibre-Web piden usuario y contraseña: se bajan aquí (reducidas) a `filesDir/portadas` y el libro usa el archivo. */
    private fun guardarPortada(url: String): String? = runCatching {
        val req = Request.Builder().url(url).apply { if (ajustes.calibreUsuario.isNotBlank()) header("Authorization", Credentials.basic(ajustes.calibreUsuario, ajustes.calibreClave)) }.build()
        val bytes = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build().newCall(req).execute().use { r ->
            if (!r.isSuccessful || r.header("Content-Type").orEmpty().startsWith("image/").not()) return@runCatching null
            r.body?.bytes()
        } ?: return@runCatching null
        val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
        val ancho = 420
        val fin = if (bmp.width > ancho) android.graphics.Bitmap.createScaledBitmap(bmp, ancho, (bmp.height * ancho.toFloat() / bmp.width).toInt().coerceAtLeast(1), true) else bmp
        val dir = java.io.File(appCtx.filesDir, "portadas").apply { mkdirs() }
        val f = java.io.File(dir, java.security.MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(20) + ".jpg")
        f.outputStream().use { fin.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) }
        f.toURI().toString()
    }.getOrNull()

    /** Añade lo que falte; lo que ya está (notas, fechas, comentarios) no se toca. Los leídos entran sin fecha. */
    suspend fun importarCalibre(): ResultadoImportacion = withContext(Dispatchers.IO) {
        val bases = listOf(ajustes.calibreUrlCasa, ajustes.calibreUrlFuera).filter { it.isNotBlank() }
        if (bases.isEmpty()) throw Exception("Falta la dirección de Calibre-Web (Ajustes → Libros)")
        var ultimo: Exception? = null
        for (b in bases) {
            try {
                val (libros, avisos) = leerCalibre(b)
                var nuevos = 0; var ya = 0; var sinPortada = 0
                fun remota(p: String?) = p.isNullOrBlank() || p.startsWith("http")
                for (l in libros) {
                    val antes = dao.diarioLibro(l.extId, l.titulo, l.autor)
                    // Carátula: solo si el libro es nuevo o no tiene una visible; las notas, fechas y comentarios no se tocan
                    val portada = if (l.poster != null && (antes == null || remota(antes.poster))) (guardarPortada(l.poster) ?: run { sinPortada++; null }) else null
                    if (antes != null) { if (portada != null) dao.diarioUpdate(antes.copy(poster = portada)); ya++; continue }
                    Diario.crear(dao, MediaItemDiario(tipo = "book", titulo = l.titulo, autor = l.autor, anio = l.anio, poster = portada, sinopsis = l.sinopsis, extId = l.extId,
                        estado = if (l.leido) "visto" else "pendiente", vistoEn = if (l.leido) -1L else 0L))
                    nuevos++
                }
                if (sinPortada > 0) (avisos as? MutableList<String>)?.add("$sinPortada carátulas no se han podido bajar de Calibre-Web.")
                ajustes.calibreUltima = System.currentTimeMillis()
                ajustes.calibreDetalle = "${libros.size} libros en Calibre-Web: $nuevos nuevos, $ya ya estaban." + if (avisos.isNotEmpty()) " " + avisos.joinToString(" ") else ""
                return@withContext ResultadoImportacion(libros.size, nuevos, ya, avisos)
            } catch (e: Exception) { ultimo = e }
        }
        throw ultimo ?: Exception("No he podido conectar con Calibre-Web")
    }

    companion object {
        private fun anioDe(f: String?) = f?.take(4)?.toIntOrNull() ?: 0
        private fun https(u: String?) = u?.replace("http://", "https://")?.takeIf { it.isNotBlank() }

        fun resultadosGoogle(j: JSONObject): List<ResultadoLibro> {
            val items = j.optJSONArray("items") ?: return emptyList()
            return (0 until items.length()).mapNotNull { k ->
                val v = items.getJSONObject(k); val i = v.optJSONObject("volumeInfo") ?: return@mapNotNull null
                val ids = i.optJSONArray("industryIdentifiers")
                val lista = ids?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
                val isbn = lista.firstOrNull { it.optString("type") == "ISBN_13" }?.optString("identifier") ?: lista.firstOrNull()?.optString("identifier").orEmpty()
                val titulo = listOf(i.optString("title"), i.optString("subtitle")).filter { it.isNotBlank() }.joinToString(": ")
                if (titulo.isBlank()) return@mapNotNull null
                val autores = i.optJSONArray("authors")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
                val img = i.optJSONObject("imageLinks")
                ResultadoLibro(if (isbn.isNotBlank()) "isbn:$isbn" else "gb:${v.optString("id")}", titulo, autores.joinToString(", "), anioDe(i.optString("publishedDate")),
                    https(img?.optString("thumbnail")?.ifBlank { img.optString("smallThumbnail") }),
                    i.optString("description").replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim(), isbn, i.optInt("pageCount"))
            }
        }

        fun resultadosOpenLibrary(j: JSONObject): List<ResultadoLibro> {
            val docs = j.optJSONArray("docs") ?: return emptyList()
            return (0 until minOf(docs.length(), 20)).mapNotNull { k ->
                val d = docs.getJSONObject(k); val titulo = d.optString("title"); if (titulo.isBlank()) return@mapNotNull null
                val isbns = d.optJSONArray("isbn")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
                val isbn = isbns.firstOrNull { it.length == 13 } ?: isbns.firstOrNull().orEmpty()
                val autores = d.optJSONArray("author_name")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
                ResultadoLibro(if (isbn.isNotBlank()) "isbn:$isbn" else "ol:${d.optString("key")}", titulo, autores.joinToString(", "), d.optInt("first_publish_year"),
                    d.optInt("cover_i").takeIf { it > 0 }?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" }, "", isbn, d.optInt("number_of_pages_median"))
            }
        }

        /** Lee una página de un catálogo OPDS: solo las entradas con descarga son libros; devuelve también la página siguiente. */
        fun parseOpds(xml: String, base: String): Pair<List<LibroCalibre>, String?> {
            fun abs(h: String) = runCatching { base.toHttpUrl().resolve(h)?.toString() }.getOrNull() ?: h
            val p = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser().apply { setInput(StringReader(xml)) }
            val libros = mutableListOf<LibroCalibre>(); var sig: String? = null
            var enEntry = false; var enAutor = false
            var titulo = ""; var id = ""; var autor = ""; var fecha = ""; var resumen = ""; var img: String? = null; var descarga = false
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    XmlPullParser.START_TAG -> when (p.name) {
                        "entry" -> { enEntry = true; titulo = ""; id = ""; autor = ""; fecha = ""; resumen = ""; img = null; descarga = false }
                        "author" -> enAutor = true
                        "title" -> if (enEntry) titulo = p.nextText().trim()
                        "id" -> if (enEntry) id = p.nextText().trim()
                        "name" -> if (enEntry && enAutor && autor.isEmpty()) autor = p.nextText().trim()
                        "published", "dcterms:issued" -> if (enEntry && fecha.isEmpty()) fecha = p.nextText().trim()
                        "summary", "content" -> if (enEntry && resumen.isEmpty()) resumen = p.nextText().replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                        "link" -> {
                            val rel = p.getAttributeValue(null, "rel").orEmpty(); val href = p.getAttributeValue(null, "href").orEmpty()
                            if (enEntry) { if (rel == "http://opds-spec.org/image" || (img == null && rel == "http://opds-spec.org/image/thumbnail")) img = abs(href); if (rel.startsWith("http://opds-spec.org/acquisition")) descarga = true }
                            else if (rel == "next") sig = abs(href)
                        }
                    }
                    XmlPullParser.END_TAG -> when (p.name) {
                        "author" -> enAutor = false
                        "entry" -> { enEntry = false; if (descarga && titulo.isNotBlank()) libros += LibroCalibre("calibre:" + id.ifBlank { titulo }, titulo, autor, if (fecha.startsWith("0101")) 0 else anioDe(fecha), img, resumen, false) }
                    }
                }
                ev = p.next()
            }
            return libros to sig
        }

        /** Cada día mira si toca importar de Calibre-Web (según «semanal» o «mensual» de Ajustes). */
        fun programarAuto(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("libros-auto", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<LibrosAutoWorker>(1, TimeUnit.DAYS).build())
        }
    }
}

class LibrosAutoWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as es.dagarin.mementos.MementosApp
        val a = app.ajustes
        if (a.calibreAutoDias == 0 || !app.libros.calibreConfigurado) return Result.success()
        if (System.currentTimeMillis() - a.calibreUltima < a.calibreAutoDias * 86_400_000L) return Result.success()
        return runCatching { app.libros.importarCalibre() }.fold({ Result.success() }, { Result.success() })
    }
}
