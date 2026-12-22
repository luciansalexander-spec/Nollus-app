package com.example.core.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PerisaiDao {
  // Tabs
  @Query("SELECT * FROM tabs ORDER BY lastAccess DESC")
  fun observeTabs(): Flow<List<TabEntity>>

  @Query("SELECT * FROM tabs ORDER BY lastAccess DESC")
  suspend fun getTabsOnce(): List<TabEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTab(tab: TabEntity)

  @Query("DELETE FROM tabs WHERE id = :id")
  suspend fun deleteTab(id: String)

  @Query("DELETE FROM tabs")
  suspend fun clearTabs()

  // History
  @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 300")
  fun observeHistory(): Flow<List<HistoryEntity>>

  @Insert
  suspend fun insertHistory(entry: HistoryEntity)

  @Query("DELETE FROM history WHERE id = :id")
  suspend fun deleteHistory(id: Long)

  @Query("DELETE FROM history")
  suspend fun clearHistory()

  // Bookmarks
  @Query("SELECT * FROM bookmarks ORDER BY folder ASC, position ASC, createdAt DESC")
  fun observeBookmarks(): Flow<List<BookmarkEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBookmark(bookmark: BookmarkEntity)

  @Delete
  suspend fun deleteBookmark(bookmark: BookmarkEntity)

  // Downloads
  @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
  fun observeDownloads(): Flow<List<DownloadEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertDownload(dl: DownloadEntity): Long

  @Update
  suspend fun updateDownload(dl: DownloadEntity)

  @Delete
  suspend fun deleteDownload(dl: DownloadEntity)

  // Site policies
  @Query("SELECT * FROM site_policy ORDER BY origin ASC")
  fun observeSitePolicies(): Flow<List<SitePolicyEntity>>

  @Query("SELECT * FROM site_policy WHERE origin = :origin LIMIT 1")
  suspend fun getSitePolicy(origin: String): SitePolicyEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSitePolicy(policy: SitePolicyEntity)

  @Query("DELETE FROM site_policy WHERE origin = :origin")
  suspend fun deleteSitePolicy(origin: String)

  // Site aliases
  @Query("SELECT * FROM site_alias ORDER BY alias ASC")
  fun observeAliases(): Flow<List<SiteAliasEntity>>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertAlias(alias: SiteAliasEntity)

  @Update
  suspend fun updateAlias(alias: SiteAliasEntity)

  @Delete
  suspend fun deleteAlias(alias: SiteAliasEntity)

  // Proxy profiles
  @Query("SELECT * FROM proxy_profile ORDER BY isActive DESC, name ASC")
  fun observeProxies(): Flow<List<ProxyProfileEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProxy(proxy: ProxyProfileEntity): Long

  @Query("UPDATE proxy_profile SET isActive = 0")
  suspend fun deactivateAllProxies()

  @Query("UPDATE proxy_profile SET isActive = 1 WHERE id = :id")
  suspend fun activateProxy(id: Long)

  @Delete
  suspend fun deleteProxy(proxy: ProxyProfileEntity)

  // Credentials / Vault
  @Query("SELECT * FROM credentials ORDER BY origin ASC, username ASC")
  fun observeCredentials(): Flow<List<CredentialEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCredential(credential: CredentialEntity)

  @Delete
  suspend fun deleteCredential(credential: CredentialEntity)

  @Query("DELETE FROM credentials")
  suspend fun clearCredentials()

  // OSINT Cases
  @Query("SELECT * FROM cases ORDER BY updatedAt DESC")
  fun observeCases(): Flow<List<CaseEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCase(item: CaseEntity)

  @Delete
  suspend fun deleteCase(item: CaseEntity)

  // Userscripts & Custom CSS
  @Query("SELECT * FROM userscripts ORDER BY name ASC")
  fun observeUserScripts(): Flow<List<UserScriptEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertUserScript(script: UserScriptEntity)

  @Delete
  suspend fun deleteUserScript(script: UserScriptEntity)

  // Shortcuts
  @Query("SELECT * FROM shortcuts ORDER BY position ASC")
  fun observeShortcuts(): Flow<List<ShortcutEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertShortcut(shortcut: ShortcutEntity)

  @Delete
  suspend fun deleteShortcut(shortcut: ShortcutEntity)

  // Custom Filter Rules
  @Query("SELECT * FROM filter_rules ORDER BY createdAt DESC")
  fun observeFilterRules(): Flow<List<FilterRuleEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFilterRule(rule: FilterRuleEntity)

  @Delete
  suspend fun deleteFilterRule(rule: FilterRuleEntity)
}
