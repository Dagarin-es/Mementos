package es.dagarin.mementos.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Modo de color de la app. */
enum class Modo { SISTEMA, CLARO, OSCURO }

/** Preferencias de la app (en el propio móvil). */
class Ajustes(context: Context) {
    private val prefs = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    private val _modo = MutableStateFlow(runCatching { Modo.valueOf(prefs.getString("modo", null) ?: "") }.getOrDefault(Modo.SISTEMA))
    val modo: StateFlow<Modo> = _modo
    fun setModo(m: Modo) { prefs.edit().putString("modo", m.name).apply(); _modo.value = m }

    /** Alias del icono elegido (fija el color de acento). Lo guarda AppIcons al cambiarlo. */
    private val _icono = MutableStateFlow(prefs.getString("icono", "IconDefault") ?: "IconDefault")
    val icono: StateFlow<String> = _icono
    fun setIcono(alias: String) { prefs.edit().putString("icono", alias).apply(); _icono.value = alias }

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
}
