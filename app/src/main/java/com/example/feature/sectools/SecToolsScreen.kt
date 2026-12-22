package com.example.feature.sectools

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.PerisaiViewModel
import com.example.core.osint.HeaderAuditResult
import com.example.core.osint.HttpClientResponse
import com.example.core.osint.WifiHealthResult
import com.example.core.security.VaultCrypto
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PCard
import com.example.core.ui.PCodeBox
import com.example.core.ui.PInfoBox
import com.example.core.ui.copyToClipboard
import com.example.ui.theme.MonoBodyStyle
import com.example.ui.theme.PerisaiTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URLDecoder
import java.net.URLEncoder

@Composable
fun SecToolsScreen(
  vm: PerisaiViewModel,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val tabs = listOf("Header & TLS", "Encode & JWT", "HTTP Client", "Sandi & TOTP", "Cek WiFi")

  Column(modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg)) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
      Text("Alat Keamanan Siber", style = MaterialTheme.typography.titleLarge)
      Text("Untuk pengujian situs milik sendiri atau yang berizin.", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
    }
    PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 16.dp) {
      tabs.forEachIndexed { i, title -> Tab(selected = selectedTab == i, onClick = { selectedTab = i }, text = { Text(title) }) }
    }
    when (selectedTab) {
      0 -> HeaderTlsTab(vm)
      1 -> EncodeHashJwtTab()
      2 -> HttpRepeaterTab(vm)
      3 -> PasswordTotpTab()
      4 -> WifiCheckTab(vm)
    }
  }
}

@Composable
private fun HeaderTlsTab(vm: PerisaiViewModel) {
  val scope = rememberCoroutineScope()
  var url by remember { mutableStateOf("https://eff.org") }
  var isLoading by remember { mutableStateOf(false) }
  var result by remember { mutableStateOf<HeaderAuditResult?>(null) }
  var errText by remember { mutableStateOf("") }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    item {
      OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL target") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
    item {
      PButton("Analisis Header & TLS", icon = Icons.Outlined.Security, enabled = !isLoading, onClick = {
        isLoading = true; errText = ""
        scope.launch {
          val client = vm.buildActiveHttpClient().getOrElse {
            errText = it.message.orEmpty(); isLoading = false; return@launch
          }
          vm.osintService.inspectHeadersAndTls(url, client)
            .onSuccess { result = it }
            .onFailure { errText = "Gagal: ${it.message}" }
          isLoading = false
        }
      }, modifier = Modifier.fillMaxWidth())
    }
    if (isLoading) item { CircularProgressIndicator() }
    if (errText.isNotBlank()) item { PInfoBox(errText) }
    result?.let { r ->
      item {
        val color = when (r.grade) {
          "A", "B" -> MaterialTheme.colorScheme.primary
          "C" -> PerisaiTokens.colors.warning
          else -> PerisaiTokens.colors.danger
        }
        PCard(borderColor = color.copy(alpha = 0.6f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(r.grade, style = MaterialTheme.typography.displaySmall, color = color, fontWeight = FontWeight.Bold)
            Column(modifier = Modifier.weight(1f)) {
              Text("Skor keamanan: ${r.score}/100", style = MaterialTheme.typography.titleMedium)
              Text("HTTP ${r.statusCode} · ${r.url}", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
            }
          }
          r.findings.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
      }
      item { PCodeBox(r.cookiesAnalysis.joinToString("\n"), label = "Audit Set-Cookie") }
      item { PCodeBox(r.tlsInfo, label = "Sertifikat TLS (X.509)") }
      item { PCodeBox(r.rawHeaders, label = "Header HTTP Mentah") }
    }
  }
}

@Composable
private fun EncodeHashJwtTab() {
  var input by remember { mutableStateOf("") }
  var output by remember { mutableStateOf("") }
  var label by remember { mutableStateOf("Hasil") }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item {
      OutlinedTextField(
        value = input,
        onValueChange = { input = it },
        label = { Text("Teks / Token JWT") },
        minLines = 3,
        maxLines = 6,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          PButton("B64 Enc", onClick = { output = VaultCrypto.base64Encode(input); label = "Base64 Encode" }, modifier = Modifier.weight(1f))
          PButton("B64 Dec", variant = PButtonVariant.SECONDARY, onClick = { output = VaultCrypto.base64Decode(input).getOrElse { "Error: ${it.message}" }; label = "Base64 Decode" }, modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          PButton("URL Enc", variant = PButtonVariant.SECONDARY, onClick = { output = URLEncoder.encode(input, "UTF-8"); label = "URL Encode" }, modifier = Modifier.weight(1f))
          PButton("URL Dec", variant = PButtonVariant.SECONDARY, onClick = { output = runCatching { URLDecoder.decode(input, "UTF-8") }.getOrElse { "Error: ${it.message}" }; label = "URL Decode" }, modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          PButton("Hex Enc", variant = PButtonVariant.SECONDARY, onClick = { output = VaultCrypto.hexEncode(input); label = "Hex Encode" }, modifier = Modifier.weight(1f))
          PButton("Hex Dec", variant = PButtonVariant.SECONDARY, onClick = { output = VaultCrypto.hexDecode(input).getOrElse { "Error: ${it.message}" }; label = "Hex Decode" }, modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          PButton("SHA-256", variant = PButtonVariant.SECONDARY, onClick = { output = VaultCrypto.digest(input, "SHA-256"); label = "SHA-256" }, modifier = Modifier.weight(1f))
          PButton("SHA-512", variant = PButtonVariant.SECONDARY, onClick = { output = VaultCrypto.digest(input, "SHA-512"); label = "SHA-512" }, modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          PButton("MD5", variant = PButtonVariant.SECONDARY, onClick = { output = VaultCrypto.digest(input, "MD5"); label = "MD5" }, modifier = Modifier.weight(1f))
          PButton("Decode JWT", onClick = {
            output = VaultCrypto.decodeJwt(input).map { j ->
              buildString {
                if (j.warnings.isNotEmpty()) {
                  appendLine("PERINGATAN:")
                  j.warnings.forEach { appendLine("• $it") }
                  appendLine()
                }
                appendLine("HEADER (${j.algorithm}):\n${j.headerPretty}\n")
                appendLine("PAYLOAD:\n${j.payloadPretty}")
              }
            }.getOrElse { "JWT tidak valid: ${it.message}" }
            label = "JWT Decoded"
          }, modifier = Modifier.weight(1f))
        }
      }
    }
    if (output.isNotBlank()) item { PCodeBox(output, label = label) }
  }
}

@Composable
private fun HttpRepeaterTab(vm: PerisaiViewModel) {
  val scope = rememberCoroutineScope()
  var method by remember { mutableStateOf("GET") }
  var url by remember { mutableStateOf("https://httpbin.org/get") }
  var headers by remember { mutableStateOf("Accept: application/json\nUser-Agent: Nollus/1.3") }
  var body by remember { mutableStateOf("") }
  var isLoading by remember { mutableStateOf(false) }
  var response by remember { mutableStateOf<HttpClientResponse?>(null) }
  var err by remember { mutableStateOf("") }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("GET", "POST", "PUT", "DELETE", "HEAD").forEach { m ->
          FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
        }
      }
    }
    item { OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
    item { OutlinedTextField(value = headers, onValueChange = { headers = it }, label = { Text("Headers (Nama: Nilai)") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth()) }
    if (method == "POST" || method == "PUT") {
      item { OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Request Body") }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth()) }
    }
    item {
      PButton("Kirim Request", icon = Icons.Outlined.Send, enabled = !isLoading, onClick = {
        isLoading = true; err = ""
        scope.launch {
          val client = vm.buildActiveHttpClient().getOrElse { err = it.message.orEmpty(); isLoading = false; return@launch }
          vm.osintService.executeHttpRequest(method, url, headers, body, client)
            .onSuccess { response = it }
            .onFailure { err = "Gagal: ${it.message}" }
          isLoading = false
        }
      }, modifier = Modifier.fillMaxWidth())
    }
    if (isLoading) item { CircularProgressIndicator() }
    if (err.isNotBlank()) item { PInfoBox(err) }
    response?.let { r ->
      item {
        PBadge(text = "HTTP ${r.statusCode} ${r.statusText} · ${r.latencyMs} ms", color = if (r.statusCode in 200..299) MaterialTheme.colorScheme.primary else PerisaiTokens.colors.warning)
      }
      item { PCodeBox(r.headers, label = "Response Headers") }
      item { PCodeBox(r.body.ifBlank { "(body kosong)" }, label = "Response Body") }
    }
  }
}

@Composable
private fun PasswordTotpTab() {
  val context = LocalContext.current
  var length by remember { mutableFloatStateOf(20f) }
  var useSymbols by remember { mutableStateOf(true) }
  var generated by remember { mutableStateOf(VaultCrypto.generatePassword(20, true, true, true, true)) }
  var totpSecret by remember { mutableStateOf("") }
  var tick by remember { mutableIntStateOf(0) }

  LaunchedEffect(totpSecret) {
    while (totpSecret.isNotBlank()) {
      tick++
      delay(1000L)
    }
  }
  val totpResult = remember(totpSecret, tick) {
    if (totpSecret.isBlank()) null else VaultCrypto.computeTotp(totpSecret)
  }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    item {
      PCard {
        Text("Generator Sandi & Passphrase", style = MaterialTheme.typography.titleMedium)
        Text(generated.first, style = MonoBodyStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("Entropi estimasi: ${"%.1f".format(generated.second)} bit", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
        Text("Panjang: ${length.toInt()} karakter", style = MaterialTheme.typography.bodySmall)
        Slider(value = length, onValueChange = { length = it }, valueRange = 12f..40f)
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("Gunakan simbol", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
          Switch(checked = useSymbols, onCheckedChange = { useSymbols = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PButton("Sandi acak", icon = Icons.Outlined.Refresh, onClick = {
            generated = VaultCrypto.generatePassword(length.toInt(), true, true, true, useSymbols)
          }, modifier = Modifier.weight(1f))
          PButton("Passphrase", variant = PButtonVariant.SECONDARY, onClick = {
            generated = VaultCrypto.generatePassphrase(5)
          }, modifier = Modifier.weight(1f))
        }
        PButton("Salin hasil", icon = Icons.Outlined.ContentCopy, variant = PButtonVariant.TEXT, onClick = {
          copyToClipboard(context, "Nollus Password", generated.first)
        })
      }
    }
    item {
      PCard {
        Text("Generator TOTP (2FA RFC 6238)", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
          value = totpSecret,
          onValueChange = { totpSecret = it },
          label = { Text("Secret Base32") },
          placeholder = { Text("contoh: JBSWY3DPEHPK3PXP") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        totpResult?.onSuccess { res ->
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(res.code.chunked(3).joinToString(" "), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.weight(1f))
            Text("${res.remainingSeconds} dtk", style = MaterialTheme.typography.titleMedium, color = PerisaiTokens.colors.textMuted)
          }
          LinearProgressIndicator(progress = { res.remainingSeconds / 30f }, modifier = Modifier.fillMaxWidth())
          PButton("Salin kode TOTP", variant = PButtonVariant.SECONDARY, onClick = {
            copyToClipboard(context, "TOTP", res.code)
          }, modifier = Modifier.fillMaxWidth())
        }?.onFailure {
          Text(it.message ?: "Secret tidak valid", color = PerisaiTokens.colors.danger, style = MaterialTheme.typography.bodySmall)
        }
      }
    }
  }
}

@Composable
private fun WifiCheckTab(vm: PerisaiViewModel) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isLoading by remember { mutableStateOf(false) }
  var result by remember { mutableStateOf<WifiHealthResult?>(null) }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    item {
      PButton("Cek kesehatan jaringan & WiFi", icon = Icons.Outlined.Wifi, enabled = !isLoading, onClick = {
        isLoading = true
        scope.launch {
          val client = vm.buildActiveHttpClient().getOrElse {
            isLoading = false; return@launch
          }
          result = vm.osintService.checkWifiHealth(context, client)
          isLoading = false
        }
      }, modifier = Modifier.fillMaxWidth())
    }
    if (isLoading) item { CircularProgressIndicator() }
    result?.let { r ->
      item {
        PCard {
          Text("Transpor: ${r.transport}", style = MaterialTheme.typography.titleMedium)
          Text(r.summary, style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PBadge(text = if (r.isConnected) "Terhubung" else "Offline", color = if (r.isConnected) MaterialTheme.colorScheme.primary else PerisaiTokens.colors.danger)
            PBadge(text = if (r.hasCaptivePortal) "Captive Portal!" else "Tanpa portal", color = if (r.hasCaptivePortal) PerisaiTokens.colors.warning else MaterialTheme.colorScheme.primary)
          }
          Text("IP Publik: ${r.publicIp}", style = MonoBodyStyle)
          Text("DNS Lokal: ${r.dnsServers.joinToString(", ").ifBlank { "-" }}", style = MonoBodyStyle)
        }
      }
    }
  }
}
