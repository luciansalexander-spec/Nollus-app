package com.example.core.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Message
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.PerisaiViewModel
import com.example.core.data.BrowserPrefs
import com.example.core.data.FilterRuleEntity
import com.example.core.data.SitePolicyEntity
import com.example.core.data.TorSecurityLevel
import com.example.core.data.UserScriptEntity
import com.example.core.network.ConnectionState
import com.example.core.network.NetworkMode
import com.example.core.privacy.PrivacyFilterEngine
import java.io.ByteArrayInputStream

/**
 * Real Android WebView engine wrapper enforcing Perisai shields, cookie policy, JS userscripts,
 * dark mode web CSS, cookie banner hiding, DevTools logging, popup/download interception, and fail-closed state.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserWebViewHost(
  tab: BrowserTab,
  vm: PerisaiViewModel,
  prefs: BrowserPrefs,
  connectionState: ConnectionState,
  sitePolicies: List<SitePolicyEntity>,
  filterRules: List<FilterRuleEntity>,
  userScripts: List<UserScriptEntity>,
  reloadNonce: Int,
  backNonce: Int,
  forwardNonce: Int,
  printNonce: Int,
  findQuery: String,
  jsCommand: Pair<Long, String>?,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val originHost = remember(tab.url) { PrivacyFilterEngine.extractOriginHost(tab.url) }
  val policy = remember(originHost, sitePolicies) { sitePolicies.firstOrNull { it.origin == originHost } }
  val customRuleStrings = remember(filterRules) { filterRules.filter { it.enabled }.map { it.pattern } }

  val shouldBlockAllNetwork = (prefs.networkMode == NetworkMode.PROXY || prefs.networkMode == NetworkMode.TOR) &&
    (prefs.features["kill_switch"] != false) &&
    connectionState != ConnectionState.SIAP

  val effectiveShieldOff = policy?.shieldLevel == "MATI"
  val effectiveStrict = policy?.shieldLevel == "KETAT"
  val effectiveAdblock = !effectiveShieldOff && (prefs.features["adblock"] != false)
  val effectiveJsEnabled = when {
    prefs.networkMode == NetworkMode.TOR && prefs.torSecurityLevel == TorSecurityLevel.SAFEST -> false
    policy?.blockJs == true -> false
    else -> true
  }
  val effectiveDarkWeb = (policy?.forceDark == true) || (prefs.features["dark_mode_web"] == true)
  val effectiveBlock3p = policy?.blockThirdPartyCookies ?: (prefs.features["block_3p_cookies"] != false)

  var lastLoadedUrl by remember(tab.id) { mutableStateOf("") }
  var webViewRef by remember(tab.id) { mutableStateOf<WebView?>(null) }

  LaunchedEffect(reloadNonce) {
    if (reloadNonce > 0) webViewRef?.reload()
  }
  LaunchedEffect(backNonce) {
    if (backNonce > 0 && webViewRef?.canGoBack() == true) webViewRef?.goBack()
  }
  LaunchedEffect(forwardNonce) {
    if (forwardNonce > 0 && webViewRef?.canGoForward() == true) webViewRef?.goForward()
  }
  LaunchedEffect(findQuery) {
    webViewRef?.let { wv ->
      if (findQuery.isBlank()) wv.clearMatches() else wv.findAllAsync(findQuery)
    }
  }
  LaunchedEffect(printNonce) {
    if (printNonce > 0) {
      webViewRef?.let { wv ->
        val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = wv.createPrintDocumentAdapter(tab.title.ifBlank { "Nollus_Halaman" })
        pm.print("Nollus - ${tab.title}", adapter, PrintAttributes.Builder().build())
      }
    }
  }
  LaunchedEffect(jsCommand?.first) {
    val cmd = jsCommand?.second ?: return@LaunchedEffect
    webViewRef?.evaluateJavascript(cmd) { result ->
      val clean = result?.removeSurrounding("\"")
        ?.replace("\\n", "\n")
        ?.replace("\\\"", "\"")
        ?.replace("\\u003C", "<")
        ?.replace("\\u003E", ">")
        .orEmpty()
      when {
        cmd.contains("document.documentElement.outerHTML") -> vm.setPageSource(clean)
        cmd.contains("localStorage") && cmd.contains("__PERISAI_STORAGE__") -> vm.setStorageDump(clean)
        cmd.contains("__PERISAI_DOM__") -> vm.setDomDump(clean)
        else -> if (clean.isNotBlank() && clean != "null") vm.addConsoleLog("RESULT", clean, "eval")
      }
    }
  }

  DisposableEffect(tab.id) {
    onDispose {
      if (vm.activeWebView === webViewRef) vm.activeWebView = null
      webViewRef?.stopLoading()
      webViewRef?.destroy()
      webViewRef = null
    }
  }

  AndroidView(
    modifier = modifier,
    factory = { ctx ->
      WebView(ctx).apply {
        webViewRef = this
        vm.activeWebView = this

        settings.apply {
          javaScriptEnabled = effectiveJsEnabled
          domStorageEnabled = !tab.container.isEphemeral && !(prefs.features["forgetful_browsing"] == true)
          databaseEnabled = !tab.container.isEphemeral
          cacheMode = if (tab.container.isEphemeral || prefs.features["forgetful_browsing"] == true) {
            WebSettings.LOAD_NO_CACHE
          } else {
            WebSettings.LOAD_DEFAULT
          }
          setSupportMultipleWindows(true)
          javaScriptCanOpenWindowsAutomatically = false
          mediaPlaybackRequiresUserGesture = (prefs.features["block_autoplay"] != false) ||
            (prefs.networkMode == NetworkMode.TOR && prefs.torSecurityLevel != TorSecurityLevel.STANDARD)
          builtInZoomControls = true
          displayZoomControls = false
          loadWithOverviewMode = true
          useWideViewPort = true
          mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
          setGeolocationEnabled(false)
          allowFileAccess = false
          allowContentAccess = false
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, !effectiveBlock3p)

        setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
          val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
          vm.requestDownloadConfirmation(
            PendingDownload(
              url = url,
              fileName = fileName,
              mimeType = mimeType ?: "application/octet-stream",
              contentLength = contentLength,
              originHost = PrivacyFilterEngine.extractOriginHost(this.url.orEmpty()),
            )
          )
        }

        webViewClient = object : WebViewClient() {
          override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
            val reqUrl = request?.url?.toString() ?: return null
            val resType = if (request.isForMainFrame) "document" else guessResourceType(reqUrl)

            if (shouldBlockAllNetwork) {
              vm.addNetworkLog(reqUrl, resType, true, "Kill switch (fail-closed)")
              return emptyBlockedResponse()
            }
            if (effectiveAdblock && !request.isForMainFrame &&
              PrivacyFilterEngine.shouldBlock(reqUrl, customRuleStrings, effectiveStrict)
            ) {
              vm.incrementBlocked(tab.id)
              vm.addNetworkLog(reqUrl, resType, true, "Perisai Anti-Iklan")
              return emptyBlockedResponse()
            }
            vm.addNetworkLog(reqUrl, resType, false, "OK")
            return super.shouldInterceptRequest(view, request)
          }

          override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val targetUrl = request?.url?.toString() ?: return false
            if (PrivacyFilterEngine.isExternalAppScheme(targetUrl)) {
              if (prefs.features["block_external_apps"] != false || prefs.networkMode == NetworkMode.TOR) {
                if (policy?.allowExternalApps != true) {
                  vm.requestExternalIntent(
                    PendingExternalIntent(targetUrl, PrivacyFilterEngine.extractOriginHost(view?.url.orEmpty()))
                  )
                  return true
                }
              }
            }
            if (prefs.features["https_only"] != false && targetUrl.startsWith("http://", true)) {
              val upgraded = PrivacyFilterEngine.upgradeToHttps(targetUrl)
              if (upgraded != targetUrl) {
                view?.loadUrl(upgraded)
                return true
              }
            }
            if (prefs.features["strip_tracking_params"] != false) {
              val stripped = PrivacyFilterEngine.stripTrackingParams(targetUrl)
              if (stripped != targetUrl) {
                view?.loadUrl(stripped)
                return true
              }
            }
            return false
          }

          override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            val u = url.orEmpty()
            vm.updateTabState(tab.id, url = u, isLoading = true, canGoBack = view?.canGoBack(), canGoForward = view?.canGoForward())
            if (prefs.features["phishing_warning"] != false) {
              PrivacyFilterEngine.checkPhishingWarning(u)?.let { warn ->
                vm.showMessage("Peringatan Phishing: $warn")
              }
            }
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            val u = url.orEmpty()
            val t = view?.title.orEmpty()
            vm.updateTabState(tab.id, url = u, title = t, isLoading = false, progress = 100, canGoBack = view?.canGoBack(), canGoForward = view?.canGoForward())
            vm.recordVisit(u, t, tab.container)
            view?.let { injectScriptsAndCss(it, u, prefs, effectiveDarkWeb, userScripts) }
          }
        }

        webChromeClient = object : WebChromeClient() {
          override fun onProgressChanged(view: WebView?, newProgress: Int) {
            vm.updateTabState(tab.id, progress = newProgress, isLoading = newProgress < 100)
          }

          override fun onReceivedTitle(view: WebView?, title: String?) {
            if (!title.isNullOrBlank()) vm.updateTabState(tab.id, title = title)
          }

          override fun onConsoleMessage(cm: ConsoleMessage?): Boolean {
            if (cm != null) {
              vm.addConsoleLog(cm.messageLevel().name, cm.message(), "${cm.sourceId()}:${cm.lineNumber()}")
            }
            return true
          }

          override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
            if (prefs.features["anti_popup"] != false && !isUserGesture) {
              vm.showMessage("Popup otomatis ditahan oleh Anti-Klik Iklan.")
              return false
            }
            return super.onCreateWindow(view, isDialog, isUserGesture, resultMsg)
          }

          override fun onPermissionRequest(request: PermissionRequest?) {
            // Default Deny/Ask (K-05)
            request?.deny()
            vm.showMessage("Permintaan izin situs (kamera/mikrofon) ditolak secara default.")
          }

          override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
            callback?.invoke(origin, false, false)
            vm.showMessage("Permintaan lokasi dari $origin ditolak.")
          }
        }
      }
    },
    update = { wv ->
      vm.activeWebView = wv
      wv.settings.javaScriptEnabled = effectiveJsEnabled
      wv.settings.textZoom = policy?.textZoomPercent ?: 100
      wv.settings.userAgentString = if (tab.isDesktopMode) {
        "Mozilla/5.0 (X11; Linux x86_64; rv:128.0) Gecko/20100101 Firefox/128.0"
      } else {
        null
      }
      CookieManager.getInstance().setAcceptThirdPartyCookies(wv, !effectiveBlock3p)

      if (shouldBlockAllNetwork) {
        val html = buildFailClosedHtml(prefs.networkMode.label)
        if (lastLoadedUrl != "__BLOCKED__") {
          lastLoadedUrl = "__BLOCKED__"
          wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        }
      } else if (tab.url.isNotBlank() && tab.url != lastLoadedUrl) {
        lastLoadedUrl = tab.url
        wv.loadUrl(tab.url)
      }
    },
  )
}

private fun emptyBlockedResponse(): WebResourceResponse =
  WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))

private fun guessResourceType(url: String): String {
  val l = url.lowercase().substringBefore("?")
  return when {
    l.endsWith(".js") -> "script"
    l.endsWith(".css") -> "stylesheet"
    l.endsWith(".png") || l.endsWith(".jpg") || l.endsWith(".jpeg") || l.endsWith(".webp") || l.endsWith(".svg") || l.endsWith(".gif") -> "image"
    l.endsWith(".woff2") || l.endsWith(".woff") || l.endsWith(".ttf") -> "font"
    l.contains("json") || l.contains("/api/") -> "fetch"
    else -> "other"
  }
}

private fun injectScriptsAndCss(
  webView: WebView,
  url: String,
  prefs: BrowserPrefs,
  darkWeb: Boolean,
  userScripts: List<UserScriptEntity>,
) {
  val host = PrivacyFilterEngine.extractOriginHost(url)
  val cssBlocks = mutableListOf<String>()

  if (prefs.features["block_cookie_banners"] != false) {
    cssBlocks += """
      [id*="cookie-banner"],[class*="cookie-banner"],[id*="onetrust"],[class*="cc-window"],[class*="gdpr-banner"],[id*="cmpbox"],.qc-cmp2-container { display: none !important; visibility: hidden !important; }
    """.trimIndent()
  }
  if (darkWeb) {
    cssBlocks += """
      html { filter: invert(0.92) hue-rotate(180deg) !important; background: #0f1216 !important; }
      img, video, picture, canvas, svg { filter: invert(1) hue-rotate(180deg) !important; }
    """.trimIndent()
  }
  if (prefs.features["userscripts_enabled"] == true) {
    userScripts.filter { it.enabled && it.kind == "CSS" && (it.hostPattern == "*" || host.endsWith(it.hostPattern.lowercase())) }
      .forEach { cssBlocks += it.code }
  }
  if (cssBlocks.isNotEmpty()) {
    val css = cssBlocks.joinToString("\n").replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ")
    webView.evaluateJavascript(
      "(function(){var s=document.createElement('style');s.innerHTML='$css';document.head&&document.head.appendChild(s);})();",
      null,
    )
  }
  if (prefs.features["fingerprint_protect"] != false) {
    webView.evaluateJavascript(
      """
      (function(){
        try {
          Object.defineProperty(navigator, 'hardwareConcurrency', {get:()=>4});
          Object.defineProperty(navigator, 'deviceMemory', {get:()=>4});
        } catch(e){}
      })();
      """.trimIndent(),
      null,
    )
  }
  if (prefs.features["userscripts_enabled"] == true) {
    userScripts.filter { it.enabled && it.kind == "JS" && (it.hostPattern == "*" || host.endsWith(it.hostPattern.lowercase())) }
      .forEach { webView.evaluateJavascript(it.code, null) }
  }
}

private fun buildFailClosedHtml(modeLabel: String): String = """
  <!doctype html>
  <html lang="id"><head><meta name="viewport" content="width=device-width,initial-scale=1">
  <style>
    body{margin:0;padding:32px 20px;background:#0F1216;color:#E8ECF1;font-family:sans-serif;display:flex;align-items:center;justify-content:center;min-height:80vh;}
    .card{max-width:440px;background:#1A1F26;border:1px solid #F87171;border-left:5px solid #F87171;border-radius:16px;padding:24px;}
    h1{margin:0 0 10px;font-size:20px;color:#F87171;}
    p{color:#9AA5B1;font-size:14px;line-height:1.6;}
    .badge{display:inline-block;padding:4px 10px;border-radius:8px;background:rgba(248,113,113,0.15);color:#F87171;font-size:12px;margin-bottom:12px;}
  </style></head>
  <body><div class="card">
    <div class="badge">KILL SWITCH AKTIF · FAIL-CLOSED</div>
    <h1>Koneksi ditahan</h1>
    <p>Rute <b>$modeLabel</b> belum siap atau terputus. Sesuai prinsip fail-closed Perisai Browser, tidak ada satu paket pun dikirim langsung tanpa perlindungan.</p>
    <p>Buka tab <b>Jaringan</b> untuk menghubungkan ulang, memeriksa Orbot/proxy, atau beralih ke Langsung + DoH.</p>
  </div></body></html>
""".trimIndent()
