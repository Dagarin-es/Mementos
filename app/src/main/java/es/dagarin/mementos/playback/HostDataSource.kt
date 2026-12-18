package es.dagarin.mementos.playback

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import es.dagarin.mementos.data.Ajustes
import es.dagarin.mementos.data.Subsonic
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Fuente de datos de la red: para el servidor de música usa el cliente con «certificado propio» si está activado;
 * para todo lo demás (podcasts), la conexión normal con la comprobación de certificados de siempre.
 */
@UnstableApi
class HostDataSourceFactory(private val ajustes: Ajustes) : DataSource.Factory {
    override fun createDataSource(): DataSource = HostDataSource(ajustes)
}

@UnstableApi
private class HostDataSource(private val ajustes: Ajustes) : DataSource {
    private val normal: DataSource = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).createDataSource()
    private var musica: DataSource? = null
    private var actual: DataSource = normal
    private val oyentes = ArrayList<TransferListener>()

    private fun deMusica(uri: Uri): Boolean {
        val c = ajustes.musica
        if (!c.configurado || !c.certPropio) return false
        val host = uri.host ?: return false
        return listOf(c.urlLocal, c.urlExterna).mapNotNull { Subsonic.normalizar(it)?.toHttpUrlOrNull()?.host }.any { it == host }
    }

    override fun addTransferListener(l: TransferListener) { oyentes.add(l); normal.addTransferListener(l); musica?.addTransferListener(l) }

    override fun open(spec: DataSpec): Long {
        actual = if (deMusica(spec.uri)) {
            musica ?: OkHttpDataSource.Factory(Subsonic.cliente(ajustes.musica)).createDataSource().also { d -> oyentes.forEach { d.addTransferListener(it) }; musica = d }
        } else normal
        return actual.open(spec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = actual.read(buffer, offset, length)
    override fun getUri(): Uri? = actual.uri
    override fun getResponseHeaders(): Map<String, List<String>> = actual.responseHeaders
    override fun close() { actual.close() }
}
