package com.example.core.network

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

data class ParsedProxyUri(
  val name: String,
  val type: String, // HTTPS, HTTP, SOCKS5, SHADOWSOCKS, SSH
  val host: String,
  val port: Int,
  val username: String = "",
  val password: String = "",
  val notes: String = "",
)

data class LocalTunnelHit(
  val label: String,
  val type: String, // SOCKS5, HTTP
  val host: String,
  val port: Int,
  val latencyMs: Long,
)

data class DiscoveredProxyResult(
  val proxy: ParsedProxyUri,
  val exitIp: String,
  val latencyMs: Long,
  val isTlsProxy: Boolean,
)

/**
 * Wraps TCP connections to an HTTPS proxy server inside a verified TLS socket
 * so proxy credentials and CONNECT headers are encrypted in transit.
 * Never disables certificate validation!
 */
class TlsProxySocketFactory(
  private val proxyHost: String,
  private val proxyPort: Int,
) : SocketFactory() {
  private val delegate = SSLSocketFactory.getDefault() as SSLSocketFactory

  private fun wrapIfProxy(host: String, port: Int): Socket {
    return if (host.equals(proxyHost, ignoreCase = true) && port == proxyPort) {
      val s = delegate.createSocket(proxyHost, proxyPort) as SSLSocket
      s.startHandshake()
      s
    } else {
      Socket(host, port)
    }
  }

  override fun createSocket(): Socket = delegate.createSocket()
  override fun createSocket(host: String, port: Int): Socket = wrapIfProxy(host, port)
  override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
    delegate.createSocket(host, port, localHost, localPort)
  override fun createSocket(host: InetAddress, port: Int): Socket =
    if (host.hostAddress == proxyHost && port == proxyPort) {
      (delegate.createSocket(host, port) as SSLSocket).apply { startHandshake() }
    } else {
      Socket(host, port)
    }
  override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket =
    delegate.createSocket(address, port, localAddress, localPort)
}

object ProxyDiscovery {
  private val localCandidates = listOf(
    Triple("Orbot / Tor SOCKS5", "SOCKS5", 9050),
    Triple("Orbot HTTP", "HTTP", 8118),
    Triple("Xray / v2ray SOCKS5", "SOCKS5", 10808),
    Triple("Xray / v2ray HTTP", "HTTP", 10809),
    Triple("Clash / Mihomo Mixed", "HTTP", 7890),
    Triple("SSH / SOCKS5 Lokal", "SOCKS5", 1080),
    Triple("Tunnel HTTP Lokal", "HTTP", 8080),
  )

  /**
   * Scans localhost loopback ports concurrently to find any active encrypted tunnel app (Orbot, v2ray, Clash, SSH).
   */
  suspend fun detectLocalTunnels(timeoutMs: Int = 700): List<LocalTunnelHit> = withContext(Dispatchers.IO) {
    coroutineScope {
      localCandidates.map { (label, type, port) ->
        async {
          val t0 = System.currentTimeMillis()
          val ok = runCatching {
            Socket().use { s ->
              s.connect(InetSocketAddress("127.0.0.1", port), timeoutMs)
              true
            }
          }.getOrDefault(false)
          if (ok) LocalTunnelHit(label, type, "127.0.0.1", port, (System.currentTimeMillis() - t0).coerceAtLeast(1))
          else null
        }
      }.awaitAll().filterNotNull().sortedBy { it.latencyMs }
    }
  }

  /**
   * Fetches real live HTTPS-capable proxy candidates from public APIs (zero hardcoded IPs),
   * probes them concurrently for genuine HTTPS CONNECT tunneling + Exit IP response,
   * and returns the fastest verified working node.
   */
  suspend fun discoverLivePublicProxy(onProgress: (String) -> Unit): Result<DiscoveredProxyResult> = withContext(Dispatchers.IO) {
    runCatching {
      onProgress("Mengambil daftar proxy publik HTTPS...")
      val direct = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

      val endpoints = listOf(
        "https://api.proxyscrape.com/v2/?request=displayproxies&protocol=http&ssl=yes&timeout=5000&country=all&anonymity=elite",
        "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/http.txt",
      )

      val candidates = linkedSetOf<Pair<String, Int>>()
      for (ep in endpoints) {
        val raw = runCatching {
          direct.newCall(Request.Builder().url(ep).header("User-Agent", "Nollus/1.3").build()).execute().use { r ->
            if (r.isSuccessful) r.body?.string().orEmpty() else ""
          }
        }.getOrDefault("")
        raw.lines().forEach { line ->
          val t = line.trim()
          val idx = t.lastIndexOf(':')
          if (idx > 0) {
            val h = t.substring(0, idx).trim()
            val p = t.substring(idx + 1).trim().toIntOrNull()
            if (h.isNotBlank() && p != null && p in 1..65535) {
              candidates.add(h to p)
            }
          }
        }
        if (candidates.size >= 30) break
      }

      if (candidates.isEmpty()) {
        error("Tidak bisa mengambil daftar proxy publik. Periksa koneksi internet Anda.")
      }

      val sample = candidates.take(25)
      onProgress("Menguji ${sample.size} kandidat proxy secara langsung...")

      val batches = sample.chunked(5)
      var tested = 0
      for (batch in batches) {
        val winner = coroutineScope {
          batch.map { (host, port) ->
            async { probeProxyCandidate(host, port) }
          }.awaitAll().filterNotNull().minByOrNull { it.latencyMs }
        }
        tested += batch.size
        if (winner != null) {
          return@runCatching winner
        }
        onProgress("Diuji $tested/${sample.size}, mencari node tercepat...")
      }
      error("Tidak ada node proxy publik yang responsif saat ini. Coba ulangi atau gunakan tunnel lokal/URI manual.")
    }
  }

  private fun probeProxyCandidate(host: String, port: Int): DiscoveredProxyResult? {
    // First test TLS-wrapped HTTPS proxy (encrypted hop), fallback to plain HTTP CONNECT if host refuses TLS on proxy port
    tryProbe(host, port, useTlsProxy = true)?.let { return it }
    return tryProbe(host, port, useTlsProxy = false)
  }

  private fun tryProbe(host: String, port: Int, useTlsProxy: Boolean): DiscoveredProxyResult? = runCatching {
    val builder = OkHttpClient.Builder()
      .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(host, port)))
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(4, TimeUnit.SECONDS)
      .callTimeout(5, TimeUnit.SECONDS)
    if (useTlsProxy) {
      builder.socketFactory(TlsProxySocketFactory(host, port))
    }
    val client = builder.build()
    val t0 = System.currentTimeMillis()
    val req = Request.Builder().url("https://api.ipify.org?format=json").header("User-Agent", "Nollus/1.3").build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) return null
      val ip = JSONObject(resp.body?.string().orEmpty()).optString("ip", "").trim()
      if (ip.isBlank()) return null
      val dt = System.currentTimeMillis() - t0
      val pType = if (useTlsProxy) "HTTPS" else "HTTP"
      DiscoveredProxyResult(
        proxy = ParsedProxyUri(
          name = "Auto $pType ($host)",
          type = pType,
          host = host,
          port = port,
          notes = if (useTlsProxy) "Otomatis · Koneksi ke proxy terenkripsi TLS" else "Otomatis · Tunnel publik HTTPS",
        ),
        exitIp = ip,
        latencyMs = dt,
        isTlsProxy = useTlsProxy,
      )
    }
  }.getOrNull()

  /**
   * Parses proxy URIs copied from clipboard (E-05):
   * - https://user:pass@host:port#name
   * - http://user:pass@host:port#name
   * - socks5://user:pass@host:port#name
   * - ss://base64(method:password)@host:port#name
   * - ssh://user:pass@host:port#name
   * - host:port (defaults to HTTPS)
   */
  fun parseProxyUri(raw: String): Result<ParsedProxyUri> = runCatching {
    val trimmed = raw.trim()
    require(trimmed.isNotEmpty()) { "Teks proxy kosong." }

    // Shadowsocks URI: ss://BASE64@host:port#name or ss://BASE64(method:pass@host:port)#name
    if (trimmed.startsWith("ss://", ignoreCase = true)) {
      val noScheme = trimmed.substring(5)
      val rawName = noScheme.substringAfter("#", "Shadowsocks")
      val name = runCatching { java.net.URLDecoder.decode(rawName, "UTF-8") }.getOrDefault(rawName).ifBlank { "Shadowsocks" }
      val core = noScheme.substringBefore("#")
      val (method, pass, host, port) = if (core.contains("@")) {
        val left = core.substringBefore("@")
        val right = core.substringAfter("@")
        val decodedLeft = decodeFlexibleBase64(left)
        val m = decodedLeft.substringBefore(":")
        val pw = decodedLeft.substringAfter(":", "")
        val h = right.substringBefore(":").trim()
        val p = right.substringAfter(":").substringBefore("/").toIntOrNull()
          ?: error("Port Shadowsocks tidak valid.")
        listOf(m, pw, h, p.toString())
      } else {
        val decoded = decodeFlexibleBase64(core)
        val left = decoded.substringBefore("@")
        val right = decoded.substringAfter("@")
        val m = left.substringBefore(":")
        val pw = left.substringAfter(":", "")
        val h = right.substringBefore(":").trim()
        val p = right.substringAfter(":").substringBefore("/").toIntOrNull()
          ?: error("Port Shadowsocks tidak valid.")
        listOf(m, pw, h, p.toString())
      }
      return@runCatching ParsedProxyUri(
        name = name,
        type = "SHADOWSOCKS",
        host = host,
        port = port.toInt(),
        username = method,
        password = pass,
        notes = "Diimpor dari URI ss:// (metode: $method)",
      )
    }

    // Standard URI or host:port
    val normalized = when {
      trimmed.contains("://") -> trimmed
      else -> "https://$trimmed"
    }
    val scheme = normalized.substringBefore("://").lowercase()
    val type = when (scheme) {
      "https" -> "HTTPS"
      "http" -> "HTTP"
      "socks", "socks5", "socks5h" -> "SOCKS5"
      "ssh" -> "SSH"
      else -> error("Skema '$scheme' tidak didukung. Gunakan https://, http://, socks5://, ss://, atau ssh://.")
    }
    val uri = java.net.URI(normalized)
    val host = uri.host?.trim().orEmpty()
    require(host.isNotEmpty()) { "Host proxy tidak ditemukan." }
    val port = if (uri.port > 0) uri.port else when (type) {
      "HTTPS" -> 443
      "SOCKS5" -> 1080
      "SSH" -> 22
      else -> 8080
    }
    require(port in 1..65535) { "Port harus 1–65535." }
    val userInfo = uri.rawUserInfo.orEmpty()
    val user = if (userInfo.contains(":")) java.net.URLDecoder.decode(userInfo.substringBefore(":"), "UTF-8") else java.net.URLDecoder.decode(userInfo, "UTF-8")
    val pass = if (userInfo.contains(":")) java.net.URLDecoder.decode(userInfo.substringAfter(":"), "UTF-8") else ""
    val label = uri.rawFragment?.let { java.net.URLDecoder.decode(it, "UTF-8") }?.takeIf { it.isNotBlank() } ?: "$type $host"

    ParsedProxyUri(
      name = label,
      type = type,
      host = host,
      port = port,
      username = user,
      password = pass,
      notes = "Diimpor otomatis dari URI",
    )
  }

  private fun decodeFlexibleBase64(input: String): String {
    val clean = input.trim().replace('-', '+').replace('_', '/')
    val padded = clean + "=".repeat((4 - clean.length % 4) % 4)
    val bytes = Base64.decode(padded, Base64.DEFAULT)
    return String(bytes, Charsets.UTF_8)
  }
}
