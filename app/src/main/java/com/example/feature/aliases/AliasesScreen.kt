package com.example.feature.aliases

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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.core.ui.PAlertBox
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PCard
import com.example.core.ui.PEmptyState
import com.example.core.ui.PInfoBox
import com.example.ui.theme.MonoBodyStyle
import com.example.ui.theme.PerisaiTokens
import kotlinx.coroutines.launch

@Composable
fun AliasesScreen(
  vm: PerisaiViewModel,
  modifier: Modifier = Modifier,
) {
  val prefs by vm.prefs.collectAsStateWithLifecycle()
  val aliases by vm.aliases.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()

  var hostInput by remember { mutableStateOf("") }
  var aliasInput by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Alias URL Visual", style = MaterialTheme.typography.titleLarge)
        Text("Hanya mengubah tampilan address bar — bukan jaringan atau sertifikat.", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
      }
    }

    item {
      PCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Aktifkan alias URL visual", style = MaterialTheme.typography.titleMedium)
            Text("Contoh: www.google.com tampil sebagai ✎ g.c", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          Switch(
            checked = prefs.features["url_alias"] == true,
            onCheckedChange = { vm.setFeature("url_alias", it) },
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Ketik alias untuk membuka situs", style = MaterialTheme.typography.bodyMedium)
            Text("Default mati agar navigasi selalu eksplisit", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          Switch(
            checked = prefs.features["url_alias_navigate"] == true,
            onCheckedChange = { vm.setFeature("url_alias_navigate", it) },
          )
        }
      }
    }

    item {
      PAlertBox(
        text = "Aturan anti-phishing: alias yang berakhiran TLD resmi (mis. 'chatgpt.com') otomatis ditolak. Gunakan format pendek seperti 'g.c'. Salin & share selalu memakai URL asli.",
      )
    }

    item {
      PCard {
        Text("Tambah alias baru", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
          value = hostInput,
          onValueChange = { hostInput = it; errorText = null },
          label = { Text("Host asli (persis sama)") },
          placeholder = { Text("www.google.com") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("alias_host_input"),
        )
        OutlinedTextField(
          value = aliasInput,
          onValueChange = { aliasInput = it; errorText = null },
          label = { Text("Alias visual (tanpa TLD resmi)") },
          placeholder = { Text("g.c") },
          singleLine = true,
          isError = errorText != null,
          supportingText = { errorText?.let { Text(it, color = PerisaiTokens.colors.danger) } },
          modifier = Modifier.fillMaxWidth().testTag("alias_value_input"),
        )
        PButton("Validasi & Tambah", icon = Icons.Outlined.Add, onClick = {
          scope.launch {
            val err = vm.addAliasValidated(hostInput, aliasInput)
            if (err != null) {
              errorText = err
            } else {
              hostInput = ""
              aliasInput = ""
              errorText = null
            }
          }
        }, modifier = Modifier.fillMaxWidth(), tag = "alias_add_button")
      }
    }

    if (aliases.isEmpty()) {
      item {
        PEmptyState(
          icon = Icons.Outlined.Link,
          title = "Belum ada alias URL",
          description = "Subdomain mirip tidak pernah ikut diganti (exact match).",
        )
      }
    } else {
      items(aliases, key = { it.id }) { a ->
        PCard {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PBadge(text = a.alias, icon = Icons.Outlined.Edit)
                Text("→", color = PerisaiTokens.colors.textMuted)
              }
              Text(a.host, style = MonoBodyStyle)
            }
            Switch(checked = a.enabled, onCheckedChange = { vm.toggleAlias(a) })
            IconButton(onClick = { vm.deleteAlias(a) }) {
              Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus alias", tint = PerisaiTokens.colors.danger)
            }
          }
        }
      }
    }

    item {
      PInfoBox("Uji cepat: coba masukkan alias 'chatgpt.com' untuk melihat validasi penolakan, lalu coba 'g.c'.")
      Spacer(Modifier.height(16.dp))
    }
  }
}
