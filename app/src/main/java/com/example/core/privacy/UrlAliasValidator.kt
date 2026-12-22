package com.example.core.privacy

import android.net.Uri

/**
 * URL Alias validation strictly implementing PRD 10.9 rules.
 */
object UrlAliasValidator {
  private val officialSuffixes = setOf(
    "com", "net", "org", "edu", "gov", "mil", "int", "info", "biz", "name", "pro",
    "io", "ai", "dev", "app", "cloud", "tech", "online", "site", "store", "shop",
    "xyz", "me", "co", "tv", "cc", "gg", "ly", "to", "sh", "ws", "fm", "so", "is",
    "id", "co.id", "go.id", "ac.id", "or.id", "web.id", "sch.id", "my.id", "biz.id",
    "uk", "co.uk", "org.uk", "de", "fr", "jp", "co.jp", "sg", "com.sg", "au", "com.au",
    "ca", "nl", "eu", "ru", "cn", "in", "br", "kr", "tw", "hk", "ph", "my", "th", "vn",
    "onion", "local", "localhost", "arpa",
  )

  private val validAliasRegex = Regex("^[a-z0-9][a-z0-9.-]*[a-z0-9]$")

  sealed class ValidationResult {
    data class Valid(val normalizedHost: String, val normalizedAlias: String) : ValidationResult()
    data class Invalid(val reason: String) : ValidationResult()
  }

  fun validate(rawHost: String, rawAlias: String, existingAliases: Set<String> = emptySet(), existingHosts: Set<String> = emptySet()): ValidationResult {
    val host = rawHost.trim().lowercase()
      .removePrefix("https://").removePrefix("http://")
      .substringBefore("/").substringBefore("?").substringBefore(":")
    val alias = rawAlias.trim().lowercase()

    if (host.isEmpty() || !host.contains(".")) {
      return ValidationResult.Invalid("Host asli harus berupa domain valid (contoh: www.google.com).")
    }
    if (alias.isEmpty() || alias.length > 32) {
      return ValidationResult.Invalid("Alias harus 1–32 karakter.")
    }
    if (alias.length == 1) {
      if (!alias[0].isLetterOrDigit()) {
        return ValidationResult.Invalid("Alias hanya boleh huruf, angka, titik, dan strip ASCII.")
      }
    } else if (!validAliasRegex.matches(alias) || alias.contains("..")) {
      return ValidationResult.Invalid("Alias hanya boleh huruf, angka, titik, dan strip ASCII tanpa '..'.")
    }

    // Rule 2: Reject aliases ending in official TLDs / public suffixes
    val labels = alias.split(".")
    val last = labels.last()
    val lastTwo = if (labels.size >= 2) "${labels[labels.size - 2]}.${labels.last()}" else ""
    if (last in officialSuffixes || lastTwo in officialSuffixes) {
      return ValidationResult.Invalid("Ditolak: alias tidak boleh berakhiran TLD resmi (.$last) untuk mencegah phishing.")
    }

    // Rule 3: Duplicate checks
    if (alias in existingAliases.map { it.lowercase() }) {
      return ValidationResult.Invalid("Alias '$alias' sudah digunakan.")
    }
    if (host in existingHosts.map { it.lowercase() }) {
      return ValidationResult.Invalid("Host '$host' sudah memiliki alias.")
    }

    return ValidationResult.Valid(host, alias)
  }

  /**
   * Exact host match only (PRD 10.9 rule 5): subdomains are NOT rewritten.
   */
  fun formatDisplayUrl(url: String, aliases: Map<String, String>): Pair<String, Boolean> {
    val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return url to false
    val alias = aliases[host] ?: return host to false
    return alias to true
  }
}

/**
 * Tracking parameter stripper (S-06), HTTPS upgrade (S-02), and real ad/tracker/phishing filter engine (S-01, K-04).
 */
object PrivacyFilterEngine {
  private val trackingParams = setOf(
    "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
    "fbclid", "gclid", "gclsrc", "dclid", "msclkid", "twclid", "ttclid", "igshid",
    "mc_cid", "mc_eid", "ref_src", "ref_url", "_hsenc", "_hsmi", "yclid", "wickedid",
    "si", "spm", "scm", "pvid", "from", "mkt_tok",
  )

  private val builtInBlockedDomains = listOf(
    "doubleclick.net", "googlesyndication.com", "googleadservices.com", "google-analytics.com",
    "googletagmanager.com", "googletagservices.com", "adservice.google.com", "pagead2.googlesyndication.com",
    "facebook.net", "connect.facebook.net", "pixel.facebook.com", "graph.facebook.com/tr",
    "analytics.tiktok.com", "ads.tiktok.com", "ads-twitter.com", "analytics.twitter.com",
    "scorecardresearch.com", "quantserve.com", "taboola.com", "outbrain.com", "criteo.com",
    "criteo.net", "pubmatic.com", "rubiconproject.com", "openx.net", "adnxs.com",
    "casalemedia.com", "adsrvr.org", "hotjar.com", "mixpanel.com", "amplitude.com",
    "segment.io", "segment.com", "fullstory.com", "mouseflow.com", "clarity.ms",
    "branch.io", "app.link", "adjust.com", "appsflyer.com", "kochava.com",
    "amazon-adsystem.com", "assoc-amazon.com", "media.net", "popads.net", "popcash.net",
    "propellerads.com", "exoclick.com", "mgid.com", "revcontent.com", "zedo.com",
    "adcolony.com", "unityads.unity3d.com", "applovin.com", "ironsrc.com", "chartboost.com",
    "vungle.com", "inmobi.com", "mopub.com", "bugsnag.com", "sentry.io", "newrelic.com",
  )

  private val blockedPathTokens = listOf(
    "/pagead/", "/ads.js", "/adserver", "/pixel?", "/beacon?", "/telemetry", "/track.js", "/analytics.js",
  )

  private val phishingSuspiciousKeywords = listOf(
    "login-verify", "secure-update-account", "bank-verifikasi", "hadiah-gratis",
    "claim-prize", "wallet-restore-seed", "airdrop-verify", "free-crypto-claim",
    "paypal-suspended", "appleid-unlock", "akun-diblokir",
  )

  private val externalAppSchemes = setOf(
    "market", "intent", "tel", "sms", "mailto", "whatsapp", "tg", "gojek", "grab", "shopeeid", "tokopedia",
  )

  fun shouldBlock(url: String, customRules: List<String> = emptyList(), strictMode: Boolean = false): Boolean {
    val lower = url.lowercase()
    val host = runCatching { Uri.parse(lower).host }.getOrNull().orEmpty()
    if (host.isNotEmpty() && builtInBlockedDomains.any { host == it || host.endsWith(".$it") }) {
      return true
    }
    if (customRules.any { rule ->
        val r = rule.trim().lowercase().removePrefix("||").removeSuffix("^")
        r.isNotEmpty() && (host.contains(r) || lower.contains(r))
      }
    ) {
      return true
    }
    if (strictMode && blockedPathTokens.any { lower.contains(it) }) {
      return true
    }
    return false
  }

  fun stripTrackingParams(url: String): String {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return url
    if (uri.scheme != "http" && uri.scheme != "https") return url
    val queryNames = runCatching { uri.queryParameterNames }.getOrNull() ?: return url
    if (queryNames.none { it.lowercase() in trackingParams }) return url
    val builder = uri.buildUpon().clearQuery()
    for (name in queryNames) {
      if (name.lowercase() !in trackingParams) {
        uri.getQueryParameters(name).forEach { v -> builder.appendQueryParameter(name, v) }
      }
    }
    return builder.build().toString()
  }

  fun upgradeToHttps(url: String): String {
    val trimmed = url.trim()
    if (trimmed.startsWith("http://", ignoreCase = true)) {
      val host = runCatching { Uri.parse(trimmed).host }.getOrNull().orEmpty()
      if (host != "localhost" && host != "127.0.0.1" && !host.endsWith(".onion") && !host.startsWith("192.168.")) {
        return "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
      }
    }
    return trimmed
  }

  fun checkPhishingWarning(url: String): String? {
    val lower = url.lowercase()
    val host = runCatching { Uri.parse(lower).host }.getOrNull().orEmpty()
    if (host.startsWith("xn--")) {
      return "Domain menggunakan Punycode (IDN) yang bisa meniru situs lain: $host"
    }
    if (host.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$")) && lower.contains("login")) {
      return "Halaman login diakses langsung melalui alamat IP mentah ($host)."
    }
    val hit = phishingSuspiciousKeywords.firstOrNull { lower.contains(it) }
    if (hit != null) {
      return "Pola URL mencurigakan terdeteksi ('$hit'). Pastikan keaslian domain."
    }
    if (host.count { it == '-' } >= 4) {
      return "Domain memiliki banyak tanda strip yang tidak lazim: $host"
    }
    return null
  }

  fun isExternalAppScheme(url: String): Boolean {
    val scheme = runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull() ?: return false
    return scheme in externalAppSchemes || (scheme != "http" && scheme != "https" && scheme != "about" && scheme != "data" && scheme != "javascript" && scheme != "blob")
  }

  fun extractOriginHost(url: String): String =
    runCatching { Uri.parse(url).host?.lowercase() }.getOrNull().orEmpty()

  /**
   * Builds a clean search URL or normalized URL from omnibox input.
   */
  fun resolveInput(input: String, searchEngineTemplate: String, aliasLookup: Map<String, String> = emptyMap()): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return ""
    // Optional reverse alias lookup
    val lower = trimmed.lowercase()
    if (lower in aliasLookup) {
      return "https://${aliasLookup[lower]}"
    }
    if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) || trimmed.startsWith("about:", true)) {
      return trimmed
    }
    val looksLikeDomain = !trimmed.contains(" ") && (trimmed.contains(".") || trimmed.startsWith("localhost"))
    return if (looksLikeDomain) {
      "https://$trimmed"
    } else {
      searchEngineTemplate.replace("{q}", Uri.encode(trimmed))
    }
  }
}
