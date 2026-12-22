package com.example.feature.tor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.R
import com.example.core.data.TorSecurityLevel
import com.example.core.engine.BrowserContainer
import com.example.core.network.ConnectionState
import com.example.core.network.NetworkMode
import com.example.core.ui.PAlertBox
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PCard
import com.example.core.ui.PInfoBox
import com.example.core.ui.PSectionHeader
import com.example.ui.theme.PerisaiTokens

@Composable
fun TorScreen(
  vm: PerisaiViewModel,
  modifier: Modifier = Modifier,
) {
  val prefs by vm.prefs.collectAsStateWithLifecycle()
  val connectionState by vm.connectionState.collectAsStateWithLifecycle()
  val lastCheck by vm.lastNetworkCheck.collectAsStateWithLifecycle()
  val torColor = PerisaiTokens.colors.tor
  val isTorMode = prefs.networkMode == NetworkMode.TOR

  LazyColumn(
    modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Banner using img_tor_bg
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, torColor.copy(alpha = 0.5f)),
      ) {
        Box(modifier = Modifier.fillMaxWidth()) {
          Image(
            painter = painterResource(id = R.drawable.img_tor_bg),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
          )
          Box(
            modifier = Modifier.matchParentSize().background(
              Brush.verticalGradient(listOf(PerisaiTokens.colors.bg.copy(alpha = 0.35f), PerisaiTokens.colors.bg.copy(alpha = 0.88f)))
            )
          )
          Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              PBadge(text = "TOR BETA", color = torColor, icon = Icons.Outlined.Security)
              PBadge(
                text = if (isTorMode) connectionState.label else "Nonaktif",
                color = if (isTorMode && connectionState == ConnectionState.SIAP) torColor else PerisaiTokens.colors.warning,
              )
            }
            Text("Mode Tor (via Orbot)", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
            Text(
              "Rute terisolasi SOCKS5 127.0.0.1:9050. Tanpa add-on pihak ketiga, tanpa DevTools, dan tanpa fallback langsung.",
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.82f),
            )
          }
        }
      }
    }

    item {
      PAlertBox(
        text = "Peringatan jujur: Mode ini belum setara Tor Browser desktop/resmi. Diperlukan Orbot berjalan lokal di perangkat Anda agar port 9050 aktif.",
      )
    }

    // Main controls
    item {
      PCard(borderColor = torColor.copy(alpha = 0.45f)) {
        Text("Status koneksi Tor", style = MaterialTheme.typography.titleMedium)
        if (isTorMode && lastCheck != null) {
          Text(lastCheck!!.message, style = MaterialTheme.typography.bodySmall, color = if (lastCheck!!.success) torColor else PerisaiTokens.colors.danger)
          if (lastCheck!!.exitIp.isNotBlank()) {
            Text("Exit IP terdeteksi: ${lastCheck!!.exitIp}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
          }
        } else {
          Text("Mode Tor belum diaktifkan atau belum diuji.", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PButton(
            text = if (isTorMode) "Uji ulang Tor" else "Aktifkan Tor",
            icon = Icons.Outlined.CheckCircle,
            onClick = { vm.setNetworkMode(NetworkMode.TOR) },
            modifier = Modifier.weight(1f),
            tag = "tor_enable_button",
          )
          if (isTorMode) {
            PButton(
              text = "Matikan",
              variant = PButtonVariant.SECONDARY,
              onClick = { vm.setNetworkMode(NetworkMode.DIRECT_DOH) },
            )
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PButton(
            text = "Identitas Baru",
            icon = Icons.Outlined.Autorenew,
            variant = PButtonVariant.SECONDARY,
            onClick = { vm.torNewIdentity() },
            modifier = Modifier.weight(1f),
            tag = "tor_new_identity_button",
          )
          PButton(
            text = "Check Tor",
            icon = Icons.Outlined.OpenInBrowser,
            variant = PButtonVariant.SECONDARY,
            onClick = { vm.createTab("https://check.torproject.org", BrowserContainer.TOR) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Security Level (T-05)
    item {
      PSectionHeader(title = "Level keamanan Tor (T-05)", subtitle = "Berlaku saat Mode Tor aktif")
      PCard {
        TorSecurityLevel.entries.forEach { lvl ->
          Row(
            modifier = Modifier.fillMaxWidth().clickable { vm.setTorSecurityLevel(lvl) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(selected = prefs.torSecurityLevel == lvl, onClick = { vm.setTorSecurityLevel(lvl) })
            Column(modifier = Modifier.weight(1f)) {
              Text(lvl.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              Text(lvl.description, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
            }
          }
        }
      }
    }

    // Bridges & Rules
    item {
      PInfoBox(
        "• Bridge (obfs4 / Snowflake): Atur di aplikasi Orbot agar ISP tidak melihat trafik Tor biasa.\n" +
        "• Membuka aplikasi eksternal dari tab Tor selalu meminta konfirmasi.\n" +
        "• Inspector/DevTools dimatikan total di mode Tor demi keamanan.",
      )
      Spacer(Modifier.height(16.dp))
    }
  }
}
