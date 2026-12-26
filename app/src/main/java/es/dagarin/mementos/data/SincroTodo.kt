package es.dagarin.mementos.data

import es.dagarin.mementos.MementosApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * El botón «Sincronizar» de Series y Películas: lo hace todo, en este orden. Servidor de Mementos (para tener lo apuntado
 * en la web), Jellyfin, Trakt (traer y después subir lo que falte; nunca borra) y otra vez el servidor, para que lo nuevo
 * llegue a la web. Lo que no está configurado se salta.
 */
class SincroTodo(private val app: MementosApp) {
    private val _enMarcha = MutableStateFlow(false)
    val enMarcha: StateFlow<Boolean> = _enMarcha

    val hayAlgo get() = app.sincro.conectado || app.jellyfin.listo || app.trakt.conectado

    /** Sigue aunque se salga de la pantalla; [fin] recibe el resumen en una línea por parte. */
    fun lanzar(fin: (String) -> Unit) {
        if (_enMarcha.value) return
        _enMarcha.value = true
        app.ambito.launch {
            val partes = mutableListOf<String>()
            try {
                if (app.sincro.conectado) runCatching { app.sincro.sincronizar() }
                if (app.jellyfin.listo) runCatching {
                    app.jellyfin.traer()
                    val p = app.jellyfin.progreso.first { it.estado != "corriendo" }
                    partes += "Jellyfin: " + if (p.estado == "error") p.mensaje else "${p.nuevos} nuevos y ${p.actualizados} actualizados"
                }.onFailure { partes += "Jellyfin: ${it.message}" }
                if (app.trakt.conectado) runCatching {
                    app.trakt.traer()
                    val p = app.trakt.progreso.first { it.estado != "corriendo" }
                    if (p.estado == "error") partes += "Trakt: ${p.mensaje}"
                    else {
                        partes += "Trakt: ${p.nuevos} nuevos y ${p.actualizados} actualizados"
                        app.trakt.subirTodo()
                        val s = app.trakt.subida.first { it.estado != "corriendo" }
                        partes += s.mensaje
                    }
                }.onFailure { partes += "Trakt: ${it.message}" }
                if (app.sincro.conectado) {
                    val antes = app.ajustes.sincroUltima
                    runCatching { app.sincro.sincronizar() }
                    partes += if (app.ajustes.sincroUltima > antes) "Web sincronizada" else "Web: ${app.ajustes.sincroTexto}"
                }
            } finally {
                _enMarcha.value = false
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { fin(partes.filter { it.isNotBlank() }.joinToString("\n")) }
        }
    }
}
