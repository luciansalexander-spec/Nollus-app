package com.example.feature.network

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.PerisaiViewModel
import com.example.core.network.ConnectionState
import com.example.core.network.DohProvider
import com.example.core.network.NetworkMode
import com.example.core.ui.PAlertBox
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PCard
import com.example.core.ui.PInfoBox
import com.example.core.ui.PSectionHeader
import com.example.ui.theme.MonoBodyStyle
import com.example.ui.theme.PerisaiTokens

@Composable
fun NetworkScreen(
  vm: PerisaiViewModel,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val prefs by vm.prefs.collectAsStateWithLifecycle()
  val connectionState by vm.connectionState.collectAsStateWithLifecycle()
  val lastCheck by vm.lastNetworkCheck.collectAsStateWithLifecycle()
  val proxies by vm.proxies.collectAsStateWithLifecycle()
  val isDiscovering by vm.isDiscoveringProxy.collectAsStateWithLifecycle()
  val discoveryStatus by vm.discoveryStatus.collectAsStateWithLifecycle()
  val localTunnels by vm.detectedLocalTunnels.collectAsStateWithLifecycle()

  var setupTab by remember { mutableIntStateOf(0) } // 0 = Otomatis, 1 = Manual
  var showAddProxy by remember { mutableStateOf(false) }
  var showUriImport by remember { mutableStateOf(false) }

  val statusColor = when (connectionState) {
    ConnectionState.SIAP -> if (prefs.networkMode == NetworkMode.TOR) PerisaiTokens.colors.tor else MaterialTheme.colorScheme.primary
    ConnectionState.MENYAMBUNG -> PerisaiTokens.colors.warning
    ConnectionState.GAGAL -> PerisaiTokens.colors.danger
    ConnectionState.MATI -> PerisaiTokens.colors.textMuted
  }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Jaringan & Proxy Terenkripsi", style = MaterialTheme.typography.titleLarge)
        Text("Bisa otomatis tanpa isi IP/port atau konfigurasi manual penuh", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
      }
    }

    // Mode segmented selector (Langsung | Proxy | Tor)
    item {
      val modes = NetworkMode.entries
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        modes.forEachIndexed { idx, mode ->
          SegmentedButton(
            selected = prefs.networkMode == mode,
            onClick = { vm.setNetworkMode(mode) },
            shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
          ) {
            Text(mode.shortLabel)
          }
        }
      }
    }

    // Status + Exit IP card
    item {
      PCard(borderColor = statusColor.copy(alpha = 0.6f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Icon(Icons.Outlined.Router, contentDescription = null, tint = statusColor)
          Column(modifier = Modifier.weight(1f)) {
            Text("Status: ${connectionState.label}", style = MaterialTheme.typography.titleMedium, color = statusColor)
            Text(prefs.networkMode.label, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          PBadge(text = if (prefs.features["kill_switch"] != false) "Fail-closed" else "Fallback bebas", color = statusColor)
        }
        lastCheck?.let { res ->
          if (res.exitIp.isNotBlank()) {
            Text("IP Keluar: ${res.exitIp}  (${res.latencyMs} ms)", style = MonoBodyStyle, color = MaterialTheme.colorScheme.onSurface)
          }
          Text(res.message, style = MaterialTheme.typography.bodySmall, color = if (res.success) PerisaiTokens.colors.textMuted else PerisaiTokens.colors.danger)
          if (res.ispNote.isNotBlank()) {
            PInfoBox(res.ispNote)
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PButton("Uji koneksi", icon = Icons.Outlined.Refresh, onClick = { vm.checkNetworkConnection() }, modifier = Modifier.weight(1f), tag = "network_test_button")
          PButton("Manual", icon = Icons.Outlined.Add, variant = PButtonVariant.SECONDARY, onClick = { showAddProxy = true }, modifier = Modifier.weight(1f), tag = "network_add_proxy_button")
        }
      }
    }

    // Otomatis vs Manual Proxy Setup
    item {
      PSectionHeader(title = "Atur Proxy Terenkripsi", subtitle = "Pilih otomatis tanpa ketik IP atau manual")
      val setupModes = listOf("Otomatis", "Manual / URI")
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        setupModes.forEachIndexed { idx, label ->
          SegmentedButton(
            selected = setupTab == idx,
            onClick = { setupTab = idx },
            shape = SegmentedButtonDefaults.itemShape(idx, setupModes.size),
          ) {
            Text(label)
          }
        }
      }
    }

    if (setupTab == 0) {
      item {
        PCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Mode Otomatis (Tanpa isi IP)", style = MaterialTheme.typography.titleMedium)
          }
          Text(
            "Otomatis memindai tunnel lokal di HP Anda (Orbot, v2ray, Clash, SSH) atau mencari node proxy HTTPS publik yang aktif dan terverifikasi.",
            style = MaterialTheme.typography.bodySmall,
            color = PerisaiTokens.colors.textMuted,
          )
          PButton(
            text = if (isDiscovering) "Sedang mencari..." else "Aktifkan Proxy Otomatis",
            icon = Icons.Outlined.Lock,
            enabled = !isDiscovering,
            onClick = { vm.autoDiscoverPublicProxy() },
            modifier = Modifier.fillMaxWidth(),
            tag = "network_auto_proxy_button",
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PButton(
              text = "Pindai Lokal",
              icon = Icons.Outlined.Radar,
              variant = PButtonVariant.SECONDARY,
              enabled = !isDiscovering,
              onClick = { vm.scanLocalTunnels(autoActivateFirst = false) },
              modifier = Modifier.weight(1f),
            )
            PButton(
              text = "Tempel URI",
              icon = Icons.Outlined.ContentPaste,
              variant = PButtonVariant.SECONDARY,
              onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                if (clip.isBlank()) {
                  showUriImport = true
                } else {
                  val err = vm.importProxyFromUri(clip, activateImmediately = true)
                  if (err != null) {
                    showUriImport = true
                    vm.showMessage(err)
                  }
                }
              },
              modifier = Modifier.weight(1f),
            )
          }
          if (isDiscovering) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Text(discoveryStatus.ifBlank { "Memproses..." }, style = MaterialTheme.typography.bodySmall)
            }
          } else if (discoveryStatus.isNotBlank()) {
            PInfoBox(discoveryStatus)
          }
        }
      }

      if (localTunnels.isNotEmpty()) {
        item {
          PSectionHeader(title = "Tunnel Lokal Terdeteksi (${localTunnels.size})")
        }
        items(localTunnels, key = { "${it.host}:${it.port}" }) { hit ->
          PCard(onClick = { vm.connectLocalTunnel(hit) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text(hit.label, style = MaterialTheme.typography.titleMedium)
                Text("${hit.type} · ${hit.host}:${hit.port} · ${hit.latencyMs} ms", style = MonoBodyStyle, color = PerisaiTokens.colors.textMuted)
              }
              PBadge(text = "Pakai", color = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }

      item {
        PAlertBox(
          text = "Peringatan keamanan: node proxy publik otomatis dikelola pihak ketiga. Gunakan untuk browsing umum saja; hindari login akun penting/perbankan di proxy publik.",
        )
      }
    } else {
      item {
        PCard {
          Text("Input Manual atau URI", style = MaterialTheme.typography.titleMedium)
          Text(
            "Tambahkan server proxy pribadi Anda: HTTPS (TLS terenkripsi), HTTP, SOCKS5, Shadowsocks (ss://), atau SSH.",
            style = MaterialTheme.typography.bodySmall,
            color = PerisaiTokens.colors.textMuted,
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PButton("Tambah Manual", icon = Icons.Outlined.Add, onClick = { showAddProxy = true }, modifier = Modifier.weight(1f))
            PButton("Impor URI", icon = Icons.Outlined.ContentPaste, variant = PButtonVariant.SECONDARY, onClick = { showUriImport = true }, modifier = Modifier.weight(1f))
          }
        }
      }
    }

    // Kill switch toggle
    item {
      PCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Kill switch fail-closed", style = MaterialTheme.typography.titleMedium)
            Text("Tahan semua request jika Proxy atau Tor gagal tersambung.", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          Switch(
            checked = prefs.features["kill_switch"] != false,
            onCheckedChange = { vm.setFeature("kill_switch", it) },
          )
        }
      }
    }

    // Saved proxy profiles list
    item {
      PSectionHeader(title = "Profil proxy tersimpan (${proxies.size})", subtitle = "Sandi dienkripsi Android Keystore AES-256-GCM")
    }
    if (proxies.isEmpty()) {
      item {
        PInfoBox("Belum ada profil tersimpan. Tekan 'Aktifkan Proxy Otomatis' di atas atau tambahkan manual.")
      }
    } else {
      items(proxies, key = { it.id }) { p ->
        val isTls = p.type.equals("HTTPS", true)
        PCard(
          borderColor = if (p.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
          onClick = { vm.activateProxy(p.id) },
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RadioButton(selected = p.isActive, onClick = { vm.activateProxy(p.id) })
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(p.name, style = MaterialTheme.typography.titleMedium)
              Text("${p.type} · ${p.host}:${p.port}", style = MonoBodyStyle, color = PerisaiTokens.colors.textMuted)
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PBadge(
                  text = if (isTls) "TLS Terenkripsi" else if (p.type == "SOCKS5" || p.type == "HTTP") "Non-enkripsi lokal" else "Tunnel eksternal",
                  color = if (isTls) MaterialTheme.colorScheme.primary else PerisaiTokens.colors.warning,
                )
              }
              if (p.notes.isNotBlank()) {
                Text(p.notes, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
              }
            }
            IconButton(onClick = { vm.deleteProxy(p) }) {
              Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus proxy", tint = PerisaiTokens.colors.danger)
            }
          }
        }
      }
    }

    // DoH Resolver Selection
    item {
      PSectionHeader(title = "DNS-over-HTTPS (DoH)", subtitle = "Mencegah ISP mengintip kueri DNS plaintext")
      PCard {
        DohProvider.builtIn.forEach { d ->
          Row(
            modifier = Modifier.fillMaxWidth().clickable { vm.setDohProvider(d.id) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(selected = prefs.dohProviderId == d.id, onClick = { vm.setDohProvider(d.id) })
            Column(modifier = Modifier.weight(1f)) {
              Text(d.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
              Text(d.description, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
            }
          }
        }
      }
    }

    // Security Transparency Table (PRD 10.5)
    item {
      PSectionHeader(title = "Apa yang masih terlihat oleh WiFi/ISP?", subtitle = "Kejujuran batas privasi jaringan")
      PCard {
        TransparencyRow("Langsung + DoH", "Domain tujuan masih bisa ditebak dari IP/SNI; isi HTTPS & DNS terenkripsi.")
        TransparencyRow("Proxy HTTPS (TLS)", "ISP hanya melihat koneksi terenkripsi ke server proxy Anda; server proxy bisa melihat tujuan.")
        TransparencyRow("Tor", "ISP tahu Anda memakai Tor (gunakan bridge obfs4/Snowflake di Orbot untuk menyamarkan).")
      }
      Spacer(Modifier.height(16.dp))
    }
  }

  if (showAddProxy) {
    AddProxyDialog(
      onDismiss = { showAddProxy = false },
      onSave = { name, type, host, port, user, pwd, notes ->
        vm.saveProxy(name, type, host, port, user, pwd, notes)
        showAddProxy = false
      },
    )
  }

  if (showUriImport) {
    ImportUriDialog(
      onDismiss = { showUriImport = false },
      onImport = { uri ->
        val err = vm.importProxyFromUri(uri, activateImmediately = true)
        if (err == null) showUriImport = false
        err
      },
    )
  }
}

@Composable
private fun TransparencyRow(mode: String, note: String) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = PerisaiTokens.colors.surface2,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(mode, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
      Text(note, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
    }
  }
}

@Composable
private fun ImportUriDialog(
  onDismiss: () -> Unit,
  onImport: (String) -> String?,
) {
  var text by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Impor URI Proxy Otomatis") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "Mendukung: https://, http://, socks5://, ss://, ssh://, atau host:port",
          style = MaterialTheme.typography.bodySmall,
          color = PerisaiTokens.colors.textMuted,
        )
        OutlinedTextField(
          value = text,
          onValueChange = { text = it; error = null },
          label = { Text("URI Proxy") },
          placeholder = { Text("https://user:pass@proxy.contoh.com:443") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = PerisaiTokens.colors.danger, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      TextButton(onClick = { error = onImport(text) }) { Text("Impor & Aktifkan") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
  )
}

@Composable
private fun AddProxyDialog(
  onDismiss: () -> Unit,
  onSave: (String, String, String, Int, String, String, String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var type by remember { mutableStateOf("HTTPS") }
  var host by remember { mutableStateOf("") }
  var portStr by remember { mutableStateOf("443") }
  var user by remember { mutableStateOf("") }
  var pwd by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Tambah proxy manual") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama profil") }, singleLine = true)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("HTTPS", "SOCKS5", "HTTP", "SHADOWSOCKS", "SSH").forEach { t ->
            FilterChip(
              selected = type == t,
              onClick = {
                type = t
                portStr = when (t) {
                  "HTTPS" -> "443"
                  "SOCKS5" -> "1080"
                  "SSH" -> "22"
                  else -> "8080"
                }
              },
              label = { Text(t) },
            )
          }
        }
        Text(
          text = when (type) {
            "HTTPS" -> "✓ Koneksi ke proxy terenkripsi TLS (sertifikat diverifikasi)."
            "SOCKS5", "HTTP" -> "⚠ Tidak mengenkripsi hop lokal ke server proxy."
            else -> "ℹ Profil disimpan untuk tunnel lokal/eksternal (gunakan Pindai Lokal)."
          },
          style = MaterialTheme.typography.bodySmall,
          color = if (type == "HTTPS") MaterialTheme.colorScheme.primary else PerisaiTokens.colors.warning,
        )
        OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host / IP") }, placeholder = { Text("proxy.contoh.com") }, singleLine = true)
        OutlinedTextField(value = portStr, onValueChange = { portStr = it.filter { c -> c.isDigit() } }, label = { Text("Port") }, singleLine = true)
        OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username / Metode (opsional)") }, singleLine = true)
        OutlinedTextField(value = pwd, onValueChange = { pwd = it }, label = { Text("Sandi (dienkripsi)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan") }, singleLine = true)
        error?.let { Text(it, color = PerisaiTokens.colors.danger, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      TextButton(onClick = {
        val port = portStr.toIntOrNull()
        when {
          name.isBlank() || host.isBlank() -> error = "Nama dan host wajib diisi."
          port == null || port !in 1..65535 -> error = "Port harus 1–65535."
          else -> onSave(name.trim(), type, host.trim(), port, user.trim(), pwd, notes.trim())
        }
      }) { Text("Simpan") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
  )
}
