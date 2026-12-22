package com.example.feature.settings

import android.os.Build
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.core.data.SearchEngineSpec
import com.example.core.engine.AppRoute
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PCard
import com.example.core.ui.PInfoBox
import com.example.core.ui.PSectionHeader
import com.example.core.ui.copyToClipboard
import com.example.ui.theme.PerisaiTokens
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
  vm: PerisaiViewModel,
  onRequestPanic: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val prefs by vm.prefs.collectAsStateWithLifecycle()
  val memory by vm.memorySnapshot.collectAsStateWithLifecycle()

  var showPinDialog by remember { mutableStateOf(false) }
  var showImportDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text("Pengaturan & Kustomisasi", style = MaterialTheme.typography.titleLarge)
    }

    // Theme & Appearance
    item {
      PSectionHeader(title = "Tema & Tampilan (Z-01)")
      PCard {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ThemeMode.entries.forEach { mode ->
            FilterChip(selected = prefs.themeMode == mode, onClick = { vm.setThemeMode(mode) }, label = { Text(mode.label) })
          }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Warna dinamis Android", style = MaterialTheme.typography.bodyMedium)
              Text("Ikuti palet wallpaper perangkat", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
            }
            Switch(checked = prefs.dynamicColor, onCheckedChange = { vm.setDynamicColor(it) })
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Toolbar di bawah", style = MaterialTheme.typography.bodyMedium)
            Text("Lebih nyaman untuk jangkauan satu tangan", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          Switch(checked = prefs.toolbarOnBottom, onCheckedChange = { vm.setToolbarBottom(it) })
        }
      }
    }

    // Search Engine
    item {
      PSectionHeader(title = "Mesin Pencari", subtitle = "Brave Search default tanpa pelacakan")
      PCard {
        SearchEngineSpec.all.forEach { se ->
          Row(
            modifier = Modifier.fillMaxWidth().clickable { vm.setSearchEngine(se.id) }.padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(selected = prefs.searchEngineId == se.id, onClick = { vm.setSearchEngine(se.id) })
            Text(se.name, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
    }

    // Anti-Download Policy (Q-05)
    item {
      PSectionHeader(title = "Anti-Download (Q-05)")
      PCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("TANYA" to "Tanya dulu", "BLOKIR" to "Blokir semua", "IZINKAN" to "Izinkan").forEach { (id, lbl) ->
            FilterChip(selected = prefs.downloadMode == id, onClick = { vm.setDownloadMode(id) }, label = { Text(lbl) })
          }
        }
      }
    }

    // Security & PIN Lock (K-01, K-02)
    item {
      PSectionHeader(title = "Keamanan & Kunci Aplikasi (K-01)")
      PCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Column(modifier = Modifier.weight(1f)) {
            Text(if (prefs.appLockEnabled) "Kunci PIN aktif" else "Kunci PIN belum aktif", style = MaterialTheme.typography.titleMedium)
            Text("Hash SHA-256 bergaram 10.000 putaran", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          if (prefs.appLockEnabled) {
            PButton("Kunci", icon = Icons.Outlined.Lock, variant = PButtonVariant.SECONDARY, onClick = { vm.lockNow() })
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PButton(if (prefs.appLockEnabled) "Ganti PIN" else "Atur PIN", onClick = { showPinDialog = true }, modifier = Modifier.weight(1f))
          if (prefs.appLockEnabled) {
            PButton("Matikan", variant = PButtonVariant.SECONDARY, onClick = { vm.disablePin() })
          }
        }
      }
    }

    // Memory & Quick Links
    item {
      PSectionHeader(title = "Memori & Konfigurasi (Z-05)")
      PCard {
        Text("Penggunaan saat ini: ${memory.appPssMb} MB PSS (Heap ${memory.javaHeapMb} MB)", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PButton("Ekspor JSON", icon = Icons.Outlined.Upload, variant = PButtonVariant.SECONDARY, onClick = {
            val json = vm.prefsRepo.exportSafeJson(prefs)
            copyToClipboard(context, "Nollus Config", json)
          }, modifier = Modifier.weight(1f))
          PButton("Impor JSON", icon = Icons.Outlined.Download, variant = PButtonVariant.SECONDARY, onClick = { showImportDialog = true }, modifier = Modifier.weight(1f))
        }
        PInfoBox("Ekspor tidak menyertakan kata sandi, kunci Vault, atau hash PIN.")
        PButton("Buka Semua Fitur (Registry)", variant = PButtonVariant.TEXT, onClick = { vm.navigateTo(AppRoute.FEATURES) })
        PButton("Kembalikan default", icon = Icons.Outlined.RestartAlt, variant = PButtonVariant.SECONDARY, onClick = { vm.resetAllFeatures() }, modifier = Modifier.fillMaxWidth())
      }
    }

    // Panic Button
    item {
      PButton(
        text = "Panic: hapus sesi & data sekarang",
        icon = Icons.Outlined.DeleteForever,
        variant = PButtonVariant.DANGER,
        onClick = onRequestPanic,
        modifier = Modifier.fillMaxWidth(),
        tag = "settings_panic_button",
      )
      Spacer(Modifier.height(16.dp))
    }
  }

  if (showPinDialog) {
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { showPinDialog = false },
      title = { Text("Atur PIN Kunci Aplikasi") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8); err = null },
            label = { Text("PIN (4–8 digit)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
          )
          err?.let { Text(it, color = PerisaiTokens.colors.danger, style = MaterialTheme.typography.bodySmall) }
        }
      },
      confirmButton = {
        TextButton(onClick = {
          if (pin.length < 4) err = "Minimal 4 digit."
          else { vm.setupPin(pin); showPinDialog = false }
        }) { Text("Simpan") }
      },
      dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Batal") } },
    )
  }

  if (showImportDialog) {
    var jsonText by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { showImportDialog = false },
      title = { Text("Impor konfigurasi JSON") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = jsonText, onValueChange = { jsonText = it; err = null }, label = { Text("Tempel JSON di sini") }, minLines = 4, maxLines = 8)
          err?.let { Text(it, color = PerisaiTokens.colors.danger, style = MaterialTheme.typography.bodySmall) }
        }
      },
      confirmButton = {
        TextButton(onClick = {
          vm.prefsRepo.importSafeJson(jsonText, prefs)
            .onSuccess {
              vm.updatePrefs { _ -> it }
              vm.showMessage("Konfigurasi berhasil diimpor.")
              showImportDialog = false
            }
            .onFailure { err = "JSON tidak valid: ${it.message}" }
        }) { Text("Impor") }
      },
      dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Batal") } },
    )
  }
}
