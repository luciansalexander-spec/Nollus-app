package com.example.core.network

import com.example.core.data.ProxyProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.util.concurrent.TimeUnit

enum class NetworkMode(val label: String, val shortLabel: String) {
  DIRECT_DOH("Langsung + DoH", "Langsung"),
  PROXY("Proxy", "Proxy"),
  TOR("Tor (Orbot)", "Tor"),
}

enum class ConnectionState(val label: String) {
  MATI("Mati"),
  MENYAMBUNG("Menyambung"),
  SIAP("Siap"),
  GAGAL("Gagal"),
}

data class DohProvider(
  val id: String,
  val label: String,
  val jsonEndpoint: String,
  val description: String,
) {
  companion object {
    val builtIn = listOf(
      DohProvider("cloudflare", "Cloudflare (1.1.1.1)", "https://cloudflare-dns.com/dns-query", "Cepat, tidak menyimpan log IP"),
      DohProvider("quad9", "Quad9 (9.9.9.9)", "https://dns.quad9.net:5053/dns-query", "Memblokir domain malware"),
      DohProvider("google", "Google DNS", "https://dns.google/resolve", "Resolusi global stabil"),
    )
  }
}

data class NetworkCheckResult(
  val success: Boolean,
  val exitIp: String = "",
  val latencyMs: Long = 0L,
  val routeLabel: String = "",
  val message: String = "",
  val ispNote: String = "",
)

/**
 * Real OkHttp routing engine enforcing kill-switch fail-closed semantics for Proxy & Tor (Design Doc section 6).
 */
class NetworkRouter {
  fun buildClient(
    mode: NetworkMode,
    activeProxy: ProxyProfileEntity?,
    proxyPassword: String = "",
    killSwitch: Boolean = true,
    timeoutSec: Long = 15,
  ): Result<OkHttpClient> = runCatching {
    val builder = OkHttpClient.Builder()
      .connectTimeout(timeoutSec, TimeUnit.SECONDS)
      .readTimeout(timeoutSec, TimeUnit.SECONDS)
      .writeTimeout(timeoutSec, TimeUnit.SECONDS)

    when (mode) {
      NetworkMode.DIRECT_DOH -> builder.build()
      NetworkMode.PROXY -> {
        if (activeProxy == null) {
          if (killSwitch) error("Proxy belum dipilih. Koneksi ditahan oleh kill switch.")
          else return@runCatching builder.build()
        }
        val pType = activeProxy.type.uppercase()
        if (pType == "SHADOWSOCKS" || pType == "SSH" || pType == "WIREGUARD") {
          error("Profil $pType memerlukan tunnel lokal/VPN aktif terlebih dahulu (gunakan Pindai Tunnel Lokal di menu Otomatis).")
        }
        val javaType = when (pType) {
          "SOCKS5" -> Proxy.Type.SOCKS
          else -> Proxy.Type.HTTP
        }
        builder.proxy(Proxy(javaType, InetSocketAddress(activeProxy.host, activeProxy.port)))
        if (pType == "HTTPS") {
          // Real verified TLS wrapping between device and HTTPS proxy server
          builder.socketFactory(TlsProxySocketFactory(activeProxy.host, activeProxy.port))
        }
        if (activeProxy.username.isNotBlank() && proxyPassword.isNotBlank()) {
          builder.proxyAuthenticator(Authenticator { _, response ->
            val cred = Credentials.basic(activeProxy.username, proxyPassword)
            response.request.newBuilder().header("Proxy-Authorization", cred).build()
          })
        }
        builder.build()
      }
      NetworkMode.TOR -> {
        // Connect to local Orbot SOCKS5 daemon (127.0.0.1:9050) — never fall back to direct!
        builder.proxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", 9050)))
        builder.build()
      }
    }
  }

  suspend fun checkLocalTorPort(host: String = "127.0.0.1", port: Int = 9050, timeoutMs: Int = 1500): Boolean =
    withContext(Dispatchers.IO) {
      runCatching {
        Socket().use { s ->
          s.connect(InetSocketAddress(host, port), timeoutMs)
          true
        }
      }.getOrDefault(false)
    }

  suspend fun testRoute(
    mode: NetworkMode,
    activeProxy: ProxyProfileEntity?,
    proxyPassword: String = "",
    killSwitch: Boolean = true,
  ): NetworkCheckResult = withContext(Dispatchers.IO) {
    val start = System.currentTimeMillis()
    if (mode == NetworkMode.TOR) {
      val portOpen = checkLocalTorPort()
      if (!portOpen) {
        return@withContext NetworkCheckResult(
          success = false,
          routeLabel = "Tor (127.0.0.1:9050)",
          message = "Orbot / SOCKS5 Tor lokal tidak ditemukan di port 9050. Jalankan Orbot untuk mengaktifkan rute Tor (tanpa fallback langsung).",
          ispNote = "Tidak ada paket keluar (fail-closed aktif).",
        )
      }
    }

    val clientResult = buildClient(mode, activeProxy, proxyPassword, killSwitch, timeoutSec = 12)
    val client = clientResult.getOrElse { err ->
      return@withContext NetworkCheckResult(
        success = false,
        routeLabel = mode.label,
        message = err.message ?: "Gagal menyiapkan klien jaringan",
      )
    }

    runCatching {
      val url = if (mode == NetworkMode.TOR) "https://check.torproject.org/api/ip" else "https://api.ipify.org?format=json"
      val req = Request.Builder().url(url).header("User-Agent", "Nollus/1.3").build()
      client.newCall(req).execute().use { resp ->
        val body = resp.body?.string().orEmpty()
        val elapsed = System.currentTimeMillis() - start
        if (!resp.isSuccessful) {
          return@withContext NetworkCheckResult(
            success = false,
            latencyMs = elapsed,
            routeLabel = mode.label,
            message = "Server uji mengembalikan HTTP ${resp.code}",
          )
        }
        val json = JSONObject(body)
        val ip = json.optString("IP", json.optString("ip", "tidak diketahui"))
        val isTor = json.optBoolean("IsTor", false)
        val ispNote = when (mode) {
          NetworkMode.DIRECT_DOH -> "WiFi/ISP masih bisa menebak tujuan dari IP/SNI; isi dan kueri DoH terenkripsi."
          NetworkMode.PROXY -> when (activeProxy?.type?.uppercase()) {
            "HTTPS" -> "Koneksi ke proxy (${activeProxy.host}) terenkripsi TLS (terverifikasi)."
            "SOCKS5" -> "Perhatian: SOCKS5 biasa tidak mengenkripsi trafik lokal."
            else -> "ISP melihat koneksi ke server proxy (${activeProxy?.host}); trafik HTTPS tujuan tetap terenkripsi end-to-end."
          }
          NetworkMode.TOR -> if (isTor) "Terkonfirmasi keluar melalui node Tor!" else "Tersambung lewat SOCKS5 lokal, namun check.torproject belum menandai sebagai Tor."
        }
        NetworkCheckResult(
          success = true,
          exitIp = ip,
          latencyMs = elapsed,
          routeLabel = mode.label,
          message = "Rute aktif dan merespons normal.",
          ispNote = ispNote,
        )
      }
    }.getOrElse { err ->
      val elapsed = System.currentTimeMillis() - start
      NetworkCheckResult(
        success = false,
        latencyMs = elapsed,
        routeLabel = mode.label,
        message = "Gagal terhubung: ${err.message ?: "timeout/refused"}. Koneksi ditahan tanpa fallback.",
      )
    }
  }

  suspend fun queryDoh(
    domain: String,
    type: String,
    provider: DohProvider,
    client: OkHttpClient,
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val sep = if (provider.jsonEndpoint.contains("?")) "&" else "?"
      val url = "${provider.jsonEndpoint}${sep}name=$domain&type=$type"
      val req = Request.Builder()
        .url(url)
        .header("Accept", "application/dns-json")
        .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) error("DoH HTTP ${resp.code}")
        resp.body?.string().orEmpty()
      }
    }
  }
}
