package com.example.core.engine

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ContainerPersonal
import com.example.ui.theme.ContainerPrivate
import com.example.ui.theme.ContainerResearch
import com.example.ui.theme.ContainerTor
import com.example.ui.theme.ContainerWork
import java.util.UUID

enum class BrowserContainer(val id: String, val label: String, val isEphemeral: Boolean, val color: Color) {
  PERSONAL("personal", "Harian", false, ContainerPersonal),
  WORK("work", "Kerja", false, ContainerWork),
  RESEARCH("research", "Riset", false, ContainerResearch),
  PRIVATE("private", "Privat", true, ContainerPrivate),
  TOR("tor", "Tor", true, ContainerTor);

  companion object {
    fun fromId(id: String): BrowserContainer = entries.firstOrNull { it.id == id } ?: PERSONAL
  }
}

data class BrowserTab(
  val id: String = UUID.randomUUID().toString(),
  val url: String = "",
  val title: String = "Beranda",
  val container: BrowserContainer = BrowserContainer.PERSONAL,
  val collectionName: String = "",
  val isLoading: Boolean = false,
  val progress: Int = 0,
  val canGoBack: Boolean = false,
  val canGoForward: Boolean = false,
  val isDesktopMode: Boolean = false,
  val isReaderMode: Boolean = false,
  val isSuspended: Boolean = false,
  val blockedOnTab: Int = 0,
  val lastAccess: Long = System.currentTimeMillis(),
)

data class NetworkLogEntry(
  val id: Long,
  val url: String,
  val method: String = "GET",
  val resourceType: String,
  val blocked: Boolean,
  val reason: String,
  val timestampMs: Long = System.currentTimeMillis(),
)

data class ConsoleLogEntry(
  val id: Long,
  val level: String,
  val message: String,
  val source: String,
  val timestampMs: Long = System.currentTimeMillis(),
)

data class PendingDownload(
  val url: String,
  val fileName: String,
  val mimeType: String,
  val contentLength: Long,
  val originHost: String,
)

data class PendingExternalIntent(
  val url: String,
  val originHost: String,
)

enum class AppRoute(val label: String) {
  HOME("Beranda"),
  BROWSER("Browser"),
  TABS("Tab"),
  NETWORK("Jaringan"),
  TOR("Tor"),
  TOOLS("Alat"),
  OSINT("OSINT"),
  SECTOOLS("Keamanan"),
  INSPECTOR("Inspector"),
  VAULT("Vault"),
  DATA("Data"),
  FEATURES("Semua Fitur"),
  ALIASES("Alias URL"),
  SETTINGS("Pengaturan"),
  EXTENSIONS("Ekstensi"),
}
