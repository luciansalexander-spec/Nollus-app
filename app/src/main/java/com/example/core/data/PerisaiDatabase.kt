package com.example.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    TabEntity::class,
    HistoryEntity::class,
    BookmarkEntity::class,
    DownloadEntity::class,
    SitePolicyEntity::class,
    SiteAliasEntity::class,
    ProxyProfileEntity::class,
    CredentialEntity::class,
    CaseEntity::class,
    UserScriptEntity::class,
    ShortcutEntity::class,
    FilterRuleEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class PerisaiDatabase : RoomDatabase() {
  abstract fun dao(): PerisaiDao

  companion object {
    @Volatile private var INSTANCE: PerisaiDatabase? = null

    fun get(context: Context): PerisaiDatabase =
      INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          PerisaiDatabase::class.java,
          "perisai_browser.db",
        ).fallbackToDestructiveMigration(true)
          .build()
          .also { INSTANCE = it }
      }
  }
}
