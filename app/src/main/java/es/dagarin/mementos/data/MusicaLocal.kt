package es.dagarin.mementos.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.security.MessageDigest

/** Cuántas canciones lleva ordenadas el catálogo mientras trabaja. */
data class Ordenando(val hechas: Int, val total: Int)

/** Lo catalogado del móvil, con lo que hace falta para buscarlo deprisa. */
class IndiceLocal(val canciones: List<LocalSong>, clave: (LocalSong) -> String = { claveCancion(it.titulo, it.artista, it.album) }) {
    val porId = canciones.associateBy { it.id }
    val porClave: Map<String, LocalSong> = canciones.associateBy(clave)
    val albumes: Map<String, List<LocalSong>> = canciones.groupBy { it.grupo }
}

fun llano(s: String): String =
    java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).filter { it.isLetterOrDigit() }

fun claveCancion(titulo: String, artista: String, album: String) = llano(titulo) + "|" + llano(artista) + "|" + llano(album)

const val PREFIJO_LOCAL = "loc:"
fun esDelMovil(id: String) = id.startsWith(PREFIJO_LOCAL)

private val AUDIO = setOf("mp3", "flac", "m4a", "m4b", "aac", "ogg", "oga", "opus", "wav")

private fun huella(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(20)

/**
 * La música del propio móvil: una carpeta que elige el usuario, leída (nunca escrita) y catalogada en la base de datos.
 * El identificador de cada canción sale de su ruta dentro de la carpeta, así que no cambia al volver a catalogar.
 */
class MusicaLocal(private val context: Context, private val ajustes: Ajustes, private val dao: MementosDao) {

    private val _indice = MutableStateFlow(IndiceLocal(emptyList()))
    val indice: StateFlow<IndiceLocal> = _indice
    private val _progreso = MutableStateFlow<Ordenando?>(null)
    val progreso: StateFlow<Ordenando?> = _progreso
    /** Sube cada vez que cambia lo catalogado o las playlists del móvil: las pantallas vuelven a leer. */
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    private val primera = CompletableDeferred<Unit>()
    private val turno = Mutex()

    init {
        CoroutineScope(Dispatchers.IO).launch { recargar() }
    }

    val carpeta: Uri? get() = ajustes.musicaCarpeta.takeIf { it.isNotBlank() }?.let(Uri::parse)
    val hay: Boolean get() = _indice.value.canciones.isNotEmpty()
    /** ¿Está leído ya el catálogo? Lo esperan los que no pueden trabajar a medias (restaurar la cola, Android Auto). */
    suspend fun listo() = primera.await()

    // Con carpetas enormes, calcular otra vez la clave de cada canción en cada recarga dejaba la app clavada
    private val claves = java.util.concurrent.ConcurrentHashMap<String, String>()
    private fun clave(s: LocalSong) = claves.getOrPut(s.titulo + "\u0001" + s.artista + "\u0001" + s.album) { claveCancion(s.titulo, s.artista, s.album) }

    suspend fun recargar() {
        _indice.value = IndiceLocal(runCatching { dao.localSongs() }.getOrDefault(emptyList()), ::clave)
        primera.complete(Unit)
        tocado()
    }

    var alCambiar: () -> Unit = {}
    fun tocado() { alCambiar(); _version.value = _version.value + 1 }

    /** Cambiar o quitar la carpeta. Quitarla vacía el catálogo; los archivos no se tocan. */
    suspend fun olvidarCarpeta() = withContext(Dispatchers.IO) {
        // Se quita ya, sin esperar turno: lo que se esté ordenando ve que no hay carpeta y para
        ajustes.musicaCarpeta = ""
        _indice.value = IndiceLocal(emptyList())
        _progreso.value = null
        tocado()
        turno.withLock {
            dao.borrarLocalSongs()
            java.io.File(context.filesDir, "caratulas").deleteRecursively()
            recargar()
        }
    }

    // ── De la base de datos a las fichas que usa el resto de la app ──
    fun cancion(s: LocalSong) = Cancion(
        s.id, s.titulo, s.artista, s.album, albumLocalId(s.grupo), s.pista, s.anio, s.segundos,
        s.caratula.takeIf { it.isNotBlank() }?.let { PREFIJO_LOCAL + it },
    )

    /** El archivo del móvil que es esta canción: ella misma o la que coincide con la del servidor (una sola, suena la del móvil). */
    fun gemela(id: String, titulo: String, artista: String, album: String, segundos: Int): LocalSong? {
        val i = _indice.value
        if (esDelMovil(id)) return i.porId[id] ?: i.porClave[claveCancion(titulo, artista, album)]
        val s = i.porClave[claveCancion(titulo, artista, album)] ?: return null
        return s.takeIf { segundos <= 0 || it.segundos <= 0 || kotlin.math.abs(it.segundos - segundos) <= 3 }
    }
    fun gemela(c: Cancion) = gemela(c.id, c.titulo, c.artista, c.album, c.segundos)

    private val prefsPerdidas by lazy { context.getSharedPreferences("perdidas", Context.MODE_PRIVATE) }
    /** Canciones del móvil que ya se intentaron y no estaban ni aquí ni en el servidor. */
    fun marcarPerdida(id: String) { prefsPerdidas.edit().putBoolean(id, true).apply() }
    fun marcadaPerdida(id: String): Boolean = prefsPerdidas.getBoolean(id, false)

    fun uriCaratula(nombre: String): String = "content://${context.packageName}.caratulas/$nombre"

    // ── Catalogar ──
    private class Archivo(val uri: Uri, val ruta: String, val nombre: String, val carpeta: String, val tam: Long, val fecha: Long, val portada: Uri?)

    private fun recorrer(arbol: Uri, seguir: () -> Unit): List<Archivo> {
        val salida = ArrayList<Archivo>()
        val columnas = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        class Entrada(val id: String, val nombre: String, val mime: String, val tam: Long, val fecha: Long)
        fun carpeta(docId: String, ruta: String, hondo: Int) {
            if (hondo > 12 || salida.size > 30_000) return
            seguir()
            val hijos = DocumentsContract.buildChildDocumentsUriUsingTree(arbol, docId)
            val entradas = ArrayList<Entrada>()
            context.contentResolver.query(hijos, columnas, null, null, null)?.use { c ->
                while (c.moveToNext()) entradas.add(Entrada(c.getString(0), c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getLong(3), c.getLong(4)))
            } ?: error("No se puede leer la carpeta")
            val imagen = entradas.filter { it.mime.startsWith("image/") }
                .let { l -> l.firstOrNull { it.nombre.substringBeforeLast('.').lowercase() in setOf("cover", "folder", "front", "portada") } ?: l.firstOrNull() }
                ?.let { DocumentsContract.buildDocumentUriUsingTree(arbol, it.id) }
            for (e in entradas) {
                if (e.nombre.startsWith(".")) continue
                val dentro = if (ruta.isEmpty()) e.nombre else "$ruta/${e.nombre}"
                if (e.mime == DocumentsContract.Document.MIME_TYPE_DIR) carpeta(e.id, dentro, hondo + 1)
                else if (e.nombre.substringAfterLast('.', "").lowercase() in AUDIO)
                    salida.add(Archivo(DocumentsContract.buildDocumentUriUsingTree(arbol, e.id), dentro, e.nombre, ruta, e.tam, e.fecha, imagen))
            }
        }
        carpeta(DocumentsContract.getTreeDocumentId(arbol), "", 0)
        return salida
    }

    /**
     * Pone al día el catálogo: solo se abren los archivos nuevos o cambiados y se quitan los que ya no están.
     * Se guarda de 20 en 20 para que la biblioteca vaya creciendo mientras tanto.
     */
    suspend fun catalogar() = withContext(Dispatchers.IO) {
        turno.withLock {
            val arbol = carpeta ?: return@withLock
            try {
                listo()
                // Se deja si se cancela el trabajo o se quita (o cambia) la carpeta
                val contexto = coroutineContext
                val seguir = {
                    contexto.ensureActive()
                    if (ajustes.musicaCarpeta != arbol.toString()) throw kotlinx.coroutines.CancellationException("carpeta quitada")
                }
                val archivos = recorrer(arbol, seguir)
                val antes = dao.localSongs().associateBy { it.id }
                val presentes = HashSet<String>()
                val nuevos = archivos.filter { a ->
                    val id = PREFIJO_LOCAL + huella(a.ruta)
                    presentes.add(id)
                    val v = antes[id]
                    v == null || v.tam != a.tam || v.modificado != a.fecha || v.uri != a.uri.toString()
                }
                val sobran = antes.keys.filterNot { it in presentes }
                sobran.chunked(500).forEach { dao.borrarLocalSongs(it) }
                if (sobran.isNotEmpty()) recargar()
                if (nuevos.isEmpty()) return@withLock
                _progreso.value = Ordenando(0, nuevos.size)
                val portadas = HashMap<String, String>()
                val lote = ArrayList<LocalSong>()
                var guardadoEn = android.os.SystemClock.elapsedRealtime()
                var vistoEn = 0L
                for ((n, a) in nuevos.withIndex()) {
                    seguir()
                    lote.add(leer(a, portadas))
                    _progreso.value = Ordenando(n + 1, nuevos.size)
                    // Cada pocos segundos se guarda y se enseña lo que ya está ordenado
                    if (lote.size >= 200 || n == nuevos.lastIndex || android.os.SystemClock.elapsedRealtime() - guardadoEn > 4_000) {
                        dao.ponerLocalSongs(lote.toList()); lote.clear()
                        guardadoEn = android.os.SystemClock.elapsedRealtime()
                        // La biblioteca se relee entera: como mucho cada 20 s (y al terminar)
                        if (n == nuevos.lastIndex || guardadoEn - vistoEn > 20_000) { recargar(); vistoEn = guardadoEn }
                    }
                }
            } finally {
                _progreso.value = null
            }
        }
    }

    private fun leer(a: Archivo, portadas: HashMap<String, String>): LocalSong {
        var titulo = ""; var artista = ""; var delDisco = ""; var album = ""; var pista = 0; var disco = 0; var anio = 0; var seg = 0
        var dentro: ByteArray? = null
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, a.uri)
            fun t(k: Int) = r.extractMetadata(k)?.trim().orEmpty()
            titulo = t(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artista = t(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            delDisco = t(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
            album = t(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            pista = t(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER).substringBefore('/').toIntOrNull() ?: 0
            disco = t(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER).substringBefore('/').toIntOrNull() ?: 0
            anio = t(MediaMetadataRetriever.METADATA_KEY_YEAR).take(4).toIntOrNull()
                ?: t(MediaMetadataRetriever.METADATA_KEY_DATE).take(4).toIntOrNull() ?: 0
            seg = ((t(MediaMetadataRetriever.METADATA_KEY_DURATION).toLongOrNull() ?: 0L) / 1000).toInt()
            val carpetaLlave = "dir:" + a.carpeta
            val llave = if (album.isNotBlank()) llano(album) + "|" + llano(delDisco.ifBlank { a.carpeta }) else carpetaLlave
            if (llave !in portadas) dentro = r.embeddedPicture
        } catch (e: Exception) {
            // Un archivo que no se deja leer entra igualmente, con su nombre
        } finally {
            runCatching { r.release() }
        }
        val nombreCarpeta = a.carpeta.substringAfterLast('/')
        if (titulo.isBlank()) titulo = a.nombre.substringBeforeLast('.')
        if (artista.isBlank()) artista = delDisco.ifBlank { "Artista desconocido" }
        // Sin etiqueta de álbum, el disco es la carpeta
        val grupo = huella(if (album.isNotBlank()) llano(album) + "|" + llano(delDisco.ifBlank { a.carpeta }) else "dir:" + a.carpeta)
        if (album.isBlank()) album = nombreCarpeta.ifBlank { "Sin álbum" }
        val portada = portadas[grupo] ?: (dentro?.let { guardarPortada(grupo, it) }
            ?: a.portada?.let { u -> runCatching { context.contentResolver.openInputStream(u)?.use { it.readBytes() } }.getOrNull()?.let { guardarPortada(grupo, it) } }
            ?: "").also { if (it.isNotEmpty()) portadas[grupo] = it }
        return LocalSong(
            PREFIJO_LOCAL + huella(a.ruta), a.uri.toString(), a.ruta, titulo, artista, delDisco, album, grupo,
            if (disco > 1) disco * 1000 + pista else pista, anio, seg, portada, a.tam, a.fecha,
        )
    }

    private fun guardarPortada(grupo: String, bytes: ByteArray): String? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var muestra = 1
        while (maxOf(o.outWidth, o.outHeight) / muestra > 1200) muestra *= 2
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = muestra }) ?: return null
        val escala = 600f / maxOf(bmp.width, bmp.height)
        val chico = if (escala < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * escala).toInt(), (bmp.height * escala).toInt(), true) else bmp
        val dir = java.io.File(context.filesDir, "caratulas").apply { mkdirs() }
        dir.resolve("$grupo.jpg").outputStream().use { chico.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        "$grupo.jpg"
    }.getOrNull()

    // ── Playlists del móvil ──
    suspend fun listas(): List<ListaM> = dao.localLists().map { ficha(it) }

    private fun ficha(l: LocalList): ListaM {
        val c = canciones(l)
        return ListaM(idLista(l.id), l.nombre, c.size, c.sumOf { it.segundos }, c.firstNotNullOfOrNull { it.caratula })
    }

    private fun guardadas(l: LocalList): List<Cancion> = runCatching {
        val a = JSONArray(l.cancionesJson)
        (0 until a.length()).map { cancionDeJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    /** Las canciones de una playlist con la ficha al día. Si una del móvil ya no está, se deja como estaba (no se borra sola). */
    fun canciones(l: LocalList): List<Cancion> = guardadas(l).map { c ->
        if (!esDelMovil(c.id)) c else gemela(c)?.let { cancion(it) } ?: c
    }

    suspend fun lista(id: String): Pair<ListaM, List<Cancion>> {
        listo()
        val l = dao.localList(numero(id)) ?: error("Esa playlist ya no existe")
        return ficha(l) to canciones(l)
    }

    suspend fun crear(nombre: String, canciones: List<Cancion>) {
        dao.ponerLocalList(LocalList(nombre = nombre, cancionesJson = aJson(canciones), updatedAt = System.currentTimeMillis()))
        tocado()
    }

    private suspend fun cambiar(id: String, f: (List<Cancion>) -> List<Cancion>) {
        val l = dao.localList(numero(id)) ?: return
        dao.ponerLocalList(l.copy(cancionesJson = aJson(f(guardadas(l))), updatedAt = System.currentTimeMillis()))
        tocado()
    }

    suspend fun anadir(id: String, canciones: List<Cancion>) = cambiar(id) { it + canciones }
    suspend fun quitar(id: String, indice: Int) = cambiar(id) { l -> l.filterIndexed { i, _ -> i != indice } }
    suspend fun ordenar(id: String, ids: List<String>) = cambiar(id) { l ->
        val por = l.groupBy { it.id }.mapValues { ArrayDeque(it.value) }
        ids.mapNotNull { por[it]?.removeFirstOrNull() }
    }
    suspend fun renombrar(id: String, nombre: String) {
        val l = dao.localList(numero(id)) ?: return
        dao.ponerLocalList(l.copy(nombre = nombre, updatedAt = System.currentTimeMillis())); tocado()
    }
    suspend fun borrar(id: String) { dao.borrarLocalList(numero(id)); tocado() }

    companion object {
        fun albumLocalId(grupo: String) = "loc-al:$grupo"
        fun artistaLocalId(nombre: String) = "loc-ar:" + llano(nombre)
        fun idLista(n: Long) = "local:$n"
        fun esListaDelMovil(id: String) = id.startsWith("local:")
        private fun numero(id: String) = id.removePrefix("local:").toLongOrNull() ?: 0L
        fun aJson(canciones: List<Cancion>): String = JSONArray(canciones.map { it.aJson() }).toString()
    }
}
