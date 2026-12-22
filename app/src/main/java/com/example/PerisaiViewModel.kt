package com.example

import android.app.Application
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.BookmarkEntity
import com.example.core.data.BrowserPrefs
import com.example.core.data.CaseEntity
import com.example.core.data.CredentialEntity
import com.example.core.data.DownloadEntity
import com.example.core.data.FilterRuleEntity
import com.example.core.data.HistoryEntity
import com.example.core.data.ProxyProfileEntity
import com.example.core.data.SearchEngineSpec
import com.example.core.data.ShortcutEntity
import com.example.core.data.SiteAliasEntity
import com.example.core.data.SitePolicyEntity
import com.example.core.data.TabEntity
import com.example.core.data.TorSecurityLevel
import com.example.core.data.UserScriptEntity
import com.example.core.engine.AppRoute
import com.example.core.engine.BrowserContainer
import com.example.core.engine.BrowserTab
import com.example.core.engine.ConsoleLogEntry
import com.example.core.engine.NetworkLogEntry
import com.example.core.engine.PendingDownload
import com.example.core.engine.PendingExternalIntent
import com.example.core.features.BrowserPreset
import com.example.core.features.FeatureRegistry
import com.example.core.memory.MemoryMonitor
import com.example.core.memory.MemorySnapshot
import com.example.core.network.ConnectionState
import com.example.core.network.DohProvider
import com.example.core.network.LocalTunnelHit
import com.example.core.network.NetworkCheckResult
import com.example.core.network.NetworkMode
import com.example.core.network.ProxyDiscovery
import com.example.core.privacy.PrivacyFilterEngine
import com.example.core.privacy.UrlAliasValidator
import com.example.core.security.VaultCrypto
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

class PerisaiViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as PerisaiApp
  private val dao = app.database.dao()
  val prefsRepo = app.prefsRepo
  val networkRouter = app.networkRouter
  val osintService = app.osintService

  private val logCounter = AtomicLong(1L)

  // Preferences
  private val _prefs = MutableStateFlow(prefsRepo.load())
  val prefs: StateFlow<BrowserPrefs> = _prefs.asStateFlow()

  // Lock state
  private val _isAppLocked = MutableStateFlow(_prefs.value.appLockEnabled && _prefs.value.pinHash.isNotEmpty())
  val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

  // Navigation stack
  private val _backStack = MutableStateFlow(listOf(AppRoute.HOME))
  val currentRoute: StateFlow<AppRoute> = MutableStateFlow(AppRoute.HOME).also { flow ->
    viewModelScope.launch {
      _backStack.collect { stack -> flow.value = stack.lastOrNull() ?: AppRoute.HOME }
    }
  }
  val canNavigateBack: Boolean get() = _backStack.value.size > 1

  // Tabs (ephemeral Private & Tor tabs are never persisted to Room!)
  private val _tabs = MutableStateFlow(listOf(BrowserTab(title = "Beranda", url = "")))
  val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

  private val _activeTabId = MutableStateFlow(_tabs.value.first().id)
  val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

  private val recentlyClosed = ArrayDeque<BrowserTab>()
  val hasRecentlyClosed: Boolean get() = recentlyClosed.isNotEmpty()

  // Network / Tor state
  private val _connectionState = MutableStateFlow(
    if (_prefs.value.networkMode == NetworkMode.DIRECT_DOH) ConnectionState.SIAP else ConnectionState.MATI
  )
  val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

  private val _lastNetworkCheck = MutableStateFlow<NetworkCheckResult?>(null)
  val lastNetworkCheck: StateFlow<NetworkCheckResult?> = _lastNetworkCheck.asStateFlow()

  private val _isDiscoveringProxy = MutableStateFlow(false)
  val isDiscoveringProxy: StateFlow<Boolean> = _isDiscoveringProxy.asStateFlow()

  private val _discoveryStatus = MutableStateFlow("")
  val discoveryStatus: StateFlow<String> = _discoveryStatus.asStateFlow()

  private val _detectedLocalTunnels = MutableStateFlow<List<LocalTunnelHit>>(emptyList())
  val detectedLocalTunnels: StateFlow<List<LocalTunnelHit>> = _detectedLocalTunnels.asStateFlow()

  // Memory
  private val _memorySnapshot = MutableStateFlow(MemoryMonitor.read(application))
  val memorySnapshot: StateFlow<MemorySnapshot> = _memorySnapshot.asStateFlow()

  // Inspector logs (in-RAM only, never persisted to disk, cleared on Tor/Panic)
  private val _networkLogs = MutableStateFlow<List<NetworkLogEntry>>(emptyList())
  val networkLogs: StateFlow<List<NetworkLogEntry>> = _networkLogs.asStateFlow()

  private val _consoleLogs = MutableStateFlow<List<ConsoleLogEntry>>(emptyList())
  val consoleLogs: StateFlow<List<ConsoleLogEntry>> = _consoleLogs.asStateFlow()

  private val _lastPageSource = MutableStateFlow("")
  val lastPageSource: StateFlow<String> = _lastPageSource.asStateFlow()

  private val _lastStorageDump = MutableStateFlow("")
  val lastStorageDump: StateFlow<String> = _lastStorageDump.asStateFlow()

  private val _lastDomDump = MutableStateFlow("")
  val lastDomDump: StateFlow<String> = _lastDomDump.asStateFlow()

  // WebView action triggers
  private val _reloadNonce = MutableStateFlow(0)
  val reloadNonce: StateFlow<Int> = _reloadNonce.asStateFlow()

  private val _backNonce = MutableStateFlow(0)
  val backNonce: StateFlow<Int> = _backNonce.asStateFlow()

  private val _forwardNonce = MutableStateFlow(0)
  val forwardNonce: StateFlow<Int> = _forwardNonce.asStateFlow()

  private val _jsCommand = MutableStateFlow<Pair<Long, String>?>(null)
  val jsCommand: StateFlow<Pair<Long, String>?> = _jsCommand.asStateFlow()

  private val _findQuery = MutableStateFlow("")
  val findQuery: StateFlow<String> = _findQuery.asStateFlow()

  private val _printNonce = MutableStateFlow(0)
  val printNonce: StateFlow<Int> = _printNonce.asStateFlow()

  // Pending confirmations
  private val _pendingDownload = MutableStateFlow<PendingDownload?>(null)
  val pendingDownload: StateFlow<PendingDownload?> = _pendingDownload.asStateFlow()

  private val _pendingExternalIntent = MutableStateFlow<PendingExternalIntent?>(null)
  val pendingExternalIntent: StateFlow<PendingExternalIntent?> = _pendingExternalIntent.asStateFlow()

  // Toast / Snackbar message queue
  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  // Persistent DB Flows
  val history = dao.observeHistory().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val bookmarks = dao.observeBookmarks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val downloads = dao.observeDownloads().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val sitePolicies = dao.observeSitePolicies().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val aliases = dao.observeAliases().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val proxies = dao.observeProxies().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val credentials = dao.observeCredentials().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val cases = dao.observeCases().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val userScripts = dao.observeUserScripts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val shortcuts = dao.observeShortcuts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val filterRules = dao.observeFilterRules().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  // Active WebView reference for controlled operations (cleared on panic/suspend)
  var activeWebView: WebView? = null

  init {
    viewModelScope.launch {
      // Seed default shortcuts if empty
      val existingShortcuts = shortcuts.value
      if (existingShortcuts.isEmpty()) {
        dao.observeShortcuts().stateIn(viewModelScope).value.ifEmpty {
          val defaults = listOf(
            ShortcutEntity(title = "Brave Search", url = "https://search.brave.com", position = 0),
            ShortcutEntity(title = "DuckDuckGo", url = "https://duckduckgo.com", position = 1),
            ShortcutEntity(title = "Wikipedia", url = "https://id.wikipedia.org", position = 2),
            ShortcutEntity(title = "EFF", url = "https://www.eff.org", position = 3),
            ShortcutEntity(title = "Check Tor", url = "https://check.torproject.org", position = 4),
          )
          defaults.forEach { dao.upsertShortcut(it) }
          defaults
        }
      }
      // Restore non-ephemeral tabs
      val saved = dao.getTabsOnce()
      if (saved.isNotEmpty()) {
        val restored = saved.map {
          BrowserTab(
            id = it.id,
            url = it.url,
            title = it.title,
            container = BrowserContainer.fromId(it.containerId),
            collectionName = it.collectionName,
            isSuspended = it.isSuspended,
            lastAccess = it.lastAccess,
          )
        }
        _tabs.value = restored
        _activeTabId.value = restored.first().id
      }
    }
    if (_prefs.value.networkMode != NetworkMode.DIRECT_DOH) {
      checkNetworkConnection()
    }
  }

  fun showMessage(msg: String) {
    _statusMessage.value = msg
  }

  fun consumeMessage() {
    _statusMessage.value = null
  }

  // Navigation
  fun navigateTo(route: AppRoute) {
    _backStack.update { stack ->
      if (stack.lastOrNull() == route) stack else stack + route
    }
    if (route == AppRoute.SETTINGS || route == AppRoute.TABS || route == AppRoute.HOME) {
      refreshMemory()
    }
  }

  fun navigateBack(): Boolean {
    val stack = _backStack.value
    if (stack.size <= 1) return false
    _backStack.value = stack.dropLast(1)
    return true
  }

  fun goHome() {
    _backStack.value = listOf(AppRoute.HOME)
  }

  // Tabs management
  fun activeTab(): BrowserTab =
    _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: _tabs.value.first()

  fun selectTab(tabId: String, openBrowser: Boolean = true) {
    _activeTabId.value = tabId
    _tabs.update { list ->
      list.map {
        if (it.id == tabId) it.copy(lastAccess = System.currentTimeMillis(), isSuspended = false) else it
      }
    }
    val tab = activeTab()
    if (openBrowser) {
      navigateTo(if (tab.url.isBlank()) AppRoute.HOME else AppRoute.BROWSER)
    }
  }

  fun createTab(url: String = "", container: BrowserContainer = BrowserContainer.PERSONAL, collection: String = "") {
    val resolvedUrl = if (url.isBlank()) "" else prepareUrlForLoad(url)
    val tab = BrowserTab(
      id = UUID.randomUUID().toString(),
      url = resolvedUrl,
      title = if (resolvedUrl.isBlank()) "Beranda" else PrivacyFilterEngine.extractOriginHost(resolvedUrl).ifEmpty { resolvedUrl },
      container = container,
      collectionName = collection,
    )
    _tabs.update { listOf(tab) + it }
    _activeTabId.value = tab.id
    persistTabIfAllowed(tab)
    if (resolvedUrl.isNotBlank()) navigateTo(AppRoute.BROWSER) else navigateTo(AppRoute.HOME)
  }

  fun closeTab(tabId: String) {
    val current = _tabs.value
    val target = current.firstOrNull { it.id == tabId } ?: return
    if (!target.container.isEphemeral) {
      recentlyClosed.addFirst(target)
      while (recentlyClosed.size > 10) recentlyClosed.removeLast()
    }
    viewModelScope.launch { dao.deleteTab(tabId) }
    val remaining = current.filterNot { it.id == tabId }
    if (remaining.isEmpty()) {
      val fresh = BrowserTab()
      _tabs.value = listOf(fresh)
      _activeTabId.value = fresh.id
      goHome()
    } else {
      _tabs.value = remaining
      if (_activeTabId.value == tabId) {
        _activeTabId.value = remaining.first().id
      }
    }
    if (target.container.isEphemeral) {
      showMessage("Tab ${target.container.label} ditutup & data sesi dibersihkan.")
    } else {
      showMessage("Tab ditutup. Ketuk 'Buka lagi' di halaman Tab untuk memulihkan.")
    }
  }

  fun reopenLastClosedTab() {
    val tab = recentlyClosed.removeFirstOrNull() ?: return showMessage("Tidak ada tab tertutup baru-baru ini.")
    val restored = tab.copy(lastAccess = System.currentTimeMillis(), isSuspended = false)
    _tabs.update { listOf(restored) + it }
    _activeTabId.value = restored.id
    persistTabIfAllowed(restored)
    navigateTo(if (restored.url.isBlank()) AppRoute.HOME else AppRoute.BROWSER)
  }

  fun suspendInactiveTabs() {
    val activeId = _activeTabId.value
    var count = 0
    _tabs.update { list ->
      list.map {
        if (it.id != activeId && it.url.isNotBlank() && !it.isSuspended) {
          count++
          it.copy(isSuspended = true)
        } else it
      }
    }
    activeWebView?.clearCache(false)
    refreshMemory()
    showMessage(if (count > 0) "$count tab latar ditidurkan & cache dilepas." else "Tidak ada tab latar aktif yang perlu ditidurkan.")
  }

  fun refreshMemory() {
    _memorySnapshot.value = MemoryMonitor.read(getApplication())
  }

  fun searchEngineTemplate(): String {
    val p = _prefs.value
    if (p.searchEngineId == "custom" && p.customSearchTemplate.contains("{q}")) return p.customSearchTemplate
    return SearchEngineSpec.all.firstOrNull { it.id == p.searchEngineId }?.urlTemplate
      ?: SearchEngineSpec.all.first().urlTemplate
  }

  fun activeDohProvider(): DohProvider {
    val p = _prefs.value
    if (p.dohProviderId == "custom" && p.customDohUrl.startsWith("https://")) {
      return DohProvider("custom", "Custom DoH", p.customDohUrl, "Resolver pilihan pengguna")
    }
    return DohProvider.builtIn.firstOrNull { it.id == p.dohProviderId } ?: DohProvider.builtIn.first()
  }

  fun isFeatureEnabled(id: String): Boolean =
    _prefs.value.features[id] ?: FeatureRegistry.all.firstOrNull { it.id == id }?.defaultEnabled ?: false

  fun prepareUrlForLoad(rawInput: String): String {
    val aliasNav = if (isFeatureEnabled("url_alias") && isFeatureEnabled("url_alias_navigate")) {
      aliases.value.filter { it.enabled }.associate { it.alias.lowercase() to it.host.lowercase() }
    } else emptyMap()
    var url = PrivacyFilterEngine.resolveInput(rawInput, searchEngineTemplate(), aliasNav)
    if (url.isBlank()) return ""
    if (isFeatureEnabled("https_only")) {
      url = PrivacyFilterEngine.upgradeToHttps(url)
    }
    if (isFeatureEnabled("strip_tracking_params")) {
      url = PrivacyFilterEngine.stripTrackingParams(url)
    }
    return url
  }

  fun loadInputInActiveTab(rawInput: String) {
    val url = prepareUrlForLoad(rawInput)
    if (url.isBlank()) return
    val current = activeTab()
    val updated = current.copy(
      url = url,
      title = PrivacyFilterEngine.extractOriginHost(url).ifEmpty { url },
      isLoading = true,
      isSuspended = false,
      isReaderMode = false,
      blockedOnTab = 0,
      lastAccess = System.currentTimeMillis(),
    )
    _tabs.update { list -> list.map { if (it.id == current.id) updated else it } }
    persistTabIfAllowed(updated)
    navigateTo(AppRoute.BROWSER)
  }

  fun updateTabState(
    tabId: String,
    url: String? = null,
    title: String? = null,
    isLoading: Boolean? = null,
    progress: Int? = null,
    canGoBack: Boolean? = null,
    canGoForward: Boolean? = null,
  ) {
    var updatedTab: BrowserTab? = null
    _tabs.update { list ->
      list.map { tab ->
        if (tab.id != tabId) tab
        else tab.copy(
          url = url ?: tab.url,
          title = title?.ifBlank { tab.title } ?: tab.title,
          isLoading = isLoading ?: tab.isLoading,
          progress = progress ?: tab.progress,
          canGoBack = canGoBack ?: tab.canGoBack,
          canGoForward = canGoForward ?: tab.canGoForward,
          lastAccess = System.currentTimeMillis(),
        ).also { updatedTab = it }
      }
    }
    updatedTab?.let { persistTabIfAllowed(it) }
  }

  fun recordVisit(url: String, title: String, container: BrowserContainer) {
    if (container.isEphemeral || isFeatureEnabled("forgetful_browsing")) return
    if (url.isBlank() || url.startsWith("about:") || url.startsWith("data:")) return
    viewModelScope.launch {
      dao.insertHistory(HistoryEntity(url = url, title = title.ifBlank { url }))
    }
  }

  fun incrementBlocked(tabId: String) {
    _tabs.update { list ->
      list.map { if (it.id == tabId) it.copy(blockedOnTab = it.blockedOnTab + 1) else it }
    }
    updatePrefs { it.copy(totalBlockedCount = it.totalBlockedCount + 1) }
  }

  private fun persistTabIfAllowed(tab: BrowserTab) {
    if (tab.container.isEphemeral || isFeatureEnabled("forgetful_browsing")) return
    viewModelScope.launch {
      dao.upsertTab(
        TabEntity(
          id = tab.id,
          url = tab.url,
          title = tab.title,
          containerId = tab.container.id,
          collectionName = tab.collectionName,
          lastAccess = tab.lastAccess,
          isSuspended = tab.isSuspended,
        )
      )
    }
  }

  // WebView controls
  fun triggerReload() { _reloadNonce.update { it + 1 } }
  fun triggerBack() { _backNonce.update { it + 1 } }
  fun triggerForward() { _forwardNonce.update { it + 1 } }
  fun triggerPrintPdf() { _printNonce.update { it + 1 } }
  fun setFindQuery(q: String) { _findQuery.value = q }
  fun sendJsCommand(js: String) { _jsCommand.value = System.nanoTime() to js }

  fun toggleDesktopMode() {
    val tab = activeTab()
    _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(isDesktopMode = !it.isDesktopMode) else it } }
    triggerReload()
  }

  fun toggleReaderMode() {
    val tab = activeTab()
    val next = !tab.isReaderMode
    _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(isReaderMode = next) else it } }
    if (next) {
      sendJsCommand(
        """
        (function(){
          var art = document.querySelector('article') || document.querySelector('main') || document.body;
          var title = document.title || '';
          var text = (art ? art.innerText : '').trim();
          var html = '<html><head><meta name="viewport" content="width=device-width,initial-scale=1">' +
            '<style>body{background:#14181d;color:#e8ecf1;font-family:sans-serif;line-height:1.7;padding:20px;max-width:640px;margin:0 auto;}h1{color:#2dd4bf;font-size:24px;}p{margin:12px 0;font-size:17px;}</style></head><body>' +
            '<h1>' + title.replace(/</g,'&lt;') + '</h1>' +
            text.split(/\n+/).filter(Boolean).map(function(p){return '<p>'+p.replace(/</g,'&lt;')+'</p>';}).join('') +
            '</body></html>';
          document.open(); document.write(html); document.close();
        })();
        """.trimIndent()
      )
      showMessage("Mode Baca aktif.")
    } else {
      triggerReload()
    }
  }

  // Inspector logs (RAM-only)
  fun addNetworkLog(url: String, resourceType: String, blocked: Boolean, reason: String) {
    if (!isFeatureEnabled("inspector_enabled")) return
    if (_prefs.value.networkMode == NetworkMode.TOR) return // Disabled in Tor mode per Design 13.2
    val entry = NetworkLogEntry(logCounter.getAndIncrement(), url, "GET", resourceType, blocked, reason)
    _networkLogs.update { (listOf(entry) + it).take(200) }
  }

  fun addConsoleLog(level: String, message: String, source: String) {
    if (!isFeatureEnabled("inspector_enabled")) return
    val entry = ConsoleLogEntry(logCounter.getAndIncrement(), level, message, source)
    _consoleLogs.update { (listOf(entry) + it).take(150) }
  }

  fun clearInspectorLogs() {
    _networkLogs.value = emptyList()
    _consoleLogs.value = emptyList()
    _lastPageSource.value = ""
    _lastStorageDump.value = ""
    _lastDomDump.value = ""
  }

  fun setPageSource(s: String) { _lastPageSource.value = s }
  fun setStorageDump(s: String) { _lastStorageDump.value = s }
  fun setDomDump(s: String) { _lastDomDump.value = s }

  // Downloads & external intent confirmations
  fun requestDownloadConfirmation(dl: PendingDownload) {
    when (_prefs.value.downloadMode) {
      "BLOKIR" -> {
        viewModelScope.launch {
          dao.insertDownload(DownloadEntity(fileName = dl.fileName, url = dl.url, mimeType = dl.mimeType, sizeBytes = dl.contentLength, localPath = "", status = "DIBLOKIR"))
        }
        showMessage("Unduhan diblokir sesuai pengaturan Anti-Download: ${dl.fileName}")
      }
      "IZINKAN" -> executeDownload(dl)
      else -> _pendingDownload.value = dl
    }
  }

  fun dismissDownload() { _pendingDownload.value = null }

  fun executeDownload(dl: PendingDownload) {
    _pendingDownload.value = null
    viewModelScope.launch(Dispatchers.IO) {
      val dlId = dao.insertDownload(
        DownloadEntity(fileName = dl.fileName, url = dl.url, mimeType = dl.mimeType, sizeBytes = dl.contentLength, localPath = "", status = "MENGUNDUH")
      )
      val client = buildActiveHttpClient().getOrElse { err ->
        dao.updateDownload(
          DownloadEntity(id = dlId, fileName = dl.fileName, url = dl.url, mimeType = dl.mimeType, sizeBytes = dl.contentLength, localPath = "", status = "GAGAL")
        )
        showMessage("Unduhan ditahan: ${err.message}")
        return@launch
      }
      runCatching {
        val req = Request.Builder().url(dl.url).header("User-Agent", "Nollus/1.3").build()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) error("HTTP ${resp.code}")
          val bytes = resp.body?.bytes() ?: ByteArray(0)
          val dir = File(getApplication<Application>().filesDir, "downloads").apply { mkdirs() }
          val safeName = dl.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "file_${System.currentTimeMillis()}" }
          val outFile = File(dir, safeName)
          outFile.writeBytes(bytes)
          val hash = VaultCrypto.digestBytes(bytes, "SHA-256")
          dao.updateDownload(
            DownloadEntity(
              id = dlId,
              fileName = safeName,
              url = dl.url,
              mimeType = dl.mimeType,
              sizeBytes = bytes.size.toLong(),
              localPath = outFile.absolutePath,
              status = "SELESAI",
              sha256 = hash,
            )
          )
          showMessage("Unduhan selesai: $safeName (SHA-256 terhitung)")
        }
      }.onFailure { err ->
        dao.updateDownload(
          DownloadEntity(id = dlId, fileName = dl.fileName, url = dl.url, mimeType = dl.mimeType, sizeBytes = dl.contentLength, localPath = "", status = "GAGAL")
        )
        showMessage("Unduhan gagal: ${err.message}")
      }
    }
  }

  fun requestExternalIntent(intent: PendingExternalIntent) { _pendingExternalIntent.value = intent }
  fun dismissExternalIntent() { _pendingExternalIntent.value = null }

  // Network & Tor
  fun setNetworkMode(mode: NetworkMode) {
    updatePrefs { it.copy(networkMode = mode) }
    if (mode == NetworkMode.TOR) {
      clearInspectorLogs() // Design 13.2: Inspector mati total di mode Tor
    }
    checkNetworkConnection()
  }

  fun checkNetworkConnection() {
    val mode = _prefs.value.networkMode
    if (mode == NetworkMode.DIRECT_DOH) {
      _connectionState.value = ConnectionState.SIAP
      viewModelScope.launch {
        _lastNetworkCheck.value = networkRouter.testRoute(mode, null, "", isFeatureEnabled("kill_switch"))
      }
      return
    }
    _connectionState.value = ConnectionState.MENYAMBUNG
    viewModelScope.launch {
      val activeProxy = proxies.value.firstOrNull { it.isActive }
      val pwd = if (activeProxy != null && activeProxy.sealedSecret.isNotBlank()) {
        VaultCrypto.open(activeProxy.sealedSecret).getOrDefault("")
      } else ""
      val res = networkRouter.testRoute(mode, activeProxy, pwd, isFeatureEnabled("kill_switch"))
      _lastNetworkCheck.value = res
      _connectionState.value = if (res.success) ConnectionState.SIAP else ConnectionState.GAGAL
    }
  }

  fun buildActiveHttpClient(): Result<OkHttpClient> {
    val mode = _prefs.value.networkMode
    val activeProxy = proxies.value.firstOrNull { it.isActive }
    val pwd = if (activeProxy != null && activeProxy.sealedSecret.isNotBlank()) {
      VaultCrypto.open(activeProxy.sealedSecret).getOrDefault("")
    } else ""
    return networkRouter.buildClient(mode, activeProxy, pwd, isFeatureEnabled("kill_switch"))
  }

  fun torNewIdentity() {
    clearInspectorLogs()
    _tabs.update { it.filterNot { tab -> tab.container == BrowserContainer.TOR } }
    activeWebView?.clearCache(true)
    activeWebView?.clearHistory()
    CookieManager.getInstance().removeAllCookies(null)
    WebStorage.getInstance().deleteAllData()
    createTab(container = BrowserContainer.TOR)
    showMessage("Identitas Tor direset: cookie, cache, dan tab Tor dibersihkan.")
  }

  // Prefs, Presets, Features
  fun updatePrefs(transform: (BrowserPrefs) -> BrowserPrefs) {
    val next = transform(_prefs.value)
    _prefs.value = next
    prefsRepo.save(next)
  }

  fun setFeature(id: String, enabled: Boolean) {
    updatePrefs { p -> p.copy(features = p.features + (id to enabled)) }
  }

  fun resetFeature(id: String) {
    val def = FeatureRegistry.all.firstOrNull { it.id == id }?.defaultEnabled ?: return
    setFeature(id, def)
  }

  fun resetAllFeatures() {
    updatePrefs { it.copy(features = FeatureRegistry.defaults(), preset = BrowserPreset.HARIAN) }
    showMessage("Semua fitur dikembalikan ke pengaturan default.")
  }

  fun applyPreset(preset: BrowserPreset) {
    val overrides = FeatureRegistry.presetOverrides(preset)
    val nextMode = when (preset) {
      BrowserPreset.PARANOID -> NetworkMode.TOR
      BrowserPreset.PENELITI -> if (proxies.value.any { it.isActive }) NetworkMode.PROXY else _prefs.value.networkMode
      else -> NetworkMode.DIRECT_DOH
    }
    updatePrefs { it.copy(preset = preset, features = overrides, networkMode = nextMode) }
    checkNetworkConnection()
    showMessage("Preset '${preset.label}' diterapkan.")
  }

  fun setThemeMode(mode: ThemeMode) = updatePrefs { it.copy(themeMode = mode) }
  fun setDynamicColor(enabled: Boolean) = updatePrefs { it.copy(dynamicColor = enabled) }
  fun setToolbarBottom(onBottom: Boolean) = updatePrefs { it.copy(toolbarOnBottom = onBottom) }
  fun setTorSecurityLevel(level: TorSecurityLevel) = updatePrefs { it.copy(torSecurityLevel = level) }
  fun setSearchEngine(id: String, custom: String = "") = updatePrefs { it.copy(searchEngineId = id, customSearchTemplate = custom) }
  fun setDohProvider(id: String, custom: String = "") = updatePrefs { it.copy(dohProviderId = id, customDohUrl = custom) }
  fun setDownloadMode(mode: String) = updatePrefs { it.copy(downloadMode = mode) }

  // App Lock (PIN)
  fun setupPin(pin: String) {
    val salt = VaultCrypto.randomSaltHex()
    val hash = VaultCrypto.hashPin(pin, salt)
    updatePrefs { it.copy(appLockEnabled = true, pinSaltHex = salt, pinHash = hash) }
    showMessage("Kunci PIN aktif.")
  }

  fun disablePin() {
    updatePrefs { it.copy(appLockEnabled = false, pinSaltHex = "", pinHash = "") }
    _isAppLocked.value = false
    showMessage("Kunci PIN dinonaktifkan.")
  }

  fun unlockWithPin(pin: String): Boolean {
    val p = _prefs.value
    val ok = VaultCrypto.verifyPin(pin, p.pinSaltHex, p.pinHash)
    if (ok) _isAppLocked.value = false
    return ok
  }

  fun lockNow() {
    if (_prefs.value.appLockEnabled && _prefs.value.pinHash.isNotEmpty()) {
      _isAppLocked.value = true
    }
  }

  // PANIC BUTTON (K-02): < 2 seconds wipe!
  fun triggerPanic(wipeDatabaseToo: Boolean = false) {
    activeWebView?.stopLoading()
    activeWebView?.clearCache(true)
    activeWebView?.clearFormData()
    activeWebView?.clearHistory()
    CookieManager.getInstance().removeAllCookies(null)
    CookieManager.getInstance().flush()
    WebStorage.getInstance().deleteAllData()
    clearInspectorLogs()
    recentlyClosed.clear()
    val fresh = BrowserTab(title = "Beranda", url = "")
    _tabs.value = listOf(fresh)
    _activeTabId.value = fresh.id
    _backStack.value = listOf(AppRoute.HOME)
    viewModelScope.launch {
      dao.clearTabs()
      dao.clearHistory()
      if (wipeDatabaseToo) {
        dao.clearCredentials()
      }
      refreshMemory()
    }
    showMessage(if (wipeDatabaseToo) "Panic selesai: sesi, riwayat, dan vault dihapus." else "Panic selesai: tab, cookie, cache, dan riwayat dihapus.")
  }

  // DB CRUD helpers
  fun toggleBookmark(url: String, title: String, folder: String = "Umum") {
    if (url.isBlank()) return
    viewModelScope.launch {
      val existing = bookmarks.value.firstOrNull { it.url == url }
      if (existing != null) {
        dao.deleteBookmark(existing)
        showMessage("Bookmark dihapus.")
      } else {
        dao.upsertBookmark(BookmarkEntity(title = title.ifBlank { url }, url = url, folder = folder))
        showMessage("Disimpan ke bookmark ($folder).")
      }
    }
  }

  fun addBookmark(title: String, url: String, folder: String) {
    viewModelScope.launch {
      dao.upsertBookmark(BookmarkEntity(title = title.ifBlank { url }, url = url, folder = folder.ifBlank { "Umum" }))
    }
  }

  fun deleteBookmark(b: BookmarkEntity) { viewModelScope.launch { dao.deleteBookmark(b) } }
  fun deleteHistoryItem(id: Long) { viewModelScope.launch { dao.deleteHistory(id) } }
  fun clearAllHistory() { viewModelScope.launch { dao.clearHistory(); showMessage("Riwayat dibersihkan.") } }
  fun deleteDownload(d: DownloadEntity) {
    viewModelScope.launch {
      if (d.localPath.isNotBlank()) runCatching { File(d.localPath).delete() }
      dao.deleteDownload(d)
    }
  }

  fun upsertSitePolicy(policy: SitePolicyEntity) {
    viewModelScope.launch {
      dao.upsertSitePolicy(policy)
      showMessage("Kebijakan situs '${policy.origin}' disimpan.")
    }
  }

  fun deleteSitePolicy(origin: String) {
    viewModelScope.launch { dao.deleteSitePolicy(origin) }
  }

  suspend fun addAliasValidated(rawHost: String, rawAlias: String): String? {
    val current = aliases.value
    val res = UrlAliasValidator.validate(
      rawHost = rawHost,
      rawAlias = rawAlias,
      existingAliases = current.map { it.alias }.toSet(),
      existingHosts = current.map { it.host }.toSet(),
    )
    return when (res) {
      is UrlAliasValidator.ValidationResult.Invalid -> res.reason
      is UrlAliasValidator.ValidationResult.Valid -> {
        dao.insertAlias(SiteAliasEntity(host = res.normalizedHost, alias = res.normalizedAlias, enabled = true))
        showMessage("Alias '${res.normalizedAlias}' → ${res.normalizedHost} ditambahkan.")
        null
      }
    }
  }

  fun toggleAlias(item: SiteAliasEntity) {
    viewModelScope.launch { dao.updateAlias(item.copy(enabled = !item.enabled)) }
  }

  fun deleteAlias(item: SiteAliasEntity) {
    viewModelScope.launch { dao.deleteAlias(item) }
  }

  fun saveProxy(name: String, type: String, host: String, port: Int, username: String, passwordPlain: String, notes: String) {
    viewModelScope.launch {
      val sealed = if (passwordPlain.isNotBlank()) runCatching { VaultCrypto.seal(passwordPlain) }.getOrDefault("") else ""
      dao.upsertProxy(ProxyProfileEntity(name = name, type = type, host = host, port = port, username = username, sealedSecret = sealed, notes = notes))
      showMessage("Profil proxy '$name' disimpan.")
    }
  }

  fun activateProxy(id: Long) {
    viewModelScope.launch {
      dao.deactivateAllProxies()
      dao.activateProxy(id)
      updatePrefs { it.copy(networkMode = NetworkMode.PROXY) }
      checkNetworkConnection()
    }
  }

  fun deleteProxy(p: ProxyProfileEntity) { viewModelScope.launch { dao.deleteProxy(p) } }

  fun scanLocalTunnels(autoActivateFirst: Boolean = false) {
    if (_isDiscoveringProxy.value) return
    _isDiscoveringProxy.value = true
    _discoveryStatus.value = "Memindai tunnel terenkripsi lokal (Orbot, v2ray, Clash, SSH)..."
    viewModelScope.launch {
      val hits = ProxyDiscovery.detectLocalTunnels()
      _detectedLocalTunnels.value = hits
      if (hits.isEmpty()) {
        _discoveryStatus.value = "Tidak ada tunnel lokal aktif terdeteksi di 127.0.0.1."
      } else {
        _discoveryStatus.value = "Ditemukan ${hits.size} tunnel lokal aktif!"
        if (autoActivateFirst) {
          connectLocalTunnel(hits.first())
        }
      }
      _isDiscoveringProxy.value = false
    }
  }

  fun connectLocalTunnel(hit: LocalTunnelHit) {
    viewModelScope.launch {
      dao.deactivateAllProxies()
      val id = dao.upsertProxy(
        ProxyProfileEntity(
          name = hit.label,
          type = hit.type,
          host = hit.host,
          port = hit.port,
          isActive = true,
          notes = "Terdeteksi otomatis di perangkat (${hit.latencyMs} ms)",
        )
      )
      dao.activateProxy(id)
      updatePrefs { it.copy(networkMode = if (hit.port == 9050) NetworkMode.TOR else NetworkMode.PROXY) }
      checkNetworkConnection()
      showMessage("Terhubung ke tunnel lokal: ${hit.label}")
    }
  }

  fun autoDiscoverPublicProxy() {
    if (_isDiscoveringProxy.value) return
    _isDiscoveringProxy.value = true
    _discoveryStatus.value = "Memeriksa tunnel lokal dulu..."
    viewModelScope.launch {
      val localHits = ProxyDiscovery.detectLocalTunnels()
      _detectedLocalTunnels.value = localHits
      if (localHits.isNotEmpty()) {
        val first = localHits.first()
        _isDiscoveringProxy.value = false
        _discoveryStatus.value = "Tunnel lokal ditemukan (${first.label}) — langsung dipakai!"
        connectLocalTunnel(first)
        return@launch
      }

      val res = ProxyDiscovery.discoverLivePublicProxy { msg ->
        _discoveryStatus.value = msg
      }
      res.onSuccess { found ->
        dao.deactivateAllProxies()
        val id = dao.upsertProxy(
          ProxyProfileEntity(
            name = found.proxy.name,
            type = found.proxy.type,
            host = found.proxy.host,
            port = found.proxy.port,
            isActive = true,
            notes = "${found.proxy.notes} · ${found.latencyMs} ms",
          )
        )
        dao.activateProxy(id)
        updatePrefs { it.copy(networkMode = NetworkMode.PROXY) }
        _connectionState.value = ConnectionState.SIAP
        _lastNetworkCheck.value = NetworkCheckResult(
          success = true,
          exitIp = found.exitIp,
          latencyMs = found.latencyMs,
          routeLabel = found.proxy.name,
          message = "Proxy otomatis aktif & terverifikasi.",
          ispNote = if (found.isTlsProxy) {
            "Koneksi ke proxy (${found.proxy.host}) terenkripsi TLS. Catatan: server pihak ketiga publik."
          } else {
            "Tunnel HTTPS aktif. Catatan: server pihak ketiga publik — hindari login akun sensitif."
          },
        )
        _discoveryStatus.value = "Berhasil! Aktif lewat ${found.proxy.host}:${found.proxy.port} (${found.latencyMs} ms)"
        showMessage("Proxy otomatis aktif (Exit IP: ${found.exitIp})")
      }.onFailure { err ->
        _discoveryStatus.value = err.message ?: "Gagal menemukan proxy publik."
        showMessage(err.message ?: "Gagal menemukan proxy otomatis.")
      }
      _isDiscoveringProxy.value = false
    }
  }

  fun importProxyFromUri(rawUri: String, activateImmediately: Boolean = true): String? {
    val parsed = ProxyDiscovery.parseProxyUri(rawUri).getOrElse {
      return it.message ?: "Format URI proxy tidak valid."
    }
    viewModelScope.launch {
      val sealed = if (parsed.password.isNotBlank()) {
        runCatching { VaultCrypto.seal(parsed.password) }.getOrDefault("")
      } else ""
      if (activateImmediately) dao.deactivateAllProxies()
      val id = dao.upsertProxy(
        ProxyProfileEntity(
          name = parsed.name,
          type = parsed.type,
          host = parsed.host,
          port = parsed.port,
          username = parsed.username,
          sealedSecret = sealed,
          isActive = activateImmediately,
          notes = parsed.notes,
        )
      )
      if (activateImmediately) {
        dao.activateProxy(id)
        updatePrefs { it.copy(networkMode = NetworkMode.PROXY) }
        checkNetworkConnection()
      }
      showMessage("Proxy '${parsed.name}' berhasil diimpor otomatis.")
    }
    return null
  }

  fun saveCredential(origin: String, username: String, passwordPlain: String, notes: String) {
    viewModelScope.launch {
      val sealed = runCatching { VaultCrypto.seal(passwordPlain) }.getOrElse {
        showMessage("Gagal mengenkripsi sandi dengan Android Keystore: ${it.message}")
        return@launch
      }
      dao.upsertCredential(CredentialEntity(origin = origin, username = username, sealedPassword = sealed, notes = notes))
      showMessage("Kredensial dienkripsi & disimpan ke Vault.")
    }
  }

  fun revealPassword(sealed: String): String =
    VaultCrypto.open(sealed).getOrElse { "Gagal membuka enkripsi: ${it.message}" }

  fun deleteCredential(c: CredentialEntity) { viewModelScope.launch { dao.deleteCredential(c) } }

  fun saveCase(name: String, target: String, notes: String, evidenceText: String, existingId: Long = 0) {
    viewModelScope.launch {
      val hash = VaultCrypto.digest("$name|$target|$notes|$evidenceText", "SHA-256")
      dao.upsertCase(CaseEntity(id = existingId, name = name, target = target, notes = notes, evidenceText = evidenceText, evidenceHash = hash, updatedAt = System.currentTimeMillis()))
      showMessage("Kasus OSINT disimpan (hash SHA-256 diperbarui).")
    }
  }

  fun deleteCase(c: CaseEntity) { viewModelScope.launch { dao.deleteCase(c) } }

  fun saveUserScript(name: String, hostPattern: String, kind: String, code: String) {
    viewModelScope.launch {
      dao.upsertUserScript(UserScriptEntity(name = name, hostPattern = hostPattern.ifBlank { "*" }, kind = kind, code = code, enabled = true))
      showMessage("Userscript/CSS '$name' disimpan.")
    }
  }

  fun toggleUserScript(s: UserScriptEntity) { viewModelScope.launch { dao.upsertUserScript(s.copy(enabled = !s.enabled)) } }
  fun deleteUserScript(s: UserScriptEntity) { viewModelScope.launch { dao.deleteUserScript(s) } }

  fun addFilterRule(pattern: String) {
    if (pattern.isBlank()) return
    viewModelScope.launch {
      dao.upsertFilterRule(FilterRuleEntity(pattern = pattern.trim()))
      showMessage("Aturan filter ditambahkan.")
    }
  }
  fun toggleFilterRule(r: FilterRuleEntity) { viewModelScope.launch { dao.upsertFilterRule(r.copy(enabled = !r.enabled)) } }
  fun deleteFilterRule(r: FilterRuleEntity) { viewModelScope.launch { dao.deleteFilterRule(r) } }

  fun addShortcut(title: String, url: String) {
    viewModelScope.launch {
      val normalized = if (url.startsWith("http")) url else "https://$url"
      dao.upsertShortcut(ShortcutEntity(title = title.ifBlank { url }, url = normalized, position = shortcuts.value.size))
    }
  }
  fun deleteShortcut(s: ShortcutEntity) { viewModelScope.launch { dao.deleteShortcut(s) } }

  suspend fun fetchPageTitle(url: String): String = withContext(Dispatchers.IO) {
    PrivacyFilterEngine.extractOriginHost(url)
  }
}
