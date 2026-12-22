package com.example.feature.extensions

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PCard
import com.example.core.ui.PCodeBox
import com.example.core.ui.PInfoBox
import com.example.core.ui.PSectionHeader
import com.example.ui.theme.MonoBodyStyle
import com.example.ui.theme.PerisaiTokens

@Composable
fun ExtensionsScreen(
  vm: PerisaiViewModel,
  modifier: Modifier = Modifier,
) {
  val prefs by vm.prefs.collectAsStateWithLifecycle()
  val filterRules by vm.filterRules.collectAsStateWithLifecycle()
  val scripts by vm.userScripts.collectAsStateWithLifecycle()

  var newRule by remember { mutableStateOf("") }
  var showAddScript by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Ekstensi, Filter & Userscript", style = MaterialTheme.typography.titleLarge)
        Text("Kontrol filter blokir kustom dan injeksi JS/CSS per situs.", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
      }
    }

    item {
      PInfoBox("Nollus menyertakan pemblokir bawaan (iklan, tracker, banner cookie). Anda dapat menambah aturan domain sendiri dan userscript/CSS lokal.")
    }

    item {
      PSectionHeader(title = "Aturan Filter Kustom (S-01)")
      PCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = newRule,
            onValueChange = { newRule = it },
            label = { Text("Domain atau pola") },
            placeholder = { Text("||tracker.contoh.com^") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          PButton("Tambah", onClick = {
            vm.addFilterRule(newRule)
            newRule = ""
          })
        }
      }
    }

    items(filterRules, key = { "r_${it.id}" }) { rule ->
      PCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(rule.pattern, style = MonoBodyStyle, modifier = Modifier.weight(1f))
          Switch(checked = rule.enabled, onCheckedChange = { vm.toggleFilterRule(rule) })
          IconButton(onClick = { vm.deleteFilterRule(rule) }) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus filter", tint = PerisaiTokens.colors.danger)
          }
        }
      }
    }

    item {
      PSectionHeader(title = "Userscript & CSS per Situs (P-06)")
      PCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Aktifkan injeksi Userscript/CSS", style = MaterialTheme.typography.titleMedium)
            Text("Mati otomatis di mode Tor demi keseragaman fingerprint", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          Switch(
            checked = prefs.features["userscripts_enabled"] == true,
            onCheckedChange = { vm.setFeature("userscripts_enabled", it) },
          )
        }
        PButton("Buat Userscript / CSS baru", icon = Icons.Outlined.Add, onClick = { showAddScript = true }, modifier = Modifier.fillMaxWidth())
      }
    }

    items(scripts, key = { "s_${it.id}" }) { s ->
      PCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              PBadge(text = s.kind)
              Text(s.name, style = MaterialTheme.typography.titleMedium)
            }
            Text("Host: ${s.hostPattern}", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          Switch(checked = s.enabled, onCheckedChange = { vm.toggleUserScript(s) })
          IconButton(onClick = { vm.deleteUserScript(s) }) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus script", tint = PerisaiTokens.colors.danger)
          }
        }
        PCodeBox(s.code, label = s.kind)
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }

  if (showAddScript) {
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("*") }
    var kind by remember { mutableStateOf("CSS") }
    var code by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddScript = false },
      title = { Text("Userscript / CSS baru") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama") }, singleLine = true)
          OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host (* untuk semua)") }, singleLine = true)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("CSS", "JS").forEach { k -> FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k) }) }
          }
          OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Kode $kind") }, minLines = 4, maxLines = 6)
        }
      },
      confirmButton = {
        TextButton(onClick = {
          if (name.isNotBlank() && code.isNotBlank()) {
            vm.saveUserScript(name.trim(), host.trim(), kind, code)
            showAddScript = false
          }
        }) { Text("Simpan") }
      },
      dismissButton = { TextButton(onClick = { showAddScript = false }) { Text("Batal") } },
    )
  }
}
