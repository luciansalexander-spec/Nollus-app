package com.example.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.R
import com.example.core.data.SearchEngineSpec
import com.example.core.engine.AppRoute
import com.example.core.features.BrowserPreset
import com.example.core.network.ConnectionState
import com.example.core.network.NetworkMode
import com.example.core.ui.PAlertBox
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PCard
import com.example.core.ui.PSectionHeader
import com.example.core.ui.PStatTile
import com.example.ui.theme.PerisaiTokens

@Composable
fun HomeScreen(
  vm: PerisaiViewModel,
  onOpenMenu: () -> Unit,
  onRequestPanic: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val prefs by vm.prefs.collectAsStateWithLifecycle()
  val tabs by vm.tabs.collectAsStateWithLifecycle()
  val shortcuts by vm.shortcuts.collectAsStateWithLifecycle()
  val connectionState by vm.connectionState.collectAsStateWithLifecycle()
  val memory by vm.memorySnapshot.collectAsStateWithLifecycle()

  var query by remember { mutableStateOf("") }
  var showAddShortcut by remember { mutableStateOf(false) }

  val modeColor = when (prefs.networkMode) {
    NetworkMode.TOR -> PerisaiTokens.colors.tor
    NetworkMode.PROXY -> if (connectionState == ConnectionState.SIAP) MaterialTheme.colorScheme.primary else PerisaiTokens.colors.warning
    NetworkMode.DIRECT_DOH -> MaterialTheme.colorScheme.primary
  }
  val activeEngineName = SearchEngineSpec.all.firstOrNull { it.id == prefs.searchEngineId }?.name ?: "Kustom"

  LazyColumn(
    modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // HERO BANNER (Design Doc 10.6)
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
      ) {
        Box(modifier = Modifier.fillMaxWidth()) {
          Image(
            painter = painterResource(
              id = if (prefs.networkMode == NetworkMode.TOR) R.drawable.img_tor_bg else R.drawable.img_hero_bg
            ),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
          )
          Box(
            modifier = Modifier
              .matchParentSize()
              .background(
                Brush.verticalGradient(
                  colors = listOf(
                    PerisaiTokens.colors.bg.copy(alpha = 0.35f),
                    PerisaiTokens.colors.bg.copy(alpha = 0.85f),
                  )
                )
              )
          )
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              PBadge(
                text = "${prefs.networkMode.shortLabel} · ${connectionState.label}",
                color = modeColor,
                icon = Icons.Outlined.Shield,
                modifier = Modifier.clickable { vm.navigateTo(AppRoute.NETWORK) },
              )
              Spacer(Modifier.weight(1f))
              IconButton(
                onClick = onRequestPanic,
                modifier = Modifier.testTag("home_panic_button"),
              ) {
                Icon(Icons.Outlined.DeleteForever, contentDescription = "Panic hapus sesi", tint = PerisaiTokens.colors.danger)
              }
              IconButton(
                onClick = onOpenMenu,
                modifier = Modifier.testTag("home_menu_button"),
              ) {
                Icon(Icons.Outlined.Menu, contentDescription = "Menu", tint = Color.White)
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Nollus",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Privat secara default · $activeEngineName · Preset ${prefs.preset.label}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
              )
            }

            // Large Omnibox
            OutlinedTextField(
              value = query,
              onValueChange = { query = it },
              modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
              placeholder = { Text("Cari atau masukkan URL", color = PerisaiTokens.colors.textMuted) },
              leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = modeColor) },
              trailingIcon = {
                if (query.isNotBlank()) {
                  IconButton(onClick = {
                    vm.loadInputInActiveTab(query)
                    query = ""
                  }) {
                    Icon(Icons.Outlined.Public, contentDescription = "Buka", tint = modeColor)
                  }
                }
              },
              singleLine = true,
              shape = CircleShape,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
              keyboardActions = KeyboardActions(onGo = {
                if (query.isNotBlank()) {
                  vm.loadInputInActiveTab(query)
                  query = ""
                }
              }),
              colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                focusedBorderColor = modeColor,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
              ),
            )
          }
        }
      }
    }

    if (prefs.networkMode == NetworkMode.TOR) {
      item {
        PAlertBox(
          text = "Mode Tor (Beta): Tidak setara Tor Browser. Memerlukan Orbot lokal (127.0.0.1:9050).",
          actionLabel = "Kelola",
          onAction = { vm.navigateTo(AppRoute.TOR) },
        )
      }
    }

    if ((prefs.networkMode == NetworkMode.PROXY || prefs.networkMode == NetworkMode.TOR) && connectionState == ConnectionState.GAGAL) {
      item {
        PAlertBox(
          text = "Proxy/Tor terputus. Semua koneksi ditahan (fail-closed).",
          isDanger = true,
          actionLabel = "Periksa",
          onAction = { vm.navigateTo(AppRoute.NETWORK) },
        )
      }
    }

    // Stat row
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PStatTile(
          label = "Diblokir",
          value = prefs.totalBlockedCount.toString(),
          accent = MaterialTheme.colorScheme.primary,
          modifier = Modifier.weight(1f),
        )
        PStatTile(
          label = "Tab aktif",
          value = tabs.size.toString(),
          accent = modeColor,
          modifier = Modifier.weight(1f).clickable { vm.navigateTo(AppRoute.TABS) },
        )
        PStatTile(
          label = "RAM (PSS)",
          value = "${memory.appPssMb} MB",
          accent = PerisaiTokens.colors.warning,
          modifier = Modifier.weight(1f).clickable { vm.suspendInactiveTabs() },
        )
      }
    }

    // Presets strip
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PSectionHeader(title = "Preset cepat", subtitle = prefs.preset.summary)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          BrowserPreset.entries.forEach { preset ->
            FilterChip(
              selected = prefs.preset == preset,
              onClick = { vm.applyPreset(preset) },
              label = { Text(preset.label) },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }
      }
    }

    // Shortcuts
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PSectionHeader(
          title = "Pintasan",
          actionText = "+ Tambah",
          onAction = { showAddShortcut = true },
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          shortcuts.forEach { sc ->
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
              modifier = Modifier
                .width(96.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { vm.loadInputInActiveTab(sc.url) },
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    sc.title.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                  )
                }
                Text(
                  sc.title,
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = PerisaiTokens.colors.surface2,
            modifier = Modifier
              .width(84.dp)
              .clip(RoundedCornerShape(16.dp))
              .clickable { showAddShortcut = true },
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Add, contentDescription = "Tambah pintasan", tint = PerisaiTokens.colors.textMuted)
              }
              Text("Baru", style = MaterialTheme.typography.labelMedium, color = PerisaiTokens.colors.textMuted)
            }
          }
        }
      }
    }

    // All Modules Grid (so every PRD feature is 1 tap away!)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PSectionHeader(title = "Modul & Toolkit", subtitle = "Semua fitur dapat dinyalakan atau dimatikan")
        val modules = listOf(
          Triple("Jaringan & Proxy", "DoH, kill switch, uji IP", Icons.Outlined.Dns to AppRoute.NETWORK),
          Triple("Mode Tor (Beta)", "Orbot SOCKS5, level aman", Icons.Outlined.Security to AppRoute.TOR),
          Triple("OSINT Pasif", "RDAP, DNS, CT, EXIF, Kasus", Icons.Outlined.Radar to AppRoute.OSINT),
          Triple("Alat Siber", "Header, TLS, JWT, TOTP, HTTP", Icons.Outlined.BugReport to AppRoute.SECTOOLS),
          Triple("DevTools", "Source, DOM, Console, HAR", Icons.Outlined.Code to AppRoute.INSPECTOR),
          Triple("Vault Sandi", "AES-256-GCM Keystore", Icons.Outlined.VpnKey to AppRoute.VAULT),
          Triple("Alias URL", "Visual aman anti-phishing", Icons.Outlined.Link to AppRoute.ALIASES),
          Triple("Semua Fitur", "Registry toggle & preset", Icons.Outlined.Tune to AppRoute.FEATURES),
          Triple("Ekstensi & Script", "Filter kustom, Userscript", Icons.Outlined.Key to AppRoute.EXTENSIONS),
          Triple("Riwayat & Data", "Bookmark, Unduhan, SHA-256", Icons.Outlined.BookmarkBorder to AppRoute.DATA),
        )
        modules.chunked(2).forEach { pair ->
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { (title, sub, target) ->
              HomeModuleCard(
                title = title,
                subtitle = sub,
                icon = target.first,
                tint = if (target.second == AppRoute.TOR) PerisaiTokens.colors.tor else MaterialTheme.colorScheme.primary,
                onClick = { vm.navigateTo(target.second) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }
    }

    item {
      PCard {
        Text("Transparansi privasi", style = MaterialTheme.typography.titleMedium)
        Text(
          "Nollus tidak menyertakan telemetri, iklan, atau klaim anonimitas mutlak. Di mode Langsung + DoH, ISP tetap dapat menebak domain dari IP/SNI. Gunakan Proxy terenkripsi atau Tor untuk menyembunyikan tujuan dari WiFi publik.",
          style = MaterialTheme.typography.bodySmall,
          color = PerisaiTokens.colors.textMuted,
        )
        PButton(
          text = "Buka pengaturan lengkap",
          variant = PButtonVariant.SECONDARY,
          onClick = { vm.navigateTo(AppRoute.SETTINGS) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }

  if (showAddShortcut) {
    var sTitle by remember { mutableStateOf("") }
    var sUrl by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddShortcut = false },
      title = { Text("Tambah pintasan") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(value = sTitle, onValueChange = { sTitle = it }, label = { Text("Nama") }, singleLine = true)
          OutlinedTextField(value = sUrl, onValueChange = { sUrl = it }, label = { Text("URL / Domain") }, placeholder = { Text("contoh.org") }, singleLine = true)
        }
      },
      confirmButton = {
        TextButton(onClick = {
          if (sUrl.isNotBlank()) {
            vm.addShortcut(sTitle, sUrl)
            showAddShortcut = false
          }
        }) { Text("Simpan") }
      },
      dismissButton = { TextButton(onClick = { showAddShortcut = false }) { Text("Batal") } },
    )
  }
}

@Composable
private fun HomeModuleCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  tint: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  PCard(onClick = onClick, modifier = modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}
