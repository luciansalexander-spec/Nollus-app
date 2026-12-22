package com.example.core.data

import android.content.Context
import android.content.SharedPreferences
import com.example.core.features.BrowserPreset
import com.example.core.features.FeatureRegistry
import com.example.core.network.NetworkMode
import com.example.ui.theme.ThemeMode
import org.json.JSONObject

data class SearchEngineSpec(
  val id: String,
  val name: String,
  val urlTemplate: String,
) {
  companion object {
    val all = listOf(
      SearchEngineSpec("brave", "Brave Search", "https://search.brave.com/search?q={q}"),
      SearchEngineSpec("ddg", "DuckDuckGo", "https://duckduckgo.com/?q={q}"),
      SearchEngineSpec("startpage", "Startpage", "https://www.startpage.com/do/search?q={q}"),
      SearchEngineSpec("searxng", "SearXNG (Publik)", "https://searx.be/search?q={q}"),
      SearchEngineSpec("google", "Google", "https://www.google.com/search?q={q}"),
    )
  }
}

enum class TorSecurityLevel(val label: String, val description: String) {
  STANDARD("Standard", "Semua fitur web aktif melalui jalur Tor."),
  SAFER("Safer", "Batasi skrip berisiko, audio/video tidak autoplay."),
  SAFEST("Safest", "JavaScript dimatikan total untuk keamanan maksimum."),
}

data class BrowserPrefs(
  val themeMode: ThemeMode = ThemeMode.DARK,
  val dynamicColor: Boolean = false,
  val toolbarOnBottom: Boolean = true,
  val searchEngineId: String = "brave",
  val customSearchTemplate: String = "",
  val dohProviderId: String = "cloudflare",
  val customDohUrl: String = "",
  val networkMode: NetworkMode = NetworkMode.DIRECT_DOH,
  val preset: BrowserPreset = BrowserPreset.HARIAN,
  val torSecurityLevel: TorSecurityLevel = TorSecurityLevel.SAFER,
  val features: Map<String, Boolean> = FeatureRegistry.defaults(),
  val totalBlockedCount: Long = 0L,
  val appLockEnabled: Boolean = false,
  val pinSaltHex: String = "",
  val pinHash: String = "",
  val downloadMode: String = "TANYA", // TANYA, BLOKIR, IZINKAN
  val aiEndpointUrl: String = "",
  val aiModelName: String = "",
)

class PrefsRepository(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences("perisai_prefs", Context.MODE_PRIVATE)

  fun load(): BrowserPrefs {
    val featMap = FeatureRegistry.defaults().toMutableMap()
    val rawFeat = prefs.getString("features_json", null)
    if (!rawFeat.isNullOrBlank()) {
      runCatching {
        val obj = JSONObject(rawFeat)
        featMap.keys.forEach { k ->
          if (obj.has(k)) featMap[k] = obj.getBoolean(k)
        }
      }
    }
    return BrowserPrefs(
      themeMode = runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.DARK.name)!!) }.getOrDefault(ThemeMode.DARK),
      dynamicColor = prefs.getBoolean("dynamic_color", false),
      toolbarOnBottom = prefs.getBoolean("toolbar_bottom", true),
      searchEngineId = prefs.getString("search_engine", "brave") ?: "brave",
      customSearchTemplate = prefs.getString("custom_search", "") ?: "",
      dohProviderId = prefs.getString("doh_provider", "cloudflare") ?: "cloudflare",
      customDohUrl = prefs.getString("custom_doh", "") ?: "",
      networkMode = runCatching { NetworkMode.valueOf(prefs.getString("network_mode", NetworkMode.DIRECT_DOH.name)!!) }.getOrDefault(NetworkMode.DIRECT_DOH),
      preset = runCatching { BrowserPreset.valueOf(prefs.getString("preset", BrowserPreset.HARIAN.name)!!) }.getOrDefault(BrowserPreset.HARIAN),
      torSecurityLevel = runCatching { TorSecurityLevel.valueOf(prefs.getString("tor_level", TorSecurityLevel.SAFER.name)!!) }.getOrDefault(TorSecurityLevel.SAFER),
      features = featMap,
      totalBlockedCount = prefs.getLong("total_blocked", 0L),
      appLockEnabled = prefs.getBoolean("app_lock_enabled", false),
      pinSaltHex = prefs.getString("pin_salt", "") ?: "",
      pinHash = prefs.getString("pin_hash", "") ?: "",
      downloadMode = prefs.getString("download_mode", "TANYA") ?: "TANYA",
      aiEndpointUrl = prefs.getString("ai_endpoint", "") ?: "",
      aiModelName = prefs.getString("ai_model", "") ?: "",
    )
  }

  fun save(p: BrowserPrefs) {
    val featJson = JSONObject().apply {
      p.features.forEach { (k, v) -> put(k, v) }
    }.toString()
    prefs.edit()
      .putString("theme_mode", p.themeMode.name)
      .putBoolean("dynamic_color", p.dynamicColor)
      .putBoolean("toolbar_bottom", p.toolbarOnBottom)
      .putString("search_engine", p.searchEngineId)
      .putString("custom_search", p.customSearchTemplate)
      .putString("doh_provider", p.dohProviderId)
      .putString("custom_doh", p.customDohUrl)
      .putString("network_mode", p.networkMode.name)
      .putString("preset", p.preset.name)
      .putString("tor_level", p.torSecurityLevel.name)
      .putString("features_json", featJson)
      .putLong("total_blocked", p.totalBlockedCount)
      .putBoolean("app_lock_enabled", p.appLockEnabled)
      .putString("pin_salt", p.pinSaltHex)
      .putString("pin_hash", p.pinHash)
      .putString("download_mode", p.downloadMode)
      .putString("ai_endpoint", p.aiEndpointUrl)
      .putString("ai_model", p.aiModelName)
      .apply()
  }

  /**
   * Export configuration JSON without passwords, vault keys, or PIN hashes (Z-05).
   */
  fun exportSafeJson(p: BrowserPrefs): String = JSONObject().apply {
    put("app", "Nollus")
    put("version", "1.3")
    put("themeMode", p.themeMode.name)
    put("dynamicColor", p.dynamicColor)
    put("toolbarOnBottom", p.toolbarOnBottom)
    put("searchEngineId", p.searchEngineId)
    put("dohProviderId", p.dohProviderId)
    put("preset", p.preset.name)
    put("torSecurityLevel", p.torSecurityLevel.name)
    put("downloadMode", p.downloadMode)
    put("features", JSONObject().apply { p.features.forEach { (k, v) -> put(k, v) } })
  }.toString(2)

  fun importSafeJson(json: String, current: BrowserPrefs): Result<BrowserPrefs> = runCatching {
    val obj = JSONObject(json)
    val featMap = current.features.toMutableMap()
    obj.optJSONObject("features")?.let { fObj ->
      featMap.keys.forEach { k -> if (fObj.has(k)) featMap[k] = fObj.getBoolean(k) }
    }
    current.copy(
      themeMode = runCatching { ThemeMode.valueOf(obj.optString("themeMode", current.themeMode.name)) }.getOrDefault(current.themeMode),
      dynamicColor = obj.optBoolean("dynamicColor", current.dynamicColor),
      toolbarOnBottom = obj.optBoolean("toolbarOnBottom", current.toolbarOnBottom),
      searchEngineId = obj.optString("searchEngineId", current.searchEngineId),
      dohProviderId = obj.optString("dohProviderId", current.dohProviderId),
      preset = runCatching { BrowserPreset.valueOf(obj.optString("preset", current.preset.name)) }.getOrDefault(current.preset),
      torSecurityLevel = runCatching { TorSecurityLevel.valueOf(obj.optString("torSecurityLevel", current.torSecurityLevel.name)) }.getOrDefault(current.torSecurityLevel),
      downloadMode = obj.optString("downloadMode", current.downloadMode),
      features = featMap,
    ).also { save(it) }
  }
}
