package es.dagarin.mementos.data

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** Un podcast encontrado en un índice público. */
data class Hallazgo(val title: String, val author: String?, val feedUrl: String, val imageUrl: String?, val fuente: String)

/**
 * Busca podcasts por título en índices públicos que no piden clave: Apple Podcasts (iTunes Search) y fyyd.
 * Junta los resultados (uno de cada, alternando) y quita los repetidos por dirección de feed.
 */
object Buscador {
    fun parseApple(json: String): List<Hallazgo> {
        val arr = JSONObject(json).optJSONArray("results") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val feed = o.optString("feedUrl").ifBlank { return@mapNotNull null }
            val title = o.optString("collectionName").ifBlank { o.optString("trackName") }.ifBlank { return@mapNotNull null }
            Hallazgo(
                title, o.optString("artistName").ifBlank { null }, feed,
                o.optString("artworkUrl600").ifBlank { o.optString("artworkUrl100") }.ifBlank { null }, "Apple Podcasts",
            )
        }
    }

    fun parseFyyd(json: String): List<Hallazgo> {
        val arr = JSONObject(json).optJSONArray("data") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val feed = o.optString("xmlURL").ifBlank { o.optString("xmlurl") }.ifBlank { return@mapNotNull null }
            val title = o.optString("title").ifBlank { return@mapNotNull null }
            Hallazgo(
                title, o.optString("author").ifBlank { null }, feed,
                o.optString("smallImageURL").ifBlank { o.optString("imgURL") }.ifBlank { null }, "fyyd",
            )
        }
    }

    private fun clave(url: String) = url.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/')

    /** Alterna los resultados de cada índice y quita los repetidos. */
    fun juntar(listas: List<List<Hallazgo>>, max: Int = 40): List<Hallazgo> {
        val vistos = HashSet<String>()
        val salida = ArrayList<Hallazgo>()
        var i = 0
        while (salida.size < max && listas.any { i < it.size }) {
            for (l in listas) {
                val h = l.getOrNull(i) ?: continue
                if (vistos.add(clave(h.feedUrl))) salida.add(h)
            }
            i++
        }
        return salida.take(max)
    }

    /** Si falla un índice se usa el otro; si fallan los dos, se lanza el error. */
    fun buscar(http: OkHttpClient, texto: String): List<Hallazgo> {
        val q = texto.trim()
        val apple = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("media", "podcast").addQueryParameter("entity", "podcast")
            .addQueryParameter("limit", "25").addQueryParameter("country", "ES").addQueryParameter("term", q).build()
        val fyyd = "https://api.fyyd.de/0.2/search/podcast".toHttpUrl().newBuilder()
            .addQueryParameter("title", q).addQueryParameter("count", "25").build()
        var error: Exception? = null
        fun pedir(url: okhttp3.HttpUrl, leer: (String) -> List<Hallazgo>): List<Hallazgo> = try {
            http.newCall(Request.Builder().url(url).header("User-Agent", "Mementos (podcast)").build()).execute().use { r ->
                if (!r.isSuccessful) throw java.io.IOException("${url.host} respondió ${r.code}")
                leer(r.body!!.string())
            }
        } catch (e: Exception) { error = e; emptyList() }
        val a = pedir(apple, ::parseApple)
        val f = pedir(fyyd, ::parseFyyd)
        if (a.isEmpty() && f.isEmpty() && error != null) throw error!!
        return juntar(listOf(a, f))
    }
}
