package com.example.feature.features

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.core.features.BrowserPreset
import com.example.core.features.FeatureCategory
import com.example.core.features.FeatureRegistry
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PCard
import com.example.core.ui.PInfoBox
import com.example.ui.theme.PerisaiTokens

@Composable
fun FeaturesScreen(
  vm: PerisaiViewModel,
  modifier: Modifier = Modifier,
) {
  val prefs by vm.prefs.collectAsStateWithLifecycle()
  var query by remember { mutableStateOf("") }
  var selectedCat by remember { mutableStateOf<FeatureCategory?>(null) }

  val filtered = remember(query, selectedCat) {
    FeatureRegistry.all.filter { spec ->
      val catOk = selectedCat == null || spec.category == selectedCat
      val qOk = query.isBlank() || spec.title.contains(query, true) || spec.description.contains(query, true)
      catOk && qOk
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Semua Fitur", style = MaterialTheme.typography.titleLarge)
          Text("Aturan bebas: nyalakan/matikan fitur apa pun (${FeatureRegistry.all.size} modul)", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
        }
        PButton("Reset", variant = PButtonVariant.TEXT, icon = Icons.Outlined.RestartAlt, onClick = { vm.resetAllFeatures() })
      }
    }

    item {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Cari fitur...") },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("features_search_input"),
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(selected = selectedCat == null, onClick = { selectedCat = null }, label = { Text("Semua") }, modifier = Modifier.heightIn(min = 48.dp))
        FeatureCategory.entries.forEach { cat ->
          FilterChip(selected = selectedCat == cat, onClick = { selectedCat = cat }, label = { Text(cat.label) }, modifier = Modifier.heightIn(min = 48.dp))
        }
      }
    }

    item {
      PInfoBox("Preset aktif: ${prefs.preset.label}. Urutan prioritas: aturan situs > preset > global > default.")
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        BrowserPreset.entries.forEach { p ->
          FilterChip(selected = prefs.preset == p, onClick = { vm.applyPreset(p) }, label = { Text(p.label) })
        }
      }
    }

    items(filtered, key = { it.id }) { spec ->
      val enabled = prefs.features[spec.id] ?: spec.defaultEnabled
      val isModified = enabled != spec.defaultEnabled
      PCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              Text(spec.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
            }
            Text(spec.description, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              PBadge(text = spec.category.label)
              if (spec.isProtection && !enabled) PBadge(text = "Proteksi mati", color = PerisaiTokens.colors.warning)
              if (isModified) PBadge(text = "Diubah", color = PerisaiTokens.colors.warning)
            }
          }
          if (isModified) {
            IconButton(onClick = { vm.resetFeature(spec.id) }) {
              Icon(Icons.Outlined.RestartAlt, contentDescription = "Reset fitur ke default")
            }
          }
          Switch(
            checked = enabled,
            onCheckedChange = { vm.setFeature(spec.id, it) },
            modifier = Modifier.testTag("feature_toggle_${spec.id}"),
          )
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}
