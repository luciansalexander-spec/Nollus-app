package com.example.feature.tabs

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.core.engine.BrowserContainer
import com.example.core.privacy.PrivacyFilterEngine
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PCard
import com.example.core.ui.PEmptyState
import com.example.ui.theme.PerisaiTokens

@Composable
fun TabsScreen(
  vm: PerisaiViewModel,
  modifier: Modifier = Modifier,
) {
  val tabs by vm.tabs.collectAsStateWithLifecycle()
  val activeTabId by vm.activeTabId.collectAsStateWithLifecycle()
  val memory by vm.memorySnapshot.collectAsStateWithLifecycle()

  var selectedContainer by remember { mutableStateOf<BrowserContainer?>(null) }
  var searchQuery by remember { mutableStateOf("") }

  val filtered = remember(tabs, selectedContainer, searchQuery) {
    tabs.filter { tab ->
      val cOk = selectedContainer == null || tab.container == selectedContainer
      val qOk = searchQuery.isBlank() || tab.title.contains(searchQuery, true) || tab.url.contains(searchQuery, true)
      cOk && qOk
    }
  }

  Column(modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg)) {
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Tab & Container", style = MaterialTheme.typography.titleLarge)
            Text("${tabs.size} tab terbuka · Cookie dipisah per container", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          }
          if (vm.hasRecentlyClosed) {
            IconButton(onClick = { vm.reopenLastClosedTab() }) {
              Icon(Icons.Outlined.Restore, contentDescription = "Buka lagi tab tertutup")
            }
          }
        }
      }

      // Memory Card (M-01, M-03)
      item {
        PCard {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
              Text("RAM Proses: ${memory.appPssMb} MB PSS", style = MaterialTheme.typography.titleMedium)
              Text(
                "Tersedia di perangkat: ${memory.deviceAvailMb} / ${memory.deviceTotalMb} MB",
                style = MaterialTheme.typography.bodySmall,
                color = PerisaiTokens.colors.textMuted,
              )
            }
            PButton(
              text = "Tidurkan",
              icon = Icons.Outlined.Bedtime,
              variant = PButtonVariant.SECONDARY,
              onClick = { vm.suspendInactiveTabs() },
              tag = "tabs_suspend_button",
            )
          }
        }
      }

      // Quick create tabs
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PButton("Normal", icon = Icons.Outlined.Add, onClick = { vm.createTab(container = BrowserContainer.PERSONAL) }, modifier = Modifier.weight(1f))
          PButton("Privat", icon = Icons.Outlined.VisibilityOff, variant = PButtonVariant.SECONDARY, onClick = { vm.createTab(container = BrowserContainer.PRIVATE) }, modifier = Modifier.weight(1f))
          PButton("Tor", icon = Icons.Outlined.Security, variant = PButtonVariant.SECONDARY, onClick = { vm.createTab(container = BrowserContainer.TOR) }, modifier = Modifier.weight(1f))
        }
      }

      // Search & container filter
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Cari tab...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("tabs_search_input"),
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = selectedContainer == null,
              onClick = { selectedContainer = null },
              label = { Text("Semua (${tabs.size})") },
              modifier = Modifier.heightIn(min = 48.dp),
            )
            BrowserContainer.entries.forEach { c ->
              val count = tabs.count { it.container == c }
              FilterChip(
                selected = selectedContainer == c,
                onClick = { selectedContainer = c },
                label = { Text("${c.label} ($count)") },
                modifier = Modifier.heightIn(min = 48.dp),
              )
            }
          }
        }
      }

      if (filtered.isEmpty()) {
        item {
          PEmptyState(
            icon = Icons.Outlined.Tab,
            title = "Tidak ada tab",
            description = "Coba hapus filter atau buat tab baru.",
          )
        }
      } else {
        items(filtered, key = { it.id }) { tab ->
          val isActive = tab.id == activeTabId
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .clickable { vm.selectTab(tab.id) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
              width = if (isActive) 2.dp else 1.dp,
              color = if (isActive) tab.container.color else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
            ),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(tab.container.color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  tab.title.take(1).uppercase().ifBlank { "B" },
                  style = MaterialTheme.typography.titleMedium,
                  color = tab.container.color,
                  fontWeight = FontWeight.Bold,
                )
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  tab.title.ifBlank { "Beranda" },
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  PrivacyFilterEngine.extractOriginHost(tab.url).ifBlank { "halaman internal" },
                  style = MaterialTheme.typography.bodySmall,
                  color = PerisaiTokens.colors.textMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  PBadge(text = tab.container.label, color = tab.container.color)
                  if (tab.isSuspended) PBadge(text = "Tidur", color = PerisaiTokens.colors.warning)
                  if (tab.container.isEphemeral) PBadge(text = "Tanpa jejak", color = tab.container.color)
                }
              }
              IconButton(
                onClick = { vm.closeTab(tab.id) },
                modifier = Modifier.testTag("close_tab_${tab.id}"),
              ) {
                Icon(Icons.Outlined.Close, contentDescription = "Tutup tab")
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }
}
