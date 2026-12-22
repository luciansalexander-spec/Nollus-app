package com.example.feature.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.core.network.NetworkMode
import com.example.core.ui.PAlertBox
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PCard
import com.example.core.ui.PCodeBox
import com.example.core.ui.PEmptyState
import com.example.core.ui.copyToClipboard
import com.example.ui.theme.MonoCaptionStyle
import com.example.ui.theme.PerisaiTokens
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun InspectorScreen(
  vm: PerisaiViewModel,
  modifier: Modifier = Modifier,
) {
  val prefs by vm.prefs.collectAsStateWithLifecycle()
  val networkLogs by vm.networkLogs.collectAsStateWithLifecycle()
  val consoleLogs by vm.consoleLogs.collectAsStateWithLifecycle()
  val pageSource by vm.lastPageSource.collectAsStateWithLifecycle()
  val domDump by vm.lastDomDump.collectAsStateWithLifecycle()
  val storageDump by vm.lastStorageDump.collectAsStateWithLifecycle()

  val context = LocalContext.current
  var selectedTab by remember { mutableIntStateOf(0) }
  var jsInput by remember { mutableStateOf("document.title") }
  var sourceFilter by remember { mutableStateOf("") }

  Column(modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("DevTools & Inspector", style = MaterialTheme.typography.titleLarge)
        Text("Data hanya di RAM · Token disamarkan saat ditutup", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
      }
      IconButton(onClick = { vm.clearInspectorLogs() }) {
        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Bersihkan log")
      }
    }

    if (prefs.networkMode == NetworkMode.TOR) {
      PAlertBox(
        text = "Inspector dimatikan total di Mode Tor demi menjaga keamanan dan isolasi fingerprint.",
        isDanger = true,
        modifier = Modifier.padding(16.dp),
      )
      return@Column
    }

    val tabs = listOf("Network (${networkLogs.size})", "Console (${consoleLogs.size})", "Source", "DOM", "Storage")
    PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 16.dp) {
      tabs.forEachIndexed { i, title -> Tab(selected = selectedTab == i, onClick = { selectedTab = i }, text = { Text(title) }) }
    }

    when (selectedTab) {
      0 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PButton("Ekspor HAR JSON", variant = PButtonVariant.SECONDARY, onClick = {
              val entries = JSONArray()
              networkLogs.forEach { n ->
                entries.put(JSONObject().apply {
                  put("url", n.url)
                  put("method", n.method)
                  put("type", n.resourceType)
                  put("blocked", n.blocked)
                  put("reason", n.reason)
                })
              }
              val har = JSONObject().put("log", JSONObject().put("version", "1.2").put("entries", entries)).toString(2)
              copyToClipboard(context, "Nollus HAR", har)
            }, modifier = Modifier.weight(1f))
          }
        }
        if (networkLogs.isEmpty()) {
          item { PEmptyState(Icons.Outlined.Code, "Belum ada trafik tercatat", "Buka halaman web di tab Browser untuk menangkap request.") }
        } else {
          items(networkLogs, key = { it.id }) { log ->
            PCard {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PBadge(
                  text = if (log.blocked) "DIBLOKIR" else log.resourceType.uppercase(),
                  color = if (log.blocked) PerisaiTokens.colors.danger else MaterialTheme.colorScheme.primary,
                )
                Text(log.reason, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
              }
              Text(log.url, style = MonoCaptionStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }

      1 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = jsInput,
              onValueChange = { jsInput = it },
              label = { Text("Evaluasi JavaScript") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            PButton("Jalankan", icon = Icons.Outlined.PlayArrow, onClick = {
              vm.addConsoleLog("INPUT", jsInput, "user")
              vm.sendJsCommand(jsInput)
            })
          }
        }
        if (consoleLogs.isEmpty()) {
          item { PEmptyState(Icons.Outlined.Code, "Console kosong", "Log JavaScript dari tab aktif akan muncul di sini.") }
        } else {
          items(consoleLogs, key = { it.id }) { c ->
            PCard {
              PBadge(
                text = c.level,
                color = when {
                  c.level.contains("ERROR", true) -> PerisaiTokens.colors.danger
                  c.level.contains("WARN", true) -> PerisaiTokens.colors.warning
                  else -> MaterialTheme.colorScheme.primary
                },
              )
              Text(c.message, style = MonoCaptionStyle)
            }
          }
        }
      }

      2 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PButton("Ambil Source HTML", icon = Icons.Outlined.Refresh, onClick = {
              vm.sendJsCommand("document.documentElement.outerHTML")
            }, modifier = Modifier.weight(1f))
          }
        }
        item {
          OutlinedTextField(value = sourceFilter, onValueChange = { sourceFilter = it }, label = { Text("Cari di source") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        item {
          val shown = if (sourceFilter.isBlank()) pageSource else {
            pageSource.lines().filter { it.contains(sourceFilter, true) }.joinToString("\n")
          }
          PCodeBox(shown.ifBlank { "Tekan 'Ambil Source HTML' saat halaman web terbuka." }.take(12000), label = "HTML Source")
        }
      }

      3 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
          PButton("Inspeksi DOM Ringkas", icon = Icons.Outlined.Refresh, onClick = {
            vm.sendJsCommand(
              """
              (function(){
                var m = '/*__PERISAI_DOM__*/';
                var els = Array.from(document.querySelectorAll('a,button,input,form,script,img,h1,h2')).slice(0,80);
                return m + 'Total elemen inti: ' + els.length + '\n' + els.map(function(e){
                  return '<' + e.tagName.toLowerCase() + (e.id ? ' #' + e.id : '') + (e.className && typeof e.className==='string' ? ' .' + e.className.trim().split(/\s+/).slice(0,2).join('.') : '') + '> ' + (e.innerText || e.src || e.href || '').slice(0,40);
                }).join('\n');
              })();
              """.trimIndent()
            )
          }, modifier = Modifier.fillMaxWidth())
        }
        item {
          PCodeBox(domDump.ifBlank { "Tekan 'Inspeksi DOM Ringkas' saat tab web aktif." }, label = "DOM Explorer")
        }
      }

      4 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
          PButton("Baca Storage & Cookie", icon = Icons.Outlined.Refresh, onClick = {
            vm.sendJsCommand(
              """
              (function(){
                var tag = '__PERISAI_STORAGE__';
                var ls = Object.keys(localStorage||{}).map(function(k){return k+'='+String(localStorage.getItem(k)).slice(0,60);});
                var ss = Object.keys(sessionStorage||{}).map(function(k){return k+'='+String(sessionStorage.getItem(k)).slice(0,60);});
                return tag + '\n[localStorage ('+ls.length+')]\n' + ls.join('\n') + '\n\n[sessionStorage ('+ss.length+')]\n' + ss.join('\n') + '\n\n[document.cookie]\n' + (document.cookie || '(kosong)');
              })();
              """.trimIndent()
            )
          }, modifier = Modifier.fillMaxWidth())
        }
        item {
          PCodeBox(storageDump.replace("__PERISAI_STORAGE__", "").trim().ifBlank { "Tekan 'Baca Storage & Cookie' saat halaman terbuka." }, label = "Storage & Cookies")
        }
      }
    }
  }
}
