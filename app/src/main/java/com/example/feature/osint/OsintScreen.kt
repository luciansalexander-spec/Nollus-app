package com.example.feature.osint

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PerisaiViewModel
import com.example.core.osint.ExifResult
import com.example.core.ui.PBadge
import com.example.core.ui.PButton
import com.example.core.ui.PButtonVariant
import com.example.core.ui.PCard
import com.example.core.ui.PCodeBox
import com.example.core.ui.PEmptyState
import com.example.core.ui.PInfoBox
import com.example.ui.theme.MonoCaptionStyle
import com.example.ui.theme.PerisaiTokens
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun OsintScreen(
  vm: PerisaiViewModel,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val tabs = listOf("Domain", "IP / ASN", "EXIF Foto", "Kasus")
  val prefs by vm.prefs.collectAsStateWithLifecycle()

  Column(modifier = modifier.fillMaxSize().background(PerisaiTokens.colors.bg)) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Toolkit OSINT (Pasif)", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        PBadge(text = prefs.networkMode.shortLabel)
      }
      Text(
        "Hanya riset pasif — tanpa port scanning atau eksploitasi. Mengikuti rute jaringan aktif.",
        style = MaterialTheme.typography.bodySmall,
        color = PerisaiTokens.colors.textMuted,
      )
    }

    PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 16.dp) {
      tabs.forEachIndexed { i, title ->
        Tab(selected = selectedTab == i, onClick = { selectedTab = i }, text = { Text(title) })
      }
    }

    when (selectedTab) {
      0 -> DomainOsintTab(vm)
      1 -> IpAsnTab(vm)
      2 -> ExifTab(vm)
      3 -> CasesTab(vm)
    }
  }
}

@Composable
private fun DomainOsintTab(vm: PerisaiViewModel) {
  val scope = rememberCoroutineScope()
  var domain by remember { mutableStateOf("") }
  var dnsType by remember { mutableStateOf("A") }
  var isLoading by remember { mutableStateOf(false) }
  var output by remember { mutableStateOf("") }
  var lastService by remember { mutableStateOf("") }

  fun runQuery(serviceName: String, action: suspend () -> Result<String>) {
    if (domain.isBlank()) return
    isLoading = true
    lastService = serviceName
    scope.launch {
      val res = action()
      output = res.getOrElse { "Gagal: ${it.message}" }
      isLoading = false
    }
  }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      PInfoBox("Query akan dikirim ke layanan publik (rdap.org, DoH resolver, crt.sh, atau archive.org) melalui rute jaringan aktif Anda.")
    }
    item {
      OutlinedTextField(
        value = domain,
        onValueChange = { domain = it },
        label = { Text("Domain target") },
        placeholder = { Text("contoh: eff.org") },
        leadingIcon = { Icon(Icons.Outlined.Public, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("osint_domain_input"),
      )
    }
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("A", "AAAA", "MX", "NS", "TXT", "CNAME").forEach { t ->
          FilterChip(selected = dnsType == t, onClick = { dnsType = t }, label = { Text(t) })
        }
      }
    }
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PButton("DNS ($dnsType)", onClick = {
            runQuery("DoH ${vm.activeDohProvider().label}") {
              val client = vm.buildActiveHttpClient().getOrElse { return@runQuery Result.failure(it) }
              vm.osintService.dnsLookup(domain, dnsType, vm.activeDohProvider(), client)
            }
          }, modifier = Modifier.weight(1f), enabled = !isLoading)
          PButton("RDAP / WHOIS", variant = PButtonVariant.SECONDARY, onClick = {
            runQuery("rdap.org") {
              val client = vm.buildActiveHttpClient().getOrElse { return@runQuery Result.failure(it) }
              vm.osintService.rdapLookup(domain, client)
            }
          }, modifier = Modifier.weight(1f), enabled = !isLoading)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PButton("Subdomain (CT)", variant = PButtonVariant.SECONDARY, onClick = {
            runQuery("crt.sh") {
              val client = vm.buildActiveHttpClient().getOrElse { return@runQuery Result.failure(it) }
              vm.osintService.certTransparencyLookup(domain, client)
            }
          }, modifier = Modifier.weight(1f), enabled = !isLoading)
          PButton("Wayback", variant = PButtonVariant.SECONDARY, onClick = {
            runQuery("archive.org") {
              val client = vm.buildActiveHttpClient().getOrElse { return@runQuery Result.failure(it) }
              vm.osintService.waybackLookup(domain, client)
            }
          }, modifier = Modifier.weight(1f), enabled = !isLoading)
        }
      }
    }
    if (isLoading) {
      item {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          CircularProgressIndicator()
          Text("Mengambil data dari $lastService...", style = MaterialTheme.typography.bodySmall)
        }
      }
    }
    if (output.isNotBlank()) {
      item { PCodeBox(output, label = "Hasil · $lastService") }
    }
  }
}

@Composable
private fun IpAsnTab(vm: PerisaiViewModel) {
  val scope = rememberCoroutineScope()
  var target by remember { mutableStateOf("") }
  var isLoading by remember { mutableStateOf(false) }
  var output by remember { mutableStateOf("") }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    item {
      PInfoBox("Layanan penerima query: ipwho.is (melalui rute aktif). Kosongkan kolom untuk melihat info IP keluar Anda sendiri.")
    }
    item {
      OutlinedTextField(
        value = target,
        onValueChange = { target = it },
        label = { Text("IP atau hostname") },
        placeholder = { Text("1.1.1.1 atau kosong = IP Anda") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    item {
      PButton("Cek IP / ASN", icon = Icons.Outlined.Radar, enabled = !isLoading, onClick = {
        isLoading = true
        scope.launch {
          val client = vm.buildActiveHttpClient().getOrElse {
            output = "Gagal: ${it.message}"; isLoading = false; return@launch
          }
          output = vm.osintService.ipAsnLookup(target, client).getOrElse { "Gagal: ${it.message}" }
          isLoading = false
        }
      }, modifier = Modifier.fillMaxWidth())
    }
    if (isLoading) item { CircularProgressIndicator() }
    if (output.isNotBlank()) item { PCodeBox(output, label = "IP / ASN (ipwho.is)") }
  }
}

@Composable
private fun ExifTab(vm: PerisaiViewModel) {
  val context = LocalContext.current
  var rawBytes by remember { mutableStateOf<ByteArray?>(null) }
  var cleanedBytes by remember { mutableStateOf<ByteArray?>(null) }
  var exifResult by remember { mutableStateOf<ExifResult?>(null) }

  val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
      }.getOrNull()?.let { bytes ->
        rawBytes = bytes
        cleanedBytes = null
        exifResult = vm.osintService.inspectExifBytes(bytes)
      }
    }
  }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    item {
      PInfoBox("Pemrosesan EXIF 100% lokal di perangkat tanpa upload. Menggunakan Android Photo Picker tanpa izin penyimpanan luas.")
    }
    item {
      PButton(
        text = "Pilih foto untuk diperiksa",
        icon = Icons.Outlined.ImageSearch,
        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        modifier = Modifier.fillMaxWidth(),
      )
    }
    exifResult?.let { res ->
      item {
        PCard {
          Text(res.summary, style = MaterialTheme.typography.titleMedium)
          Text("Ukuran: ${res.fileSizeBytes} byte · JPEG: ${if (res.isJpeg) "Ya" else "Tidak"}", style = MaterialTheme.typography.bodySmall, color = PerisaiTokens.colors.textMuted)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PBadge(text = if (res.hasExifApp1) "Ada EXIF" else "Bebas EXIF", color = if (res.hasExifApp1) PerisaiTokens.colors.warning else MaterialTheme.colorScheme.primary)
            if (res.hasGpsTag) PBadge(text = "Indikasi GPS/XMP", color = PerisaiTokens.colors.danger)
          }
          Text("SHA-256: ${res.sha256.take(32)}...", style = MonoCaptionStyle, color = PerisaiTokens.colors.textMuted)
          if (res.isJpeg && rawBytes != null) {
            PButton(
              text = "Hapus EXIF/XMP/IPTC (lossless)",
              icon = Icons.Outlined.CleaningServices,
              onClick = {
                val stripped = vm.osintService.stripJpegMetadata(rawBytes!!)
                cleanedBytes = stripped
                exifResult = vm.osintService.inspectExifBytes(stripped)
                val outFile = File(context.cacheDir, "perisai_clean_${System.currentTimeMillis()}.jpg")
                outFile.writeBytes(stripped)
                vm.showMessage("Metadata dihapus! Ukuran baru: ${stripped.size} byte (${outFile.name}).")
              },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
      if (res.segments.isNotEmpty()) {
        item { PCodeBox(res.segments.joinToString("\n"), label = "Segmen JPEG") }
      }
      cleanedBytes?.let {
        item { PInfoBox("File bersih tersimpan di cache privat aplikasi. Foto asli Anda tidak diubah.") }
      }
    }
  }
}

@Composable
private fun CasesTab(vm: PerisaiViewModel) {
  val context = LocalContext.current
  val cases by vm.cases.collectAsStateWithLifecycle()
  var showDialog by remember { mutableStateOf(false) }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    item {
      PButton("Buat kasus baru", icon = Icons.Outlined.Add, onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth())
    }
    if (cases.isEmpty()) {
      item {
        PEmptyState(
          icon = Icons.Outlined.Radar,
          title = "Belum ada kasus OSINT",
          description = "Catat target, temuan, dan hash bukti SHA-256 secara lokal.",
        )
      }
    } else {
      items(cases, key = { it.id }) { c ->
        PCard {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(c.name, style = MaterialTheme.typography.titleMedium)
              if (c.target.isNotBlank()) Text("Target: ${c.target}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = {
              val report = "Kasus: ${c.name}\nTarget: ${c.target}\nCatatan:\n${c.notes}\nBukti:\n${c.evidenceText}\nSHA-256: ${c.evidenceHash}"
              val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, report) }
              context.startActivity(Intent.createChooser(intent, "Ekspor Kasus"))
            }) { Icon(Icons.Outlined.Share, contentDescription = "Ekspor") }
            IconButton(onClick = { vm.deleteCase(c) }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus", tint = PerisaiTokens.colors.danger) }
          }
          if (c.notes.isNotBlank()) Text(c.notes, style = MaterialTheme.typography.bodySmall)
          if (c.evidenceText.isNotBlank()) PCodeBox(c.evidenceText, label = "Bukti")
          Text("SHA-256: ${c.evidenceHash}", style = MonoCaptionStyle, color = PerisaiTokens.colors.textMuted)
        }
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }

  if (showDialog) {
    var name by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var evidence by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showDialog = false },
      title = { Text("Kasus OSINT baru") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama kasus") }, singleLine = true)
          OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Target (domain/IP)") }, singleLine = true)
          OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan") }, maxLines = 3)
          OutlinedTextField(value = evidence, onValueChange = { evidence = it }, label = { Text("Bukti / log mentah") }, maxLines = 4)
        }
      },
      confirmButton = {
        TextButton(onClick = {
          if (name.isNotBlank()) {
            vm.saveCase(name.trim(), target.trim(), notes.trim(), evidence.trim())
            showDialog = false
          }
        }) { Text("Simpan") }
      },
      dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Batal") } },
    )
  }
}
