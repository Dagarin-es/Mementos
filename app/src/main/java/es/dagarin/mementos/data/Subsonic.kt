package es.dagarin.mementos.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/** Formato con el que el servidor de música envía el audio. */
enum class FormatoAudio(val etiqueta: String, val param: String?) {
    ORIGINAL("Original", null), MP3("MP3", "mp3"), OPUS("Opus", "opus"), AAC("AAC", "aac");
    companion object { fun de(s: String?) = entries.firstOrNull { it.name == s } ?: ORIGINAL }
}

/**
 * Configuración del servidor de música (Subsonic / OpenSubsonic: Navidrome, Gonic, Airsonic…).
 * La contraseña no va aquí: se guarda cifrada aparte (ver [Secretos]).
 */
data class MusicaConfig(
    val urlLocal: String = "",
    val urlExterna: String = "",
    val usuario: String = "",
    /** Aceptar el certificado propio (autofirmado) de estos servidores. */
    val certPropio: Boolean = false,
    /** Huellas SHA-256 de los certificados propios que has aceptado. */
    val huellas: Set<String> = emptySet(),
    val timeoutSeg: Int = 15,
    /** Avisar al servidor de lo que escuchas (scrobble). */
    val scrobble: Boolean = true,
    val formatoWifi: FormatoAudio = FormatoAudio.ORIGINAL,
    /** 0 = sin límite. */
    val kbpsWifi: Int = 0,
    val formatoDatos: FormatoAudio = FormatoAudio.MP3,
    val kbpsDatos: Int = 128,
) {
    val configurado get() = usuario.isNotBlank() && (urlLocal.isNotBlank() || urlExterna.isNotBlank())
}

/** Resultado de probar un servidor. */
data class ResultadoPing(
    val etiqueta: String, val url: String, val ok: Boolean,
    val servidor: String? = null, val versionApi: String? = null, val versionServidor: String? = null,
    val openSubsonic: Boolean = false, val error: String? = null, val ms: Long = 0,
    /** Huella de un certificado propio que aún no has aceptado. */
    val huella: String? = null,
) {
    /** Una línea para enseñar al usuario. */
    fun resumen(): String =
        if (ok) listOfNotNull(
            "$etiqueta: conectado", servidor?.let { s -> versionServidor?.let { "$s $it" } ?: s }, versionApi?.let { "API $it" },
            if (openSubsonic) "OpenSubsonic" else null, "${ms} ms",
        ).joinToString(" · ")
        else "$etiqueta: ${error ?: "no responde"}"
}

/** Cliente mínimo de la API Subsonic: por ahora, comprobar la conexión. La biblioteca llega en una versión próxima. */
object Subsonic {
    const val VERSION_API = "1.16.1"
    const val CLIENTE = "Mementos"

    fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    /** Token de la API: md5(contraseña + sal). Así la contraseña no viaja en claro. */
    fun token(password: String, salt: String) = md5(password + salt)

    fun sal(): String = ByteArray(8).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    /** Deja la dirección limpia: con esquema, sin barra final y sin «/rest». Null si no es una dirección válida. */
    fun normalizar(entrada: String): String? {
        var u = entrada.trim()
        if (u.isEmpty()) return null
        if (!u.startsWith("http://", true) && !u.startsWith("https://", true)) u = "https://$u"
        u = u.trimEnd('/')
        if (u.endsWith("/rest", true)) u = u.dropLast(5).trimEnd('/')
        return u.toHttpUrlOrNull()?.toString()?.trimEnd('/')
    }

    /** Dirección de una llamada de la API, con la autenticación por token. */
    fun urlLlamada(base: String, metodo: String, usuario: String, password: String, sal: String = sal(), extra: Map<String, String> = emptyMap()): HttpUrl? {
        val b = normalizar(base)?.toHttpUrlOrNull() ?: return null
        return b.newBuilder().addPathSegments("rest/$metodo.view")
            .addQueryParameter("u", usuario).addQueryParameter("t", token(password, sal)).addQueryParameter("s", sal)
            .addQueryParameter("v", VERSION_API).addQueryParameter("c", CLIENTE).addQueryParameter("f", "json")
            .apply { extra.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
    }

    /** Lee la respuesta de `ping`. */
    fun leerPing(etiqueta: String, url: String, cuerpo: String, ms: Long): ResultadoPing = runCatching {
        val r = JSONObject(cuerpo).getJSONObject("subsonic-response")
        if (r.optString("status") == "ok") ResultadoPing(
            etiqueta, url, true,
            servidor = r.optString("type").ifEmpty { null }, versionApi = r.optString("version").ifEmpty { null },
            versionServidor = r.optString("serverVersion").ifEmpty { null }, openSubsonic = r.optBoolean("openSubsonic", false), ms = ms,
        ) else {
            val e = r.optJSONObject("error")
            ResultadoPing(etiqueta, url, false, error = when (e?.optInt("code")) {
                40, 41 -> "usuario o contraseña incorrectos"
                42, 43 -> "el servidor no admite este tipo de acceso"
                50 -> "este usuario no tiene permiso"
                else -> e?.optString("message")?.ifEmpty { null } ?: "respuesta de error del servidor"
            }, ms = ms)
        }
    }.getOrElse { ResultadoPing(etiqueta, url, false, error = "la dirección responde, pero no parece un servidor Subsonic", ms = ms) }

    class CertificadoDesconocido(val huella: String) : java.security.cert.CertificateException("Certificado sin aceptar")

    fun huella(c: X509Certificate): String = java.security.MessageDigest.getInstance("SHA-256").digest(c.encoded).joinToString(":") { "%02X".format(it) }

    /** Cliente HTTP con el tiempo de espera elegido y, si se pide, aceptando el certificado propio de estos servidores. */
    fun cliente(cfg: MusicaConfig, limiteSeg: Int = cfg.timeoutSeg): OkHttpClient {
        val b = OkHttpClient.Builder()
            .connectTimeout(limiteSeg.toLong(), TimeUnit.SECONDS).readTimeout(limiteSeg.toLong(), TimeUnit.SECONDS).callTimeout((limiteSeg * 2L), TimeUnit.SECONDS)
        if (cfg.certPropio) {
            val hosts = listOf(cfg.urlLocal, cfg.urlExterna).mapNotNull { normalizar(it)?.toHttpUrlOrNull()?.host }.toSet()
            val normal = javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm())
                .apply { init(null as java.security.KeyStore?) }.trustManagers.filterIsInstance<X509TrustManager>().first()
            val pines = cfg.huellas
            // Vale lo que vale para Android y, además, solo el certificado cuya huella hayas aceptado. Cualquier otro se rechaza.
            val confiar = object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) = normal.checkClientTrusted(chain, authType)
                override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {
                    try { normal.checkServerTrusted(chain, authType) } catch (e: java.security.cert.CertificateException) {
                        val h = chain?.firstOrNull()?.let { huella(it) } ?: throw e
                        if (h !in pines) throw CertificadoDesconocido(h)
                    }
                }
                override fun getAcceptedIssuers(): Array<X509Certificate> = normal.acceptedIssuers
            }
            val ssl = SSLContext.getInstance("TLS").apply { init(null, arrayOf<TrustManager>(confiar), SecureRandom()) }
            val nombres = javax.net.ssl.HttpsURLConnection.getDefaultHostnameVerifier()
            b.sslSocketFactory(ssl.socketFactory, confiar).hostnameVerifier { host, sesion ->
                nombres.verify(host, sesion) || (host in hosts && (sesion.peerCertificates.firstOrNull() as? X509Certificate)?.let { huella(it) in pines } == true)
            }
        }
        return b.build()
    }

    suspend fun ping(cliente: OkHttpClient, etiqueta: String, base: String, usuario: String, password: String): ResultadoPing = withContext(Dispatchers.IO) {
        val url = urlLlamada(base, "ping", usuario, password) ?: return@withContext ResultadoPing(etiqueta, base, false, error = "la dirección no es válida")
        val t0 = System.currentTimeMillis()
        runCatching {
            cliente.newCall(Request.Builder().url(url).header("Accept", "application/json").build()).execute().use { r ->
                val ms = System.currentTimeMillis() - t0
                if (!r.isSuccessful) ResultadoPing(etiqueta, base, false, error = "el servidor contestó HTTP ${r.code}", ms = ms)
                else leerPing(etiqueta, base, r.body?.string().orEmpty(), ms)
            }
        }.getOrElse { e ->
            val nueva = generateSequence(e) { it.cause }.filterIsInstance<CertificadoDesconocido>().firstOrNull()?.huella
            ResultadoPing(etiqueta, base, false, huella = nueva, error = when (e) {
                is javax.net.ssl.SSLException -> if (nueva != null) "certificado propio sin aceptar (mira la huella abajo)" else "el certificado no es de confianza (activa «Certificado propio» si es el tuyo)"
                is java.net.UnknownHostException -> "no se encuentra el servidor"
                is java.net.SocketTimeoutException -> "no responde a tiempo"
                is java.net.ConnectException -> "no se puede conectar"
                else -> e.message ?: "error de red"
            })
        }
    }

    /** Prueba la dirección de casa y la de fuera, cada una por separado. */
    suspend fun probar(cfg: MusicaConfig, password: String): List<ResultadoPing> {
        val c = cliente(cfg)
        return listOfNotNull(
            cfg.urlLocal.takeIf { it.isNotBlank() }?.let { ping(c, "En casa", it, cfg.usuario, password) },
            cfg.urlExterna.takeIf { it.isNotBlank() }?.let { ping(c, "Fuera de casa", it, cfg.usuario, password) },
        )
    }

    /** Parámetros de calidad para pedir una canción: formato y tasa máxima, según haya wifi o datos móviles. */
    fun parametrosCalidad(cfg: MusicaConfig, wifi: Boolean): Map<String, String> {
        val f = if (wifi) cfg.formatoWifi else cfg.formatoDatos
        val k = if (wifi) cfg.kbpsWifi else cfg.kbpsDatos
        return buildMap {
            f.param?.let { put("format", it) }
            if (k > 0) put("maxBitRate", k.toString())
        }
    }
}
