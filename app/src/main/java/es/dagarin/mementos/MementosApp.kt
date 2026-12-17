package es.dagarin.mementos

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
import es.dagarin.mementos.data.MementosDb
import es.dagarin.mementos.data.Repository
import es.dagarin.mementos.playback.PlayerHolder
import es.dagarin.mementos.work.RefreshWorker
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class MementosApp : Application() {
    lateinit var repo: Repository
        private set
    lateinit var player: PlayerHolder
        private set

    override fun onCreate() {
        super.onCreate()
        val db = Room.databaseBuilder(this, MementosDb::class.java, "mementos.db")
            .addMigrations(MementosDb.MIGRATION_1_2)
            .build()
        val http = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
        repo = Repository(this, db.dao(), http)
        player = PlayerHolder(this, repo)

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DOWNLOADS, "Descargas", NotificationManager.IMPORTANCE_LOW),
        )

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "refresh-feeds",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RefreshWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build(),
        )
    }

    companion object {
        const val CHANNEL_DOWNLOADS = "downloads"
    }
}

val Context.app: MementosApp get() = applicationContext as MementosApp
