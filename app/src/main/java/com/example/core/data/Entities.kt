package com.example.core.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tabs")
data class TabEntity(
  @PrimaryKey val id: String,
  val url: String,
  val title: String,
  val containerId: String = "personal",
  val collectionName: String = "",
  val lastAccess: Long = System.currentTimeMillis(),
  val isSuspended: Boolean = false,
)

@Entity(tableName = "history")
data class HistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val url: String,
  val title: String,
  val visitedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val folder: String = "Umum",
  val title: String,
  val url: String,
  val position: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "downloads")
data class DownloadEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val fileName: String,
  val url: String,
  val mimeType: String,
  val sizeBytes: Long,
  val localPath: String,
  val status: String, // TERTAHAN, MENGUNDUH, JEDA, SELESAI, GAGAL, DIBLOKIR
  val sha256: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "site_policy")
data class SitePolicyEntity(
  @PrimaryKey val origin: String,
  val shieldLevel: String = "STANDAR", // STANDAR, KETAT, MATI
  val blockJs: Boolean = false,
  val blockThirdPartyCookies: Boolean = true,
  val forceDark: Boolean = false,
  val allowExternalApps: Boolean = false,
  val cameraPolicy: String = "TOLAK", // TOLAK, TANYA, IZINKAN
  val micPolicy: String = "TOLAK",
  val locationPolicy: String = "TOLAK",
  val forgetOnClose: Boolean = false,
  val textZoomPercent: Int = 100,
)

@Entity(
  tableName = "site_alias",
  indices = [Index(value = ["host"], unique = true), Index(value = ["alias"], unique = true)],
)
data class SiteAliasEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val host: String,
  val alias: String,
  val enabled: Boolean = true,
)

@Entity(tableName = "proxy_profile")
data class ProxyProfileEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val type: String, // SOCKS5, HTTP, HTTPS, SHADOWSOCKS, SSH, WIREGUARD
  val host: String,
  val port: Int,
  val username: String = "",
  val sealedSecret: String = "",
  val isActive: Boolean = false,
  val notes: String = "",
)

@Entity(tableName = "credentials")
data class CredentialEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val origin: String,
  val username: String,
  val sealedPassword: String,
  val notes: String = "",
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "cases")
data class CaseEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val target: String = "",
  val notes: String = "",
  val evidenceText: String = "",
  val evidenceHash: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "userscripts")
data class UserScriptEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val hostPattern: String, // "*" atau domain tertentu
  val kind: String, // JS, CSS
  val code: String,
  val enabled: Boolean = true,
)

@Entity(tableName = "shortcuts")
data class ShortcutEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val url: String,
  val position: Int = 0,
)

@Entity(tableName = "filter_rules")
data class FilterRuleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val pattern: String,
  val enabled: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
)
