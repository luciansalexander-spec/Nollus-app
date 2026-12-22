package com.example

import android.app.Application
import com.example.core.data.PerisaiDatabase
import com.example.core.data.PrefsRepository
import com.example.core.network.NetworkRouter
import com.example.core.osint.OsintService

class PerisaiApp : Application() {
  lateinit var database: PerisaiDatabase
    private set
  lateinit var prefsRepo: PrefsRepository
    private set
  lateinit var networkRouter: NetworkRouter
    private set
  lateinit var osintService: OsintService
    private set

  override fun onCreate() {
    super.onCreate()
    database = PerisaiDatabase.get(this)
    prefsRepo = PrefsRepository(this)
    networkRouter = NetworkRouter()
    osintService = OsintService(networkRouter)
  }
}
