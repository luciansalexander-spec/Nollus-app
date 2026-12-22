package com.example.core.features

/**
 * Single source of truth feature toggle registry (Design Doc 15.1 & PRD 0).
 */
enum class FeatureCategory(val label: String) {
  PERISAI("Perisai & Privasi"),
  JARINGAN("Jaringan & Tor"),
  KENYAMANAN("Kenyamanan & Tampilan"),
  MEMORI("Performa & Memori"),
  KEAMANAN("Keamanan"),
  ALAT("DevTools & OSINT"),
}

enum class FeatureScope { GLOBAL, SITE }

data class FeatureSpec(
  val id: String,
  val title: String,
  val description: String,
  val category: FeatureCategory,
  val defaultEnabled: Boolean,
  val scope: FeatureScope = FeatureScope.GLOBAL,
  val isProtection: Boolean = false,
  val needsRestart: Boolean = false,
)

enum class BrowserPreset(val label: String, val summary: String) {
  HARIAN("Harian", "Perisai Standar · Langsung + DoH · Riwayat aktif"),
  HEMAT("Hemat", "Perisai Standar · Tab cepat tidur · Tanpa prefetch"),
  PARANOID("Paranoid", "Perisai Ketat · Mode Tor · Tanpa Jejak"),
  PENELITI("Peneliti", "Perisai Standar · Proxy · DevTools & OSINT aktif"),
}

object FeatureRegistry {
  val all: List<FeatureSpec> = listOf(
    FeatureSpec("adblock", "Blokir iklan & pelacak (S-01)", "Menahan domain iklan dan analitik di level request.", FeatureCategory.PERISAI, true, FeatureScope.SITE, true),
    FeatureSpec("https_only", "HTTPS-only (S-02)", "Meningkatkan koneksi HTTP menjadi HTTPS secara otomatis.", FeatureCategory.PERISAI, true, FeatureScope.GLOBAL, true),
    FeatureSpec("block_3p_cookies", "Blokir cookie pihak ketiga (S-03)", "Mempartisi dan membatasi cookie lintas situs.", FeatureCategory.PERISAI, true, FeatureScope.SITE, true),
    FeatureSpec("fingerprint_protect", "Proteksi fingerprinting (S-05)", "Menyamarkan sinyal layar/navigator umum.", FeatureCategory.PERISAI, true, FeatureScope.GLOBAL, true),
    FeatureSpec("strip_tracking_params", "Bersihkan parameter pelacak (S-06)", "Menghapus utm_*, fbclid, gclid, dan parameter serupa.", FeatureCategory.PERISAI, true),
    FeatureSpec("block_cookie_banners", "Blokir banner cookie (S-07)", "Menyembunyikan popup persetujuan cookie yang mengganggu.", FeatureCategory.PERISAI, true),
    FeatureSpec("forgetful_browsing", "Tanpa Jejak / Forgetful (S-08, J-02)", "Tidak menulis riwayat atau cache ke penyimpanan lokal.", FeatureCategory.PERISAI, false, FeatureScope.GLOBAL, true),
    FeatureSpec("doh_enabled", "DNS-over-HTTPS (N-04, Q-03)", "Enkripsi kueri DNS melalui resolver pilihan.", FeatureCategory.JARINGAN, true, FeatureScope.GLOBAL, true),
    FeatureSpec("kill_switch", "Kill switch fail-closed (N-03)", "Tahan semua trafik bila proxy atau Tor gagal tersambung.", FeatureCategory.JARINGAN, true, FeatureScope.GLOBAL, true),
    FeatureSpec("block_external_apps", "Cegah buka app lain (Q-07)", "Minta konfirmasi sebelum membuka Play Store atau app eksternal.", FeatureCategory.KENYAMANAN, true),
    FeatureSpec("anti_popup", "Anti-klik iklan & popup (Q-06)", "Menahan redirect paksa dan popup tanpa izin pengguna.", FeatureCategory.KENYAMANAN, true),
    FeatureSpec("anti_download", "Tanya sebelum mengunduh (Q-05)", "Tampilkan detail file sebelum unduhan dimulai.", FeatureCategory.KENYAMANAN, true),
    FeatureSpec("block_autoplay", "Blokir autoplay media (Q-08)", "Mencegah video/audio berputar otomatis.", FeatureCategory.KENYAMANAN, true),
    FeatureSpec("url_alias", "Alias URL visual (Q-01)", "Tampilkan alias pendek di address bar (validasi anti-phishing aktif).", FeatureCategory.KENYAMANAN, false),
    FeatureSpec("url_alias_navigate", "Ketik alias untuk membuka (Q-01)", "Izinkan mengetik alias di omnibox untuk membuka situs.", FeatureCategory.KENYAMANAN, false),
    FeatureSpec("dark_mode_web", "Mode gelap web (B-05)", "Injeksi tema gelap pada halaman web terang.", FeatureCategory.KENYAMANAN, false, FeatureScope.SITE),
    FeatureSpec("quick_toggle_bar", "Quick toggle di toolbar (Q-09)", "Tampilkan tombol cepat Perisai dan mode di toolbar.", FeatureCategory.KENYAMANAN, true),
    FeatureSpec("one_hand_mode", "Mode satu tangan (Q-11)", "Turunkan kontrol utama agar mudah dijangkau ibu jari.", FeatureCategory.KENYAMANAN, false),
    FeatureSpec("reduce_animations", "Kurangi animasi", "Matikan transisi gerak untuk respons cepat & hemat baterai.", FeatureCategory.KENYAMANAN, false),
    FeatureSpec("auto_suspend_tabs", "Tidurkan tab diam (M-01)", "Bebaskan RAM tab latar yang tidak aktif.", FeatureCategory.MEMORI, true),
    FeatureSpec("saver_mode", "Mode Hemat RAM (M-02)", "Matikan prefetch dan percepat tidur tab (5 menit).", FeatureCategory.MEMORI, false),
    FeatureSpec("phishing_warning", "Peringatan phishing lokal (K-04)", "Periksa pola URL mencurigakan dan Punycode.", FeatureCategory.KEAMANAN, true, FeatureScope.GLOBAL, true),
    FeatureSpec("block_screenshot_private", "Blokir screenshot privat (K-07)", "Aktifkan FLAG_SECURE pada tab Privat dan mode Tor.", FeatureCategory.KEAMANAN, true, FeatureScope.GLOBAL, true),
    FeatureSpec("inspector_enabled", "DevTools & Inspector (D-01–D-05)", "Aktifkan panel DOM, Console, Network Log, dan Storage.", FeatureCategory.ALAT, true),
    FeatureSpec("userscripts_enabled", "Userscript & CSS kustom (P-06)", "Izinkan injeksi skrip/gaya lokal per domain.", FeatureCategory.ALAT, false),
  )

  fun defaults(): Map<String, Boolean> = all.associate { it.id to it.defaultEnabled }

  fun presetOverrides(preset: BrowserPreset): Map<String, Boolean> = when (preset) {
    BrowserPreset.HARIAN -> defaults()
    BrowserPreset.HEMAT -> defaults() + mapOf(
      "auto_suspend_tabs" to true,
      "saver_mode" to true,
      "reduce_animations" to true,
      "block_autoplay" to true,
    )
    BrowserPreset.PARANOID -> defaults() + mapOf(
      "adblock" to true,
      "https_only" to true,
      "block_3p_cookies" to true,
      "fingerprint_protect" to true,
      "forgetful_browsing" to true,
      "kill_switch" to true,
      "block_screenshot_private" to true,
      "inspector_enabled" to false,
      "userscripts_enabled" to false,
    )
    BrowserPreset.PENELITI -> defaults() + mapOf(
      "inspector_enabled" to true,
      "userscripts_enabled" to true,
      "kill_switch" to true,
      "strip_tracking_params" to true,
    )
  }
}
