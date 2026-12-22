package com.example.feature.vault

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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.core.security.VaultCrypto
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PCard
import com.example.core.ui.PEmptyState
import com.example.core.ui.PInfoBox
import com.example.core.ui.copyToClipboard
import com.example.ui.theme.MonoBodyStyle
import com.example.ui.theme.PerisaiTokens

@Composable
fun VaultScreen(
  vm: PerisaiViewModel,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val credentials by vm.credentials.collectAsStateWithLifecycle()
  val revealedIds = remember { mutableStateMapOf<Long, String>() }
  var showAddDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Vault Kata Sandi", style = MaterialTheme.typography.titleLarge)
          Text("Terenkripsi AES-256-GCM dengan Android Keystore", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
        }
        PBadge(text = "${credentials.size} item")
      }
    }
    item {
      PInfoBox("Sandi disimpan dalam bentuk terenkripsi lokal (ciphertext). Kunci tidak pernah keluar dari perangkat.")
    }
    item {
      PButton("Tambah kredensial", icon = Icons.Outlined.Add, onClick = { showAddDialog = true }, modifier = Modifier.fillMaxWidth())
    }
    if (credentials.isEmpty()) {
      item {
        PEmptyState(
          icon = Icons.Outlined.VpnKey,
          title = "Vault masih kosong",
          description = "Simpan sandi situs dengan enkripsi perangkat keras lokal.",
        )
      }
    } else {
      items(credentials, key = { it.id }) { c ->
        val plain = revealedIds[c.id]
        PCard {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(c.origin, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
              Text(c.username, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = {
              if (plain == null) revealedIds[c.id] = vm.revealPassword(c.sealedPassword)
              else revealedIds.remove(c.id)
            }) {
              Icon(if (plain == null) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff, contentDescription = "Tampilkan sandi")
            }
            IconButton(onClick = {
              val pwd = plain ?: vm.revealPassword(c.sealedPassword)
              copyToClipboard(context, "Vault ${c.origin}", pwd)
            }) {
              Icon(Icons.Outlined.ContentCopy, contentDescription = "Salin sandi")
            }
            IconButton(onClick = { vm.deleteCredential(c) }) {
              Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus", tint = PerisaiTokens.colors.danger)
            }
          }
          Text(
            text = plain ?: "••••••••••••••••",
            style = MonoBodyStyle,
            color = if (plain != null) MaterialTheme.colorScheme.onSurface else PerisaiTokens.colors.textMuted,
          )
          if (c.notes.isNotBlank()) {
            Text(c.notes, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
        }
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }

  if (showAddDialog) {
    var origin by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddDialog = false },
      title = { Text("Simpan kredensial baru") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = origin, onValueChange = { origin = it }, label = { Text("Situs / Domain") }, singleLine = true)
          OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username / Email") }, singleLine = true)
          OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Kata sandi") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { password = VaultCrypto.generatePassword(20).first }) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Buat sandi acak")
              }
            },
          )
          OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan (opsional)") }, singleLine = true)
        }
      },
      confirmButton = {
        TextButton(onClick = {
          if (origin.isNotBlank() && password.isNotBlank()) {
            vm.saveCredential(origin.trim(), username.trim(), password, notes.trim())
            showAddDialog = false
          }
        }) { Text("Enkripsi & Simpan") }
      },
      dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Batal") } },
    )
  }
}
