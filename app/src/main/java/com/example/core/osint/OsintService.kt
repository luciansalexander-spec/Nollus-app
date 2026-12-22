package com.example.core.osint

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.core.network.DohProvider
import com.example.core.network.NetworkRouter
import com.example.core.security.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.URL
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection

data class HeaderAuditResult(
  val url: String,
  val statusCode: Int,
  val grade: String,
  val score: Int,
  val findings: List<String>,
  val cookiesAnalysis: List<String>,
  val rawHeaders: String,
  val tlsInfo: String,
)

data class HttpClientResponse(
  val statusCode: Int,
  val statusText: String,
  val latencyMs: Long,
  val headers: String,
  val body: String,
)

data class ExifResult(
  val fileSizeBytes: Int,
  val isJpeg: Boolean,
  val hasExifApp1: Boolean,
  val hasGpsTag: Boolean,
  val segments: List<String>,
  val sha256: String,
  val summary: String,
)

data class WifiHealthResult(
  val isConnected: Boolean,
  val transport: String,
  val isValidated: Boolean,
  val hasCaptivePortal: Boolean,
  val dnsServers: List<String>,
  val publicIp: String,
  val summary: String,
)

/**
 * Passive OSINT & Cyber Security Service (PRD 4.7 & 10.2).
 * All network requests use the active OkHttpClient honoring Proxy / Tor kill switch!
 */
class OsintService(private val networkRouter: NetworkRouter) {

  suspend fun rdapLookup(domain: String, client: OkHttpClient): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = cleanHost(domain)
      val req = Request.Builder()
        .url("https://rdap.org/domain/$clean")
        .header("Accept", "application/rdap+json, application/json")
        .header("User-Agent", "Nollus/1.3")
        .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) error("RDAP HTTP ${resp.code} untuk $clean")
        val raw = resp.body?.string().orEmpty()
        val obj = JSONObject(raw)
        buildString {
          appendLine("Domain: ${obj.optString("ldhName", clean)}")
          appendLine("Handle: ${obj.optString("handle", "-")}")
          val statuses = obj.optJSONArray("status")
          if (statuses != null) {
            appendLine("Status: ${(0 until statuses.length()).joinToString(", ") { statuses.getString(it) }}")
          }
          val events = obj.optJSONArray("events")
          if (events != null) {
            appendLine("\nPeristiwa:")
            for (i in 0 until events.length()) {
              val ev = events.getJSONObject(i)
              appendLine("• ${ev.optString("eventAction")}: ${ev.optString("eventDate")}")
            }
          }
          val nameservers = obj.optJSONArray("nameservers")
          if (nameservers != null) {
            appendLine("\nNameserver:")
            for (i in 0 until nameservers.length()) {
              appendLine("• ${nameservers.getJSONObject(i).optString("ldhName")}")
            }
          }
        }.trim()
      }
    }
  }

  suspend fun dnsLookup(domain: String, type: String, provider: DohProvider, client: OkHttpClient): Result<String> =
    withContext(Dispatchers.IO) {
      val clean = cleanHost(domain)
      networkRouter.queryDoh(clean, type, provider, client).mapCatching { raw ->
        val obj = JSONObject(raw)
        val answers = obj.optJSONArray("Answer")
        if (answers == null || answers.length() == 0) {
          "Tidak ada record $type ditemukan untuk $clean.\n(Resolver: ${provider.label})"
        } else {
          buildString {
            appendLine("Resolver: ${provider.label}")
            appendLine("Query: $clean ($type)")
            appendLine()
            for (i in 0 until answers.length()) {
              val a = answers.getJSONObject(i)
              appendLine("${a.optString("name")}  TTL=${a.optInt("TTL")}  →  ${a.optString("data")}")
            }
          }.trim()
        }
      }
    }

  suspend fun certTransparencyLookup(domain: String, client: OkHttpClient): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = cleanHost(domain)
      val req = Request.Builder()
        .url("https://crt.sh/?q=%25.$clean&output=json")
        .header("User-Agent", "Nollus/1.3")
        .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) error("crt.sh HTTP ${resp.code}")
        val arr = JSONArray(resp.body?.string().orEmpty())
        val subdomains = linkedSetOf<String>()
        val issuers = linkedSetOf<String>()
        for (i in 0 until minOf(arr.length(), 150)) {
          val item = arr.getJSONObject(i)
          val names = item.optString("name_value").split("\n")
          names.forEach { n ->
            val t = n.trim().lowercase().removePrefix("*.")
            if (t.endsWith(clean) && t.isNotEmpty()) subdomains.add(t)
          }
          val iss = item.optString("issuer_name")
          if (iss.isNotBlank()) issuers.add(iss.substringAfter("O=").substringBefore(",").trim())
        }
        buildString {
          appendLine("Total entri CT dipindai: ${arr.length()}")
          appendLine("Subdomain unik ditemukan: ${subdomains.size}")
          if (issuers.isNotEmpty()) {
            appendLine("Penerbit CA: ${issuers.take(5).joinToString(", ")}")
          }
          appendLine()
          subdomains.sorted().take(80).forEach { appendLine("• $it") }
          if (subdomains.size > 80) appendLine("... (+${subdomains.size - 80} lainnya)")
        }.trim()
      }
    }
  }

  suspend fun ipAsnLookup(target: String, client: OkHttpClient): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = cleanHost(target)
      val req = Request.Builder()
        .url("https://ipwho.is/$clean")
        .header("User-Agent", "Nollus/1.3")
        .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) error("ipwho.is HTTP ${resp.code}")
        val obj = JSONObject(resp.body?.string().orEmpty())
        if (!obj.optBoolean("success", true)) {
          error(obj.optString("message", "Lookup gagal"))
        }
        val conn = obj.optJSONObject("connection")
        buildString {
          appendLine("IP: ${obj.optString("ip")}")
          appendLine("Tipe: ${obj.optString("type")}")
          appendLine("Negara: ${obj.optString("country")} (${obj.optString("country_code")})")
          appendLine("Kota / Wilayah: ${obj.optString("city")}, ${obj.optString("region")}")
          if (conn != null) {
            appendLine("ASN: AS${conn.optInt("asn")}")
            appendLine("Organisasi: ${conn.optString("org")}")
            appendLine("ISP: ${conn.optString("isp")}")
            appendLine("Domain: ${conn.optString("domain")}")
          }
          appendLine("Zona waktu: ${obj.optJSONObject("timezone")?.optString("id", "-") ?: "-"}")
        }.trim()
      }
    }
  }

  suspend fun waybackLookup(targetUrl: String, client: OkHttpClient): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val normalized = if (targetUrl.startsWith("http")) targetUrl else "https://${cleanHost(targetUrl)}"
      val req = Request.Builder()
        .url("https://archive.org/wayback/available?url=$normalized")
        .header("User-Agent", "Nollus/1.3")
        .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) error("Wayback HTTP ${resp.code}")
        val obj = JSONObject(resp.body?.string().orEmpty())
        val closest = obj.optJSONObject("archived_snapshots")?.optJSONObject("closest")
        if (closest == null) {
          "Belum ada snapshot Wayback Machine ditemukan untuk:\n$normalized"
        } else {
          buildString {
            appendLine("Snapshot ditemukan!")
            appendLine("Timestamp: ${closest.optString("timestamp")}")
            appendLine("Status: HTTP ${closest.optString("status")}")
            appendLine("URL Arsip:\n${closest.optString("url")}")
          }.trim()
        }
      }
    }
  }

  /**
   * Real HTTP Security Header grader, cookie attribute audit, and TLS X.509 certificate inspector (C-01, C-02, O-04).
   */
  suspend fun inspectHeadersAndTls(rawUrl: String, client: OkHttpClient): Result<HeaderAuditResult> = withContext(Dispatchers.IO) {
    runCatching {
      val normalized = if (rawUrl.startsWith("http")) rawUrl.trim() else "https://${rawUrl.trim()}"
      val req = Request.Builder()
        .url(normalized)
        .header("User-Agent", "Nollus/1.3")
        .get()
        .build()
      var code = 0
      val rawHeadersBuilder = StringBuilder()
      val findings = mutableListOf<String>()
      val cookies = mutableListOf<String>()
      var score = 100

      client.newCall(req).execute().use { resp ->
        code = resp.code
        resp.headers.forEach { (k, v) -> rawHeadersBuilder.appendLine("$k: $v") }

        fun check(name: String, penalty: Int, okMsg: String, missMsg: String) {
          val v = resp.header(name)
          if (v.isNullOrBlank()) {
            score -= penalty
            findings += "✕ $missMsg (-$penalty)"
          } else {
            findings += "✓ $okMsg"
          }
        }
        check("Strict-Transport-Security", 20, "HSTS aktif", "HSTS tidak ada")
        check("Content-Security-Policy", 25, "CSP aktif", "Content-Security-Policy tidak ditemukan")
        check("X-Frame-Options", 12, "X-Frame-Options aktif", "X-Frame-Options tidak ada (risiko clickjacking)")
        check("X-Content-Type-Options", 10, "X-Content-Type-Options aktif", "X-Content-Type-Options: nosniff tidak ada")
        check("Referrer-Policy", 10, "Referrer-Policy aktif", "Referrer-Policy tidak diatur")
        check("Permissions-Policy", 8, "Permissions-Policy aktif", "Permissions-Policy tidak ada")

        val setCookies = resp.headers("Set-Cookie")
        if (setCookies.isEmpty()) {
          cookies += "Tidak ada header Set-Cookie pada respons ini."
        } else {
          setCookies.forEach { c ->
            val name = c.substringBefore("=")
            val flags = buildList {
              if (!c.contains("HttpOnly", true)) add("tanpa HttpOnly")
              if (!c.contains("Secure", true)) add("tanpa Secure")
              if (!c.contains("SameSite", true)) add("tanpa SameSite")
            }
            cookies += if (flags.isEmpty()) "✓ $name (HttpOnly, Secure, SameSite OK)" else "⚠ $name: ${flags.joinToString(", ")}"
          }
        }
        val server = resp.header("Server")
        if (!server.isNullOrBlank()) findings += "ℹ Header Server terekspos: $server"
        val powered = resp.header("X-Powered-By")
        if (!powered.isNullOrBlank()) findings += "⚠ X-Powered-By terekspos: $powered"
      }

      val finalScore = score.coerceIn(0, 100)
      val grade = when {
        finalScore >= 90 -> "A"
        finalScore >= 75 -> "B"
        finalScore >= 55 -> "C"
        finalScore >= 35 -> "D"
        else -> "F"
      }

      val tlsInfo = if (normalized.startsWith("https://")) {
        inspectTlsCert(normalized)
      } else {
        "Tidak menggunakan TLS (HTTP polos)."
      }

      HeaderAuditResult(
        url = normalized,
        statusCode = code,
        grade = grade,
        score = finalScore,
        findings = findings,
        cookiesAnalysis = cookies,
        rawHeaders = rawHeadersBuilder.toString().trim(),
        tlsInfo = tlsInfo,
      )
    }
  }

  private fun inspectTlsCert(urlString: String): String = runCatching {
    val conn = URL(urlString).openConnection() as HttpsURLConnection
    conn.connectTimeout = 8000
    conn.readTimeout = 8000
    conn.requestMethod = "HEAD"
    conn.connect()
    val certs = conn.serverCertificates
    val leaf = certs.firstOrNull() as? X509Certificate
    val cipher = conn.cipherSuite
    conn.disconnect()
    if (leaf == null) return@runCatching "Sertifikat X.509 tidak tersedia."
    val sha256 = VaultCrypto.digestBytes(leaf.encoded, "SHA-256").chunked(2).joinToString(":")
    val sans = runCatching {
      leaf.subjectAlternativeNames?.mapNotNull { it.getOrNull(1)?.toString() }?.take(10)
    }.getOrNull().orEmpty()
    buildString {
      appendLine("Subject: ${leaf.subjectX500Principal.name}")
      appendLine("Issuer: ${leaf.issuerX500Principal.name}")
      appendLine("Berlaku: ${leaf.notBefore}")
      appendLine("Kedaluwarsa: ${leaf.notAfter}")
      appendLine("Algoritma: ${leaf.sigAlgName}")
      appendLine("Cipher Suite: $cipher")
      if (sans.isNotEmpty()) appendLine("SAN: ${sans.joinToString(", ")}")
      appendLine("SHA-256 Fingerprint:\n$sha256")
    }.trim()
  }.getOrElse { "Inspeksi TLS langsung dilewati/gagal: ${it.message}" }

  suspend fun executeHttpRequest(
    method: String,
    url: String,
    headersRaw: String,
    body: String,
    client: OkHttpClient,
  ): Result<HttpClientResponse> = withContext(Dispatchers.IO) {
    runCatching {
      val builder = Request.Builder().url(url.trim())
      headersRaw.lines().forEach { line ->
        val idx = line.indexOf(':')
        if (idx > 0) {
          val k = line.substring(0, idx).trim()
          val v = line.substring(idx + 1).trim()
          if (k.isNotEmpty()) builder.addHeader(k, v)
        }
      }
      val m = method.uppercase()
      val reqBody = if (m == "POST" || m == "PUT" || m == "PATCH") {
        val ct = headersRaw.lines().firstOrNull { it.startsWith("content-type:", true) }
          ?.substringAfter(":")?.trim() ?: "application/json"
        body.toRequestBody(ct.toMediaTypeOrNull())
      } else null
      builder.method(m, reqBody)

      val t0 = System.currentTimeMillis()
      client.newCall(builder.build()).execute().use { resp ->
        val dt = System.currentTimeMillis() - t0
        val hStr = resp.headers.joinToString("\n") { "${it.first}: ${it.second}" }
        val bStr = resp.body?.string().orEmpty().take(32_000)
        HttpClientResponse(resp.code, resp.message, dt, hStr, bStr)
      }
    }
  }

  /**
   * Real JPEG EXIF/APP1 metadata inspector (O-06).
   */
  fun inspectExifBytes(bytes: ByteArray): ExifResult {
    val sha256 = VaultCrypto.digestBytes(bytes, "SHA-256")
    val isJpeg = bytes.size >= 4 && (bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xFF) == 0xD8
    if (!isJpeg) {
      return ExifResult(
        fileSizeBytes = bytes.size,
        isJpeg = false,
        hasExifApp1 = false,
        hasGpsTag = false,
        segments = emptyList(),
        sha256 = sha256,
        summary = "Bukan file JPEG (hanya JPEG yang dapat dibersihkan APP1/EXIF tanpa re-encode di mode ini).",
      )
    }
    var i = 2
    var hasExif = false
    var hasGps = false
    val segments = mutableListOf<String>()
    while (i + 3 < bytes.size) {
      if ((bytes[i].toInt() and 0xFF) != 0xFF) break
      val marker = bytes[i + 1].toInt() and 0xFF
      if (marker == 0xDA || marker == 0xD9) break // SOS / EOI
      val len = ((bytes[i + 2].toInt() and 0xFF) shl 8) or (bytes[i + 3].toInt() and 0xFF)
      if (len < 2 || i + 2 + len > bytes.size) break
      val label = when (marker) {
        0xE0 -> "APP0 (JFIF)"
        0xE1 -> {
          val payload = bytes.copyOfRange(i + 4, minOf(i + 2 + len, bytes.size))
          val text = String(payload, Charsets.ISO_8859_1)
          if (text.startsWith("Exif")) {
            hasExif = true
            if (text.contains("GPS") || text.contains("http://ns.adobe.com")) hasGps = true
            "APP1 (EXIF / Metadata)"
          } else {
            "APP1 (XMP / Lainnya)"
          }
        }
        0xE2 -> "APP2 (ICC Color Profile)"
        0xED -> "APP13 (IPTC / Photoshop)"
        0xFE -> "COM (Komentar Teks)"
        else -> "Marker 0x%02X".format(marker)
      }
      segments += "$label · $len byte"
      i += 2 + len
    }
    val summary = when {
      hasExif -> "Metadata EXIF ditemukan! Disarankan dibersihkan sebelum dibagikan."
      segments.any { it.startsWith("APP1") || it.startsWith("APP13") || it.startsWith("COM") } ->
        "Tidak ada EXIF standar, namun ada segmen metadata tambahan (XMP/IPTC/Komentar)."
      else -> "Bersih! Tidak ditemukan segmen EXIF/XMP/IPTC."
    }
    return ExifResult(bytes.size, true, hasExif, hasGps, segments, sha256, summary)
  }

  /**
   * Lossless JPEG metadata stripper: removes APP1 (EXIF/XMP), APP13 (IPTC), and COM segments.
   */
  fun stripJpegMetadata(bytes: ByteArray): ByteArray {
    if (bytes.size < 4 || (bytes[0].toInt() and 0xFF) != 0xFF || (bytes[1].toInt() and 0xFF) != 0xD8) {
      return bytes
    }
    val out = ByteArrayOutputStream(bytes.size)
    out.write(bytes, 0, 2) // SOI
    var i = 2
    while (i + 3 < bytes.size) {
      if ((bytes[i].toInt() and 0xFF) != 0xFF) {
        out.write(bytes, i, bytes.size - i)
        break
      }
      val marker = bytes[i + 1].toInt() and 0xFF
      if (marker == 0xDA) { // Start of Scan: copy rest verbatim
        out.write(bytes, i, bytes.size - i)
        break
      }
      if (marker == 0xD9) {
        out.write(bytes, i, 2)
        break
      }
      val len = ((bytes[i + 2].toInt() and 0xFF) shl 8) or (bytes[i + 3].toInt() and 0xFF)
      val segEnd = i + 2 + len
      if (len < 2 || segEnd > bytes.size) break
      val drop = marker == 0xE1 || marker == 0xED || marker == 0xFE
      if (!drop) {
        out.write(bytes, i, 2 + len)
      }
      i = segEnd
    }
    return out.toByteArray()
  }

  suspend fun checkWifiHealth(context: Context, client: OkHttpClient): WifiHealthResult = withContext(Dispatchers.IO) {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val net = cm.activeNetwork
    val caps = if (net != null) cm.getNetworkCapabilities(net) else null
    val lp = if (net != null) cm.getLinkProperties(net) else null
    val connected = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    val captive = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true
    val transport = when {
      caps == null -> "Offline"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WiFi"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Seluler"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
      else -> "Lainnya"
    }
    val dns = lp?.dnsServers?.map { it.hostAddress ?: "" }?.filter { it.isNotBlank() }.orEmpty()
    val ip = runCatching {
      val req = Request.Builder().url("https://api.ipify.org?format=json").build()
      client.newCall(req).execute().use { r ->
        JSONObject(r.body?.string().orEmpty()).optString("ip", "-")
      }
    }.getOrDefault("-")
    val resolvedOk = runCatching { InetAddress.getByName("example.com") != null }.getOrDefault(false)
    val summary = when {
      !connected -> "Tidak ada koneksi internet aktif."
      captive -> "Captive portal terdeteksi! Login WiFi diperlukan sebelum browsing aman."
      !validated -> "Koneksi belum tervalidasi (mungkin DNS diblokir atau jaringan terbatas)."
      !resolvedOk -> "Resolusi DNS lokal gagal."
      else -> "Jaringan tampak sehat. Gunakan DoH, Proxy, atau Tor di WiFi publik."
    }
    WifiHealthResult(connected, transport, validated, captive, dns, ip, summary)
  }

  private fun cleanHost(input: String): String =
    input.trim().lowercase()
      .removePrefix("https://").removePrefix("http://")
      .substringBefore("/").substringBefore("?").substringBefore(":")
}
