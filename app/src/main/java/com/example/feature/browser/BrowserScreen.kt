package com.example.feature.browser

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.core.data.SitePolicyEntity
import com.example.core.engine.AppRoute
import com.example.core.engine.BrowserWebViewHost
import com.example.core.privacy.PrivacyFilterEngine
import com.example.core.privacy.UrlAliasValidator
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PInfoBox
import com.example.core.ui.PListItem
import com.example.ui.theme.PerisaiTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
  vm: PerisaiViewModel,
  onOpenMenu: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val tabs by vm.tabs.collectAsStateWithLifecycle()
  val activeTabId by vm.activeTabId.collectAsStateWithLifecycle()
  val prefs by vm.prefs.collectAsStateWithLifecycle()
  val connectionState by vm.connectionState.collectAsStateWithLifecycle()
  val sitePolicies by vm.sitePolicies.collectAsStateWithLifecycle()
  val aliases by vm.aliases.collectAsStateWithLifecycle()
  val filterRules by vm.filterRules.collectAsStateWithLifecycle()
  val userScripts by vm.userScripts.collectAsStateWithLifecycle()
  val bookmarks by vm.bookmarks.collectAsStateWithLifecycle()
  val reloadNonce by vm.reloadNonce.collectAsStateWithLifecycle()
  val backNonce by vm.backNonce.collectAsStateWithLifecycle()
  val forwardNonce by vm.forwardNonce.collectAsStateWithLifecycle()
  val printNonce by vm.printNonce.collectAsStateWithLifecycle()
  val findQuery by vm.findQuery.collectAsStateWithLifecycle()
  val jsCommand by vm.jsCommand.collectAsStateWithLifecycle()

  val tab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
  val originHost = remember(tab.url) { PrivacyFilterEngine.extractOriginHost(tab.url) }
  val activePolicy = remember(originHost, sitePolicies) { sitePolicies.firstOrNull { it.origin == originHost } }
  val isBookmarked = remember(tab.url, bookmarks) { bookmarks.any { it.url == tab.url } }

  var showShieldSheet by remember { mutableStateOf(false) }
  var showBrowserMenu by remember { mutableStateOf(false) }
  var showAddressEdit by remember { mutableStateOf(false) }
  var showFindBar by remember { mutableStateOf(false) }
  var showRealUrlTemporarily by remember(tab.url) { mutableStateOf(false) }
  var editUrlText by remember(tab.url) { mutableStateOf(tab.url) }

  val aliasMap = remember(aliases, prefs.features) {
    if (prefs.features["url_alias"] == true) {
      aliases.filter { it.enabled }.associate { it.host.lowercase() to it.alias }
    } else emptyMap()
  }
  val (displayHost, isAliased) = remember(tab.url, aliasMap, showRealUrlTemporarily) {
    if (showRealUrlTemporarily) {
      PrivacyFilterEngine.extractOriginHost(tab.url).ifBlank { tab.url } to false
    } else {
      UrlAliasValidator.formatDisplayUrl(tab.url, aliasMap)
    }
  }

  val toolbarBlock: @Composable () -> Unit = {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
        // Address Bar (height 48dp per Design Doc 10.6)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(PerisaiTokens.colors.surface2)
            .padding(horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = { showShieldSheet = true },
            modifier = Modifier.testTag("address_shield_button"),
          ) {
            val shieldTint = if (activePolicy?.shieldLevel == "MATI") PerisaiTokens.colors.warning else MaterialTheme.colorScheme.primary
            Icon(Icons.Outlined.Shield, contentDescription = "Panel Perisai", tint = shieldTint)
          }

          Row(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .clickable {
                if (isAliased && !showRealUrlTemporarily) {
                  showRealUrlTemporarily = true
                } else {
                  editUrlText = tab.url
                  showAddressEdit = true
                }
              }
              .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (isAliased) {
              Icon(
                Icons.Outlined.Edit,
                contentDescription = "Alias URL aktif, ketuk untuk melihat domain asli",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
              )
            }
            Text(
              text = displayHost.ifBlank { "Cari atau masukkan URL" },
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.StartEllipsis, // Anti-phishing: NEVER clip right side of domain!
              modifier = Modifier.weight(1f, fill = false),
            )
            if (tab.blockedOnTab > 0) {
              PBadge(text = "${tab.blockedOnTab}", color = MaterialTheme.colorScheme.primary)
            }
          }

          IconButton(
            onClick = { vm.triggerReload() },
            modifier = Modifier.testTag("address_reload_button"),
          ) {
            Icon(Icons.Outlined.Refresh, contentDescription = "Muat ulang")
          }
        }

        // Action Toolbar Row
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceAround,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = { vm.triggerBack() }, enabled = tab.canGoBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
          }
          IconButton(onClick = { vm.triggerForward() }, enabled = tab.canGoForward) {
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Maju")
          }
          IconButton(onClick = { vm.goHome() }) {
            Icon(Icons.Outlined.Home, contentDescription = "Beranda")
          }
          IconButton(
            onClick = { vm.createTab(container = tab.container) },
            modifier = Modifier.testTag("browser_new_tab_button"),
          ) {
            Icon(Icons.Outlined.Add, contentDescription = "Tab baru")
          }
          IconButton(
            onClick = { vm.navigateTo(AppRoute.TABS) },
            modifier = Modifier.testTag("browser_tabs_button"),
          ) {
            Box(
              modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(tab.container.color.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = tabs.size.coerceAtMost(99).toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = tab.container.color,
              )
            }
          }
          IconButton(
            onClick = { showBrowserMenu = true },
            modifier = Modifier.testTag("browser_more_button"),
          ) {
            Icon(Icons.Outlined.MoreVert, contentDescription = "Menu browser")
          }
        }
      }
    }
  }

  Column(modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg)) {
    if (!prefs.toolbarOnBottom) {
      toolbarBlock()
    }

    AnimatedVisibility(visible = tab.isLoading) {
      LinearProgressIndicator(
        progress = { (tab.progress / 100f).coerceIn(0.05f, 1f) },
        modifier = Modifier.fillMaxWidth().height(3.dp),
      )
    }

    AnimatedVisibility(visible = showFindBar) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surface)
          .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = findQuery,
          onValueChange = { vm.setFindQuery(it) },
          placeholder = { Text("Cari di halaman...") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = {
          vm.setFindQuery("")
          showFindBar = false
        }) {
          Icon(Icons.Outlined.Close, contentDescription = "Tutup pencarian")
        }
      }
    }

    if (showRealUrlTemporarily && isAliased.not() && aliasMap.containsKey(originHost)) {
      PInfoBox(
        text = "Menampilkan URL asli: ${tab.url}",
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      )
    }

    // Real WebView
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      BrowserWebViewHost(
        tab = tab,
        vm = vm,
        prefs = prefs,
        connectionState = connectionState,
        sitePolicies = sitePolicies,
        filterRules = filterRules,
        userScripts = userScripts,
        reloadNonce = reloadNonce,
        backNonce = backNonce,
        forwardNonce = forwardNonce,
        printNonce = printNonce,
        findQuery = findQuery,
        jsCommand = jsCommand,
        modifier = Modifier.fillMaxSize(),
      )
    }

    if (prefs.toolbarOnBottom) {
      toolbarBlock()
    }
  }

  // Edit URL Modal Sheet
  if (showAddressEdit) {
    ModalBottomSheet(onDismissRequest = { showAddressEdit = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("Masukkan URL atau pencarian", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
          value = editUrlText,
          onValueChange = { editUrlText = it },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
          keyboardActions = KeyboardActions(onGo = {
            vm.loadInputInActiveTab(editUrlText)
            showAddressEdit = false
          }),
          trailingIcon = {
            if (editUrlText.isNotBlank()) {
              IconButton(onClick = { editUrlText = "" }) {
                Icon(Icons.Outlined.Close, contentDescription = "Bersihkan")
              }
            }
          },
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          PButton("Buka", onClick = {
            vm.loadInputInActiveTab(editUrlText)
            showAddressEdit = false
          }, modifier = Modifier.weight(1f))
          PButton("Batal", onClick = { showAddressEdit = false }, variant = PButtonVariant.SECONDARY)
        }
        Spacer(Modifier.height(16.dp))
      }
    }
  }

  // Panel Perisai per Situs (S-04): 2-tap disable!
  if (showShieldSheet && originHost.isNotBlank()) {
    val currentPolicy = activePolicy ?: SitePolicyEntity(origin = originHost)
    ModalBottomSheet(onDismissRequest = { showShieldSheet = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Column(modifier = Modifier.weight(1f)) {
            Text("Panel Perisai", style = MaterialTheme.typography.titleLarge)
            Text(originHost, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          PBadge(text = "${tab.blockedOnTab} diblokir")
        }

        val levels = listOf("STANDAR", "KETAT", "MATI")
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          levels.forEachIndexed { idx, lvl ->
            SegmentedButton(
              selected = currentPolicy.shieldLevel == lvl,
              onClick = {
                vm.upsertSitePolicy(currentPolicy.copy(shieldLevel = lvl))
                vm.triggerReload()
              },
              shape = SegmentedButtonDefaults.itemShape(idx, levels.size),
            ) {
              Text(lvl.lowercase().replaceFirstChar { it.uppercase() })
            }
          }
        }

        if (currentPolicy.shieldLevel == "KETAT") {
          PInfoBox("Mode Ketat dapat merusak sebagian situs. Ubah ke Standar atau Mati bila halaman tidak tampil normal.")
        }

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Blokir JavaScript di situs ini", style = MaterialTheme.typography.bodyMedium)
            Text("Matikan skrip untuk halaman ini saja", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          Switch(
            checked = currentPolicy.blockJs,
            onCheckedChange = {
              vm.upsertSitePolicy(currentPolicy.copy(blockJs = it))
              vm.triggerReload()
            },
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Mode gelap khusus situs ini", style = MaterialTheme.typography.bodyMedium)
            Text("Injeksi CSS gelap saat halaman dimuat", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          Switch(
            checked = currentPolicy.forceDark,
            onCheckedChange = {
              vm.upsertSitePolicy(currentPolicy.copy(forceDark = it))
              vm.triggerReload()
            },
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Izinkan buka aplikasi eksternal", style = MaterialTheme.typography.bodyMedium)
            Text("Lewati konfirmasi untuk domain ini", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          Switch(
            checked = currentPolicy.allowExternalApps,
            onCheckedChange = { vm.upsertSitePolicy(currentPolicy.copy(allowExternalApps = it)) },
          )
        }

        PButton(
          text = "Selesai",
          onClick = { showShieldSheet = false },
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
      }
    }
  }

  // Browser overflow menu sheet
  if (showBrowserMenu) {
    ModalBottomSheet(onDismissRequest = { showBrowserMenu = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text("Aksi Halaman", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        PListItem(
          title = if (isBookmarked) "Hapus bookmark" else "Simpan ke bookmark",
          icon = if (isBookmarked) Icons.Outlined.BookmarkAdded else Icons.Outlined.BookmarkAdd,
          onClick = {
            vm.toggleBookmark(tab.url, tab.title)
            showBrowserMenu = false
          },
        )
        PListItem(
          title = "Cari di halaman",
          icon = Icons.Outlined.Search,
          onClick = { showFindBar = true; showBrowserMenu = false },
        )
        PListItem(
          title = if (tab.isDesktopMode) "Matikan mode desktop" else "Aktifkan mode desktop",
          icon = Icons.Outlined.DesktopWindows,
          onClick = { vm.toggleDesktopMode(); showBrowserMenu = false },
        )
        PListItem(
          title = if (tab.isReaderMode) "Keluar dari Mode Baca" else "Mode Baca (Reader)",
          icon = Icons.Outlined.MenuBook,
          onClick = { vm.toggleReaderMode(); showBrowserMenu = false },
        )
        PListItem(
          title = "Bagikan URL asli",
          subtitle = "Selalu membagikan domain asli (bukan alias)",
          icon = Icons.Outlined.Share,
          onClick = {
            val send = Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_TEXT, tab.url)
            }
            context.startActivity(Intent.createChooser(send, "Bagikan URL"))
            showBrowserMenu = false
          },
        )
        PListItem(
          title = "Simpan halaman sebagai PDF",
          icon = Icons.Outlined.PictureAsPdf,
          onClick = { vm.triggerPrintPdf(); showBrowserMenu = false },
        )
        PListItem(
          title = "Inspect / DevTools tab ini",
          subtitle = "View source, DOM, Console, Network HAR, Storage",
          icon = Icons.Outlined.Code,
          onClick = { showBrowserMenu = false; vm.navigateTo(AppRoute.INSPECTOR) },
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
        PListItem(
          title = "Buka semua menu Nollus",
          icon = Icons.Outlined.MoreVert,
          onClick = { showBrowserMenu = false; onOpenMenu() },
        )
        Spacer(Modifier.height(16.dp))
      }
    }
  }
}
