package com.example.feature.data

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
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PCard
import com.example.core.ui.PEmptyState
import com.example.ui.theme.MonoCaptionStyle
import com.example.ui.theme.PerisaiTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DataScreen(
  vm: PerisaiViewModel,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val bookmarks by vm.bookmarks.collectAsStateWithLifecycle()
  val history by vm.history.collectAsStateWithLifecycle()
  val downloads by vm.downloads.collectAsStateWithLifecycle()
  var showAddBm by remember { mutableStateOf(false) }

  val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }

  Column(modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg)) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
      Text("Bookmark, Riwayat & Unduhan", style = MaterialTheme.typography.titleLarge)
    }
    PrimaryTabRow(selectedTabIndex = selectedTab) {
      Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Bookmark (${bookmarks.size})") })
      Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Riwayat (${history.size})") })
      Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Unduhan (${downloads.size})") })
    }

    when (selectedTab) {
      0 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
          PButton("Tambah bookmark", icon = Icons.Outlined.Add, onClick = { showAddBm = true }, modifier = Modifier.fillMaxWidth())
        }
        if (bookmarks.isEmpty()) {
          item { PEmptyState(Icons.Outlined.BookmarkBorder, "Belum ada bookmark", "Simpan halaman favorit dengan folder rapi.") }
        } else {
          items(bookmarks, key = { it.id }) { b ->
            PCard(onClick = { vm.loadInputInActiveTab(b.url) }) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  PBadge(text = b.folder)
                  Text(b.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(b.url, style = MonoCaptionStyle, color = PerisaiTokens.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { vm.deleteBookmark(b) }) {
                  Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus bookmark", tint = PerisaiTokens.colors.danger)
                }
              }
            }
          }
        }
      }

      1 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (history.isNotEmpty()) {
          item {
            PButton("Bersihkan semua riwayat", icon = Icons.Outlined.DeleteOutline, variant = PButtonVariant.DANGER, onClick = { vm.clearAllHistory() }, modifier = Modifier.fillMaxWidth())
          }
        }
        if (history.isEmpty()) {
          item { PEmptyState(Icons.Outlined.History, "Riwayat kosong", "Mode Privat, Tor, dan Tanpa Jejak tidak menulis riwayat.") }
        } else {
          items(history, key = { it.id }) { h ->
            PCard(onClick = { vm.loadInputInActiveTab(h.url) }) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(h.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(h.url, style = MonoCaptionStyle, color = PerisaiTokens.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(fmt.format(Date(h.visitedAt)), style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
                }
                IconButton(onClick = { vm.deleteHistoryItem(h.id) }) {
                  Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus riwayat")
                }
              }
            }
          }
        }
      }

      2 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (downloads.isEmpty()) {
          item { PEmptyState(Icons.Outlined.Download, "Belum ada unduhan", "Unduhan selalu dicegat dan dihitung hash SHA-256.") }
        } else {
          items(downloads, key = { it.id }) { d ->
            PCard {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  PBadge(
                    text = d.status,
                    color = when (d.status) {
                      "SELESAI" -> MaterialTheme.colorScheme.primary
                      "DIBLOKIR", "GAGAL" -> PerisaiTokens.colors.danger
                      else -> PerisaiTokens.colors.warning
                    },
                  )
                  Text(d.fileName, style = MaterialTheme.typography.titleMedium)
                  Text("${d.mimeType} · ${d.sizeBytes} byte", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
                  if (d.sha256.isNotBlank()) {
                    Text("SHA-256: ${d.sha256}", style = MonoCaptionStyle, color = PerisaiTokens.colors.textMuted)
                  }
                }
                IconButton(onClick = { vm.deleteDownload(d) }) {
                  Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus unduhan", tint = PerisaiTokens.colors.danger)
                }
              }
            }
          }
        }
        item { Spacer(Modifier.height(16.dp)) }
      }
    }
  }

  if (showAddBm) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf("Umum") }
    AlertDialog(
      onDismissRequest = { showAddBm = false },
      title = { Text("Bookmark baru") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul") }, singleLine = true)
          OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL") }, placeholder = { Text("https://...") }, singleLine = true)
          OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Folder") }, singleLine = true)
        }
      },
      confirmButton = {
        TextButton(onClick = {
          if (url.isNotBlank()) {
            vm.addBookmark(title, if (url.startsWith("http")) url else "https://$url", folder)
            showAddBm = false
          }
        }) { Text("Simpan") }
      },
      dismissButton = { TextButton(onClick = { showAddBm = false }) { Text("Batal") } },
    )
  }
}
