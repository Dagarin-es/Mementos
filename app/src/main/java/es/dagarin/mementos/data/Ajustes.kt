package es.dagarin.mementos.data

import android.content.Context
import es.dagarin.mementos.ui.Seccion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Modo de color de la app. */
enum class Modo { SISTEMA, CLARO, OSCURO }

/** Preferencias de la app (en el propio móvil). */
class Ajustes(context: Context) {
    private val prefs = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
    private val contexto = context.applicationContext

    private val _modo = MutableStateFlow(runCatching { Modo.valueOf(prefs.getString("modo", null) ?: "") }.getOrDefault(Modo.SISTEMA))
    val modo: StateFlow<Modo> = _modo
    fun setModo(m: Modo) { prefs.edit().putString("modo", m.name).apply(); _modo.value = m }

    /** Alias del icono elegido (fija el color de acento). Lo guarda AppIcons al cambiarlo. */
    private val _icono = MutableStateFlow(prefs.getString("icono", "IconDefault") ?: "IconDefault")
    val icono: StateFlow<String> = _icono
    fun setIcono(alias: String) { prefs.edit().putString("icono", alias).apply(); _icono.value = alias }

    // ── Android Auto ──
    /** Carátula del coche: false = adaptada a la tarjeta (portada entera sobre fondo difuminado); true = la portada original. */
    var cocheCaratulaCompleta: Boolean
        get() = prefs.getBoolean("cocheCaratulaCompleta", false)
        set(v) = prefs.edit().putBoolean("cocheCaratulaCompleta", v).apply()
    /** Qué cola queda preparada al conectar el coche: "ultimo", "podcast" o "musica". */
    var cocheArranque: String
        get() = prefs.getString("cocheArranque", "ultimo") ?: "ultimo"
        set(v) = prefs.edit().putString("cocheArranque", v).apply()
    /** Segundos de los botones de salto de los pódcast (coche y notificación). */
    var cocheSaltoAtras: Int
        get() = prefs.getInt("cocheSaltoAtras", 10)
        set(v) = prefs.edit().putInt("cocheSaltoAtras", v).apply()
    var cocheSaltoAdelante: Int
        get() = prefs.getInt("cocheSaltoAdelante", 30)
        set(v) = prefs.edit().putInt("cocheSaltoAdelante", v).apply()
    /** Álbumes en el coche: en lista (true) o en mosaico (false). */
    var cocheAlbumesEnLista: Boolean
        get() = prefs.getBoolean("cocheAlbumesEnLista", false)
        set(v) = prefs.edit().putBoolean("cocheAlbumesEnLista", v).apply()

    /** Descargar solos los episodios que entran en Novedades. */
    var autoDescarga: Boolean
        get() = prefs.getBoolean("autoDescarga", true)
        set(v) = prefs.edit().putBoolean("autoDescarga", v).apply()

    /** Las descargas automáticas, solo con wifi (o cualquier red sin límite de datos). */
    var soloWifi: Boolean
        get() = prefs.getBoolean("soloWifi", true)
        set(v) = prefs.edit().putBoolean("soloWifi", v).apply()

    /** Borrar la descarga de un episodio al terminar de escucharlo (o al marcarlo como escuchado). */
    var borrarEscuchados: Boolean
        get() = prefs.getBoolean("borrarEscuchados", true)
        set(v) = prefs.edit().putBoolean("borrarEscuchados", v).apply()

    /** En la ficha de un podcast, no mostrar los episodios ya escuchados. */
    private val _ocultarEscuchados = MutableStateFlow(prefs.getBoolean("ocultarEscuchados", false))
    val ocultarEscuchados: StateFlow<Boolean> = _ocultarEscuchados
    fun setOcultarEscuchados(v: Boolean) { prefs.edit().putBoolean("ocultarEscuchados", v).apply(); _ocultarEscuchados.value = v }

    /** Podcasts en mosaico (false) o en lista (true). */
    private val _podcastsEnLista = MutableStateFlow(prefs.getBoolean("podcastsEnLista", false))
    val podcastsEnLista: StateFlow<Boolean> = _podcastsEnLista
    fun setPodcastsEnLista(v: Boolean) { prefs.edit().putBoolean("podcastsEnLista", v).apply(); _podcastsEnLista.value = v }

    /** Música (álbumes, artistas, playlists) en mosaico (false) o en lista (true). */
    /** La carpeta del móvil con la música (permiso de solo lectura dado con el selector de Android). Vacía = ninguna. */
    var musicaCarpeta: String
        get() = prefs.getString("musicaCarpeta", "").orEmpty()
        set(v) { prefs.edit().putString("musicaCarpeta", v).apply() }

    private val _musicaEnLista = MutableStateFlow(prefs.getBoolean("musicaEnLista", false))
    val musicaEnLista: StateFlow<Boolean> = _musicaEnLista
    fun setMusicaEnLista(v: Boolean) { prefs.edit().putBoolean("musicaEnLista", v).apply(); _musicaEnLista.value = v }

    /** Carátula de las playlists: false = el montón de polaroids de Mementos; true = la que da el servidor (la propia, si la tienes subida). */
    private val _musicaCaratulaServidor = MutableStateFlow(prefs.getBoolean("musicaCaratulaServidor", false))
    val musicaCaratulaServidor: StateFlow<Boolean> = _musicaCaratulaServidor
    fun setMusicaCaratulaServidor(v: Boolean) { prefs.edit().putBoolean("musicaCaratulaServidor", v).apply(); _musicaCaratulaServidor.value = v }

    /** Episodios de un podcast en mosaico (true) o en lista (false). */
    private val _episodiosEnMosaico = MutableStateFlow(prefs.getBoolean("episodiosEnMosaico", false))
    val episodiosEnMosaico: StateFlow<Boolean> = _episodiosEnMosaico
    fun setEpisodiosEnMosaico(v: Boolean) { prefs.edit().putBoolean("episodiosEnMosaico", v).apply(); _episodiosEnMosaico.value = v }

    /** Orden de Novedades y de Podcasts (menú de la cabecera). */
    private val _ordenNovedades = MutableStateFlow(runCatching { Orden.valueOf(prefs.getString("ordenNovedades", null) ?: "") }.getOrDefault(Orden.NUEVO))
    val ordenNovedades: StateFlow<Orden> = _ordenNovedades
    fun setOrdenNovedades(o: Orden) { prefs.edit().putString("ordenNovedades", o.name).apply(); _ordenNovedades.value = o }

    private val _ordenPodcasts = MutableStateFlow(runCatching { Orden.valueOf(prefs.getString("ordenPodcasts", null) ?: "") }.getOrDefault(Orden.AZ))
    val ordenPodcasts: StateFlow<Orden> = _ordenPodcasts
    fun setOrdenPodcasts(o: Orden) { prefs.edit().putString("ordenPodcasts", o.name).apply(); _ordenPodcasts.value = o }

    /** Ids de episodios de Novedades en el orden que dejó el usuario arrastrando. */
    private val _ordenManual = MutableStateFlow(leerIds(prefs.getString("ordenManual", "") ?: ""))
    val ordenManual: StateFlow<List<Long>> = _ordenManual
    fun setOrdenManual(ids: List<Long>) { prefs.edit().putString("ordenManual", ids.joinToString(",")).apply(); _ordenManual.value = ids }
    private fun leerIds(s: String) = s.split(",").mapNotNull { it.toLongOrNull() }

    // ── Música (servidor Subsonic / OpenSubsonic) ──
    /** La configuración del servidor de música. La contraseña se guarda cifrada aparte: ver [musicaPassword]. */
    var musica: MusicaConfig
        get() = MusicaConfig(
            urlLocal = prefs.getString("musica.urlLocal", "") ?: "",
            urlExterna = prefs.getString("musica.urlExterna", "") ?: "",
            usuario = prefs.getString("musica.usuario", "") ?: "",
            certPropio = prefs.getBoolean("musica.certPropio", false),
            huellas = prefs.getStringSet("musica.huellas", emptySet())!!.toSet(),
            timeoutSeg = prefs.getInt("musica.timeoutSeg", 15),
            scrobble = prefs.getBoolean("musica.scrobble", true),
            formatoWifi = FormatoAudio.de(prefs.getString("musica.formatoWifi", null)),
            kbpsWifi = prefs.getInt("musica.kbpsWifi", 0),
            formatoDatos = FormatoAudio.de(prefs.getString("musica.formatoDatos", "MP3")),
            kbpsDatos = prefs.getInt("musica.kbpsDatos", 128),
        )
        set(c) { prefs.edit()
            .putString("musica.urlLocal", c.urlLocal).putString("musica.urlExterna", c.urlExterna).putString("musica.usuario", c.usuario)
            .putBoolean("musica.certPropio", c.certPropio).putStringSet("musica.huellas", c.huellas).putInt("musica.timeoutSeg", c.timeoutSeg).putBoolean("musica.scrobble", c.scrobble)
            .putString("musica.formatoWifi", c.formatoWifi.name).putInt("musica.kbpsWifi", c.kbpsWifi)
            .putString("musica.formatoDatos", c.formatoDatos.name).putInt("musica.kbpsDatos", c.kbpsDatos).apply() }

    /** Contraseña del servidor de música, cifrada con el almacén seguro de Android. Nunca va a la copia de seguridad. */
    /** La clave de TMDB (series y películas), cifrada con el almacén seguro de Android. Cada sitio guarda la suya: no se sincroniza ni va en la copia. */
    var tmdbClave: String
        get() = prefs.getString("tmdb.clave", null)?.let { Secretos.descifrar(it) } ?: ""
        set(v) { prefs.edit().apply { if (v.isBlank()) remove("tmdb.clave") else putString("tmdb.clave", Secretos.cifrar(v.trim())) }.apply() }

    /** Libros (0.22): Calibre-Web por OPDS (en casa / fuera de casa), usuario, contraseña cifrada y cada cuánto se importa solo (0, 7 o 30 días). Sin sincronizar ni en la copia. */
    var calibreUrlCasa: String get() = prefs.getString("calibre.urlCasa", "") ?: ""; set(v) { prefs.edit().putString("calibre.urlCasa", v.trim().trimEnd('/').removeSuffix("/opds")).apply() }
    var calibreUrlFuera: String get() = prefs.getString("calibre.urlFuera", "") ?: ""; set(v) { prefs.edit().putString("calibre.urlFuera", v.trim().trimEnd('/').removeSuffix("/opds")).apply() }
    var calibreUsuario: String get() = prefs.getString("calibre.usuario", "") ?: ""; set(v) { prefs.edit().putString("calibre.usuario", v.trim()).apply() }
    var calibreClave: String
        get() = prefs.getString("calibre.clave", null)?.let { Secretos.descifrar(it) } ?: ""
        set(v) { prefs.edit().apply { if (v.isBlank()) remove("calibre.clave") else putString("calibre.clave", Secretos.cifrar(v)) }.apply() }
    var calibreAutoDias: Int get() = prefs.getInt("calibre.auto", 0); set(v) { prefs.edit().putInt("calibre.auto", v).apply() }
    var calibreUltima: Long get() = prefs.getLong("calibre.ultima", 0L); set(v) { prefs.edit().putLong("calibre.ultima", v).apply() }
    var calibreDetalle: String get() = prefs.getString("calibre.detalle", "") ?: ""; set(v) { prefs.edit().putString("calibre.detalle", v).apply() }
    /** Clave opcional de Google Books (sin ella se usa el cupo compartido). */
    val carpetaApp: java.io.File get() = contexto.filesDir
    /** Donde se guarda la cola de reproducción. */
    val prefsCola get() = contexto.getSharedPreferences("playback", Context.MODE_PRIVATE)

    /** La clave de consulta tal como quedó la última vez que se sincronizó (cifrada), para saber quién la ha cambiado. */
    fun claveSincronizada(n: String): String = prefs.getString("sync.clave.$n", null)?.let { Secretos.descifrar(it) } ?: ""
    fun guardarClaveSincronizada(n: String, v: String) {
        prefs.edit().apply { if (v.isBlank()) remove("sync.clave.$n") else putString("sync.clave.$n", Secretos.cifrar(v)) }.apply()
    }

    var gbooksClave: String
        get() = prefs.getString("gbooks.clave", null)?.let { Secretos.descifrar(it) } ?: ""
        set(v) { prefs.edit().apply { if (v.isBlank()) remove("gbooks.clave") else putString("gbooks.clave", Secretos.cifrar(v.trim())) }.apply() }

    /** Series y películas en mosaico (false) o en lista (true). */
    var diarioEnLista: Boolean
        get() = prefs.getBoolean("diarioEnLista", false)
        set(v) { prefs.edit().putBoolean("diarioEnLista", v).apply() }

    /** Jellyfin (0.25): direcciones en casa / fuera, clave de API cifrada, usuario cuyo visto se lee y bibliotecas elegidas. Sin sincronizar ni en la copia. */
    // Sincronización con el servidor de Mementos (0.26). La sesión va cifrada y fuera de la copia; la contraseña no se guarda.
    var sincroUrlCasa: String get() = prefs.getString("sincro.casa", "") ?: ""; set(v) { prefs.edit().putString("sincro.casa", v).apply() }
    var sincroUrlFuera: String get() = prefs.getString("sincro.fuera", "") ?: ""; set(v) { prefs.edit().putString("sincro.fuera", v).apply() }
    var sincroUsuario: String get() = prefs.getString("sincro.usuario", "") ?: ""; set(v) { prefs.edit().putString("sincro.usuario", v).apply() }
    var sincroToken: String
        get() = prefs.getString("sincro.token", null)?.let { Secretos.descifrar(it) } ?: ""
        set(v) { prefs.edit().apply { if (v.isBlank()) remove("sincro.token") else putString("sincro.token", Secretos.cifrar(v)) }.apply() }
    var sincroRev: Long get() = prefs.getLong("sincro.rev", 0); set(v) { prefs.edit().putLong("sincro.rev", v).apply() }
    var sincroUltima: Long get() = prefs.getLong("sincro.ultima", 0); set(v) { prefs.edit().putLong("sincro.ultima", v).apply() }
    var sincroTexto: String get() = prefs.getString("sincro.texto", "") ?: ""; set(v) { prefs.edit().putString("sincro.texto", v).apply() }
    var sincroDesconocidos: String get() = prefs.getString("sincro.desconocidos", "") ?: ""; set(v) { prefs.edit().putString("sincro.desconocidos", v).apply() }
    val sincroDispositivo: String
        get() = prefs.getString("sincro.dispositivo", null) ?: java.util.UUID.randomUUID().toString().also { prefs.edit().putString("sincro.dispositivo", it).apply() }

    var jfUrlCasa: String get() = prefs.getString("jf.urlCasa", "") ?: ""; set(v) { prefs.edit().putString("jf.urlCasa", v.trim().trimEnd('/')).apply() }
    var jfUrlFuera: String get() = prefs.getString("jf.urlFuera", "") ?: ""; set(v) { prefs.edit().putString("jf.urlFuera", v.trim().trimEnd('/')).apply() }
    var jfClave: String
        get() = prefs.getString("jf.clave", null)?.let { Secretos.descifrar(it) } ?: ""
        set(v) { prefs.edit().apply { if (v.isBlank()) remove("jf.clave") else putString("jf.clave", Secretos.cifrar(v.trim())) }.apply() }
    var jfUsuarioId: String get() = prefs.getString("jf.usuarioId", "") ?: ""; set(v) { prefs.edit().putString("jf.usuarioId", v).apply() }
    var jfUsuarioNombre: String get() = prefs.getString("jf.usuarioNombre", "") ?: ""; set(v) { prefs.edit().putString("jf.usuarioNombre", v).apply() }
    /** Ids de las bibliotecas que se sincronizan, separados por comas. */
    var jfBibliotecas: Set<String>
        get() = (prefs.getString("jf.bibliotecas", "") ?: "").split(",").filter { it.isNotBlank() }.toSet()
        set(v) { prefs.edit().putString("jf.bibliotecas", v.joinToString(",")).apply() }
    var jfUltima: Long get() = prefs.getLong("jf.ultima", 0L); set(v) { prefs.edit().putLong("jf.ultima", v).apply() }
    var jfAuto: Boolean get() = prefs.getBoolean("jf.auto", true); set(v) { prefs.edit().putBoolean("jf.auto", v).apply() }
    /** Última fecha de visionado que dio Jellyfin por título («tv:123» → ms), para notar cuándo has vuelto a ver algo. */
    var jfVistas: String get() = prefs.getString("jf.vistas", "") ?: ""; set(v) { prefs.edit().putString("jf.vistas", v).apply() }
    var jfPuntos: String get() = prefs.getString("jf.puntos", "{}") ?: "{}"; set(v) { prefs.edit().putString("jf.puntos", v).apply() }

    /** Trakt: datos de la aplicación de Daniel y sesión, cifrados. Cada sitio guarda lo suyo; no van a la copia de seguridad. */
    var traktId: String
        get() = prefs.getString("trakt.id", "") ?: ""
        set(v) { prefs.edit().apply { if (v.isBlank()) remove("trakt.id") else putString("trakt.id", v.trim()) }.apply() }
    var traktSecreto: String
        get() = prefs.getString("trakt.secreto", null)?.let { Secretos.descifrar(it) } ?: ""
        set(v) { prefs.edit().apply { if (v.isBlank()) remove("trakt.secreto") else putString("trakt.secreto", Secretos.cifrar(v.trim())) }.apply() }
    /** JSON con access_token, refresh_token, expires_at (segundos) y usuario; vacío si no hay sesión. */
    var traktSesion: String
        get() = prefs.getString("trakt.sesion", null)?.let { Secretos.descifrar(it) } ?: ""
        set(v) { prefs.edit().apply { if (v.isBlank()) remove("trakt.sesion") else putString("trakt.sesion", Secretos.cifrar(v)) }.apply() }

    /** Última sincronización con Trakt (ms); 0 = nunca. */
    /** Lo último que contestó Trakt a un envío (dejadas y fallos). */
    var traktEnvio: String
        get() = prefs.getString("trakt.envio", "") ?: ""
        set(v) { prefs.edit().putString("trakt.envio", v).apply() }
    var traktUltima: Long
        get() = prefs.getLong("trakt.ultima", 0L)
        set(v) { prefs.edit().putLong("trakt.ultima", v).apply() }

    /** Pestañas del menú inferior que se ven (nombres de `Seccion`). Por defecto, todas. */
    private val _pestanas = MutableStateFlow(run {
        val guardadas = prefs.getString("pestanas", null)?.split(",")?.filter { it.isNotBlank() }?.toSet()
        // 0.19.1: la pestaña nueva «Mementos» sale activada una vez para quien ya había elegido pestañas
        if (guardadas != null && !prefs.getBoolean("pest_mementos", false)) {
            val n = if (guardadas.isEmpty()) guardadas else guardadas + Seccion.MEMENTOS.name
            prefs.edit().putString("pestanas", n.joinToString(",")).putBoolean("pest_mementos", true).apply(); n
        } else guardadas ?: Seccion.entries.map { it.name }.toSet()
    })
    val pestanas: StateFlow<Set<String>> = _pestanas
    fun setPestanas(v: Set<String>) { prefs.edit().putString("pestanas", v.joinToString(",")).apply(); _pestanas.value = v }

    var musicaPassword: String
        get() = prefs.getString("musica.password", null)?.let { Secretos.descifrar(it) } ?: ""
        set(v) { prefs.edit().apply { if (v.isEmpty()) remove("musica.password") else putString("musica.password", Secretos.cifrar(v)) }.apply() }

    /** Gestos de deslizar en las filas: `gestos_off` guarda los desactivados; «gestos» es el interruptor general. */
    private val _gestosOff = MutableStateFlow(prefs.getString("gestos_off", "")?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet())
    val gestosOff: StateFlow<Set<String>> = _gestosOff
    fun setGestoActivo(id: String, on: Boolean) {
        val n = if (on) _gestosOff.value - id else _gestosOff.value + id
        prefs.edit().putString("gestos_off", n.joinToString(",")).apply(); _gestosOff.value = n
    }

    /** Avisos de estreno (solo en este móvil): interruptor general y series o películas con la campana puesta («tv:123», «movie:456»). */
    private val _avisosOn = MutableStateFlow(prefs.getBoolean("avisos_on", false))
    val avisosOn: StateFlow<Boolean> = _avisosOn
    fun setAvisosOn(on: Boolean) { prefs.edit().putBoolean("avisos_on", on).apply(); _avisosOn.value = on }
    /** Hora del día (0–23) a la que se comprueban los estrenos y se avisa. */
    private val _avisosHora = MutableStateFlow(prefs.getInt("avisos_hora", 9))
    val avisosHora: StateFlow<Int> = _avisosHora
    fun setAvisosHora(h: Int) { prefs.edit().putInt("avisos_hora", h.coerceIn(0, 23)).apply(); _avisosHora.value = h.coerceIn(0, 23) }
    private val _avisosClaves = MutableStateFlow(prefs.getString("avisos_claves", "")?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet())
    val avisosClaves: StateFlow<Set<String>> = _avisosClaves
    fun setAviso(clave: String, on: Boolean) {
        val n = if (on) _avisosClaves.value + clave else _avisosClaves.value - clave
        prefs.edit().putString("avisos_claves", n.joinToString(",")).apply(); _avisosClaves.value = n
        if (!on) prefs.edit().remove("aviso_f_$clave").remove("aviso_h_$clave").apply()
    }
    /** Última fecha de estreno vista para esa clave (null = aún no se ha mirado) y último día en que se avisó de «hoy». */
    fun avisoFecha(clave: String): String? = prefs.getString("aviso_f_$clave", null)
    fun setAvisoFecha(clave: String, f: String) { prefs.edit().putString("aviso_f_$clave", f).apply() }
    fun avisoHoy(clave: String): String = prefs.getString("aviso_h_$clave", "").orEmpty()
    fun setAvisoHoy(clave: String, d: String) { prefs.edit().putString("aviso_h_$clave", d).apply() }
}
