package es.dagarin.mementos

import kotlinx.coroutines.launch
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import es.dagarin.mementos.data.Ajustes
import es.dagarin.mementos.data.MementosDb
import es.dagarin.mementos.data.Repository
import es.dagarin.mementos.playback.PlayerHolder
import es.dagarin.mementos.work.RefreshWorker
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class MementosApp : Application(), coil.ImageLoaderFactory {
    lateinit var repo: Repository
        private set
    lateinit var ajustes: Ajustes
        private set
    lateinit var player: PlayerHolder
        private set
    lateinit var musica: es.dagarin.mementos.data.MusicaApi
        private set
    lateinit var local: es.dagarin.mementos.data.MusicaLocal
        private set
    lateinit var tmdb: es.dagarin.mementos.data.TmdbApi
    lateinit var libros: es.dagarin.mementos.data.LibrosApi
    lateinit var trakt: es.dagarin.mementos.data.TraktApi
    lateinit var jellyfin: es.dagarin.mementos.data.JellyfinApi
        private set
    /** La nota escrita de cada día (diario de Mementos). */
    val sincroTodo by lazy { es.dagarin.mementos.data.SincroTodo(this) }
    val notasDia by lazy { es.dagarin.mementos.data.NotasDia(filesDir) }
    lateinit var sincro: es.dagarin.mementos.data.SincroApi
        private set

    /** Para lo que tiene que seguir aunque se cierre la pantalla. */
    val ambito = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val db = Room.databaseBuilder(this, MementosDb::class.java, "mementos.db")
            .addMigrations(MementosDb.MIGRATION_1_2, MementosDb.MIGRATION_2_3, MementosDb.MIGRATION_3_4, MementosDb.MIGRATION_4_5, MementosDb.MIGRATION_5_6, MementosDb.MIGRATION_6_7, MementosDb.MIGRATION_7_8, MementosDb.MIGRATION_8_9, MementosDb.MIGRATION_9_10, MementosDb.MIGRATION_10_11, MementosDb.MIGRATION_11_12, MementosDb.MIGRATION_12_13, MementosDb.MIGRATION_13_14, MementosDb.MIGRATION_14_15)
            .build()
        val http = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
        es.dagarin.mementos.data.Miniaturas.iniciar(this)
        ajustes = Ajustes(this)
        repo = Repository(this, db.dao(), http, ajustes)
        // Por si el icono se cambió con una versión anterior (sin acento guardado)
        ajustes.setIcono(es.dagarin.mementos.ui.AppIcons.current(this))
        player = PlayerHolder(this, repo)
        local = es.dagarin.mementos.data.MusicaLocal(this, ajustes, db.dao())
        musica = es.dagarin.mementos.data.MusicaApi(this, ajustes, local)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default).launch {
            db.dao().news().collect { l -> player.sincronizarNovedades(l.map { it.episode.id }) }
        }
        tmdb = es.dagarin.mementos.data.TmdbApi(ajustes)
        libros = es.dagarin.mementos.data.LibrosApi(this, ajustes, db.dao())
        trakt = es.dagarin.mementos.data.TraktApi(ajustes, tmdb, db.dao())
        trakt.iniciarAuto(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO))
        jellyfin = es.dagarin.mementos.data.JellyfinApi(ajustes, tmdb, db.dao())
        jellyfin.iniciarAuto(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO))

        sincro = es.dagarin.mementos.data.SincroApi(ajustes, repo)
        sincro.iniciarAuto(ambito)

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DOWNLOADS, "Descargas", NotificationManager.IMPORTANCE_LOW),
        )

        es.dagarin.mementos.data.CopiaAuto.programar(this)
        es.dagarin.mementos.data.Avisos.programar(this)
        es.dagarin.mementos.data.LibrosApi.programarAuto(this)
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "refresh-feeds",
            ExistingPeriodicWorkPolicy.UPDATE,
            // Cada 2 horas: así las Novedades están descargadas cuando subes al coche
            PeriodicWorkRequestBuilder<RefreshWorker>(2, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build(),
        )
    }

    /** Carátulas: para el servidor de música con certificado propio se usa el cliente que lo acepta; el resto, el de siempre. */
    override fun newImageLoader(): coil.ImageLoader {
        val normal = OkHttpClient.Builder().build()
        val fabrica = okhttp3.Call.Factory { req ->
            val c = ajustes.musica
            val host = req.url.host
            val deMusica = c.configurado && c.certPropio && listOf(c.urlLocal, c.urlExterna).mapNotNull { es.dagarin.mementos.data.Subsonic.normalizar(it)?.let { u -> okhttp3.HttpUrl.Companion.run { u.toHttpUrlOrNull() }?.host } }.any { it == host }
            (if (deMusica) es.dagarin.mementos.data.Subsonic.cliente(c) else normal).newCall(req)
        }
        // Las carátulas de música se guardan por su id (no por dirección, que cambia entre casa y fuera) y con un tope de sitio
        return coil.ImageLoader.Builder(this).callFactory(fabrica).crossfade(true).respectCacheHeaders(false)
            .diskCache { coil.disk.DiskCache.Builder().directory(cacheDir.resolve("image_cache")).maxSizeBytes(40L * 1024 * 1024).build() }
            .components {
                add(coil.intercept.Interceptor { chain ->
                    val url = (chain.request.data as? String)?.takeIf { it.contains("/rest/getCoverArt") }?.let { okhttp3.HttpUrl.Companion.run { it.toHttpUrlOrNull() } }
                    val id = url?.queryParameter("id")
                    chain.proceed(if (id == null) chain.request else chain.request.newBuilder().diskCacheKey("cover:$id:${url.queryParameter("size")}").build())
                })
            }.build()
    }

    companion object {
        const val CHANNEL_DOWNLOADS = "downloads"
    }
}

val Context.app: MementosApp get() = applicationContext as MementosApp
