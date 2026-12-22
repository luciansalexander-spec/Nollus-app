package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.engine.AppRoute
import com.example.core.network.NetworkMode
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PListItem
import com.example.feature.aliases.AliasesScreen
import com.example.feature.browser.BrowserScreen
import com.example.feature.data.DataScreen
import com.example.feature.extensions.ExtensionsScreen
import com.example.feature.features.FeaturesScreen
import com.example.feature.home.HomeScreen
import com.example.feature.inspector.InspectorScreen
import com.example.feature.network.NetworkScreen
import com.example.feature.osint.OsintScreen
import com.example.feature.sectools.SecToolsScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.tabs.TabsScreen
import com.example.feature.tor.TorScreen
import com.example.feature.vault.VaultScreen
import com.example.ui.theme.PerisaiTheme
import com.example.ui.theme.PerisaiTokens

class MainActivity : ComponentActivity() {
  private val vm: PerisaiViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleIncomingIntent(intent)

    setContent {
      val prefs by vm.prefs.collectAsStateWithLifecycle()
      val tabs by vm.tabs.collectAsStateWithLifecycle()
      val activeTabId by vm.activeTabId.collectAsStateWithLifecycle()
      val activeTab = tabs.firstOrNull { it.id == activeTabId }

      // K-07: Block screenshots on Private/Tor tabs when enabled
      val shouldSecureWindow = (prefs.features["block_screenshot_private"] != false) &&
        (activeTab?.container?.isEphemeral == true || prefs.networkMode == NetworkMode.TOR)
      LaunchedEffect(shouldSecureWindow) {
        if (shouldSecureWindow) {
          window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        } else {
          window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
      }

      PerisaiTheme(
        themeMode = prefs.themeMode,
        dynamicColor = prefs.dynamicColor,
        torMode = prefs.networkMode == NetworkMode.TOR,
      ) {
        PerisaiAppShell(vm = vm)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleIncomingIntent(intent)
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (level >= TRIM_MEMORY_UI_HIDDEN) {
      vm.refreshMemory()
    }
  }

  private fun handleIncomingIntent(intent: Intent?) {
    if (intent?.action == Intent.ACTION_VIEW) {
      val data = intent.dataString
      if (!data.isNullOrBlank() && (data.startsWith("http://") || data.startsWith("https://"))) {
        vm.createTab(url = data)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PerisaiAppShell(vm: PerisaiViewModel) {
  val context = LocalContext.current
  val currentRoute by vm.currentRoute.collectAsStateWithLifecycle()
  val isLocked by vm.isAppLocked.collectAsStateWithLifecycle()
  val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()
  val pendingDownload by vm.pendingDownload.collectAsStateWithLifecycle()
  val pendingExternal by vm.pendingExternalIntent.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  var showCommandMenu by remember { mutableStateOf(false) }
  var showPanicDialog by remember { mutableStateOf(false) }

  LaunchedEffect(statusMessage) {
    statusMessage?.let {
      snackbarHostState.showSnackbar(it)
      vm.consumeMessage()
    }
  }

  BackHandler(enabled = currentRoute != AppRoute.HOME) {
    vm.navigateBack()
  }

  if (isLocked) {
    PinLockOverlay(onUnlock = { vm.unlockWithPin(it) })
    return
  }

  val primaryNavItems = listOf(
    Triple(AppRoute.HOME, "Beranda", Icons.Outlined.Home),
    Triple(AppRoute.TABS, "Tab", Icons.Outlined.Tab),
    Triple(AppRoute.NETWORK, "Jaringan", Icons.Outlined.Dns),
    Triple(AppRoute.OSINT, "OSINT", Icons.Outlined.Radar),
    Triple(AppRoute.SETTINGS, "Setelan", Icons.Outlined.Settings),
  )

  val showMainChrome = currentRoute != AppRoute.BROWSER
  val showSubTopBar = currentRoute != AppRoute.HOME && currentRoute != AppRoute.BROWSER &&
    currentRoute != AppRoute.TABS && currentRoute != AppRoute.NETWORK &&
    currentRoute != AppRoute.OSINT && currentRoute != AppRoute.SETTINGS

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(PerisaiTokens.colors.bg)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    val isExpanded = maxWidth >= 600.dp

    Scaffold(
      containerColor = PerisaiTokens.colors.bg,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      bottomBar = {
        if (!isExpanded && showMainChrome) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            primaryNavItems.forEach { (route, label, icon) ->
              NavigationBarItem(
                selected = currentRoute == route,
                onClick = { vm.navigateTo(route) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, maxLines = 1) },
                modifier = Modifier.testTag("nav_${route.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (isExpanded && showMainChrome) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            Spacer(Modifier.height(8.dp))
            primaryNavItems.forEach { (route, label, icon) ->
              NavigationRailItem(
                selected = currentRoute == route,
                onClick = { vm.navigateTo(route) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label) },
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
          if (showSubTopBar) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 4.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(onClick = { vm.navigateBack() }) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
              }
              Text(currentRoute.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
          }

          Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
          ) {
            val contentModifier = if (currentRoute == AppRoute.BROWSER) {
              Modifier.fillMaxSize()
            } else {
              Modifier.fillMaxSize().widthIn(max = 840.dp)
            }

            when (currentRoute) {
              AppRoute.HOME -> HomeScreen(
                vm = vm,
                onOpenMenu = { showCommandMenu = true },
                onRequestPanic = { showPanicDialog = true },
                modifier = contentModifier,
              )
              AppRoute.BROWSER -> BrowserScreen(
                vm = vm,
                onOpenMenu = { showCommandMenu = true },
                modifier = contentModifier,
              )
              AppRoute.TABS -> TabsScreen(vm = vm, modifier = contentModifier)
              AppRoute.NETWORK -> NetworkScreen(vm = vm, modifier = contentModifier)
              AppRoute.TOR -> TorScreen(vm = vm, modifier = contentModifier)
              AppRoute.OSINT, AppRoute.TOOLS -> OsintScreen(vm = vm, modifier = contentModifier)
              AppRoute.SECTOOLS -> SecToolsScreen(vm = vm, modifier = contentModifier)
              AppRoute.INSPECTOR -> InspectorScreen(vm = vm, modifier = contentModifier)
              AppRoute.VAULT -> VaultScreen(vm = vm, modifier = contentModifier)
              AppRoute.DATA -> DataScreen(vm = vm, modifier = contentModifier)
              AppRoute.FEATURES -> FeaturesScreen(vm = vm, modifier = contentModifier)
              AppRoute.ALIASES -> AliasesScreen(vm = vm, modifier = contentModifier)
              AppRoute.EXTENSIONS -> ExtensionsScreen(vm = vm, modifier = contentModifier)
              AppRoute.SETTINGS -> SettingsScreen(
                vm = vm,
                onRequestPanic = { showPanicDialog = true },
                modifier = contentModifier,
              )
            }
          }
        }
      }
    }
  }

  // Command Palette / Full Menu Sheet (P-04)
  if (showCommandMenu) {
    ModalBottomSheet(onDismissRequest = { showCommandMenu = false }) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text("Command Palette · Nollus", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        val items = listOf(
          Triple(AppRoute.HOME, "Beranda", Icons.Outlined.Home),
          Triple(AppRoute.TABS, "Tab & Container", Icons.Outlined.Tab),
          Triple(AppRoute.NETWORK, "Jaringan & Proxy", Icons.Outlined.Dns),
          Triple(AppRoute.TOR, "Mode Tor (Beta)", Icons.Outlined.Security),
          Triple(AppRoute.OSINT, "Toolkit OSINT Pasif", Icons.Outlined.Radar),
          Triple(AppRoute.SECTOOLS, "Alat Keamanan Siber", Icons.Outlined.BugReport),
          Triple(AppRoute.INSPECTOR, "DevTools / Inspector", Icons.Outlined.Code),
          Triple(AppRoute.VAULT, "Vault Kata Sandi", Icons.Outlined.VpnKey),
          Triple(AppRoute.DATA, "Bookmark, Riwayat & Unduhan", Icons.Outlined.BookmarkBorder),
          Triple(AppRoute.ALIASES, "Alias URL Visual", Icons.Outlined.Link),
          Triple(AppRoute.EXTENSIONS, "Ekstensi, Filter & Userscript", Icons.Outlined.Extension),
          Triple(AppRoute.FEATURES, "Semua Fitur (Registry Toggle)", Icons.Outlined.Tune),
          Triple(AppRoute.SETTINGS, "Pengaturan & Kustomisasi", Icons.Outlined.Settings),
        )
        items.forEach { (route, label, icon) ->
          PListItem(
            title = label,
            icon = icon,
            iconTint = if (route == AppRoute.TOR) PerisaiTokens.colors.tor else MaterialTheme.colorScheme.primary,
            onClick = { showCommandMenu = false; vm.navigateTo(route) },
          )
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
        PListItem(
          title = "Panic: Hapus sesi & cache sekarang",
          icon = Icons.Outlined.DeleteForever,
          iconTint = PerisaiTokens.colors.danger,
          onClick = { showCommandMenu = false; showPanicDialog = true },
        )
        Spacer(Modifier.height(16.dp))
      }
    }
  }

  // Global Download Interception Confirmation (Q-05)
  pendingDownload?.let { dl ->
    AlertDialog(
      onDismissRequest = { vm.dismissDownload() },
      title = { Text("Konfirmasi unduhan") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("File: ${dl.fileName}", fontWeight = FontWeight.SemiBold)
          Text("Asal: ${dl.originHost.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
          Text("Tipe: ${dl.mimeType}", style = MaterialTheme.typography.bodySmall)
          Text(
            "Ukuran: ${if (dl.contentLength > 0) "${dl.contentLength / 1024} KB" else "Tidak diketahui"}",
            style = MaterialTheme.typography.bodySmall,
          )
          Text("Unduhan akan melewati rute jaringan aktif dan dihitung hash SHA-256.", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
        }
      },
      confirmButton = { TextButton(onClick = { vm.executeDownload(dl) }) { Text("Unduh") } },
      dismissButton = { TextButton(onClick = { vm.dismissDownload() }) { Text("Blokir / Batal") } },
    )
  }

  // External App Intent Confirmation (Q-07 & Tor rule)
  pendingExternal?.let { ext ->
    AlertDialog(
      onDismissRequest = { vm.dismissExternalIntent() },
      title = { Text("Buka aplikasi eksternal?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Situs '${ext.originHost}' mencoba membuka tautan di luar Nollus:")
          Text(ext.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
          Text("Aplikasi eksternal mungkin tidak melewati Proxy/Tor.", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.warning)
        }
      },
      confirmButton = {
        TextButton(onClick = {
          runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ext.url))) }
            .onFailure { vm.showMessage("Tidak ada aplikasi untuk menangani tautan ini.") }
          vm.dismissExternalIntent()
        }) { Text("Izinkan") }
      },
      dismissButton = { TextButton(onClick = { vm.dismissExternalIntent() }) { Text("Tahan") } },
    )
  }

  // Panic Wipe Confirmation (K-02)
  if (showPanicDialog) {
    var wipeVaultToo by remember { mutableStateOf(false) }
    AlertDialog(
      onDismissRequest = { showPanicDialog = false },
      title = { Text("Panic: hapus sesi sekarang?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Semua tab, cookie, cache, log DevTools, dan riwayat akan dihapus dalam sekejap.")
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = wipeVaultToo, onCheckedChange = { wipeVaultToo = it })
            Text("Hapus juga isi Vault kata sandi", style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        PButton("Hapus sekarang", variant = PButtonVariant.DANGER, onClick = {
          showPanicDialog = false
          vm.triggerPanic(wipeVaultToo)
        })
      },
      dismissButton = { TextButton(onClick = { showPanicDialog = false }) { Text("Batal") } },
    )
  }
}

@Composable
private fun PinLockOverlay(onUnlock: (String) -> Boolean) {
  var pin by remember { mutableStateOf("") }
  var error by remember { mutableStateOf(false) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(PerisaiTokens.colors.bg)
      .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.padding(24.dp).widthIn(max = 360.dp),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text("Nollus Terkunci", style = MaterialTheme.typography.titleLarge)
        Text("Masukkan PIN untuk membuka browser.", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
        OutlinedTextField(
          value = pin,
          onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8); error = false },
          label = { Text("PIN") },
          singleLine = true,
          isError = error,
          supportingText = { if (error) Text("PIN salah.", color = PerisaiTokens.colors.danger) },
          visualTransformation = PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth(),
        )
        PButton(
          text = "Buka kunci",
          icon = Icons.Outlined.Lock,
          onClick = {
            if (!onUnlock(pin)) {
              error = true
              pin = ""
            }
          },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}
