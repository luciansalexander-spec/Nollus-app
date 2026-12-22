# Design Document: Perisai Browser v1.3

## 1. Arsitektur

```mermaid
flowchart TD
  subgraph Utama[Proses utama]
    UI[Compose UI] --> Domain[Use case]
    Domain --> Gecko[GeckoView: profil normal]
    Domain --> Data[Room + SQLCipher]
    Domain --> FFI[UniFFI]
  end
  subgraph TorP[Proses :tor]
    TUI[Activity Tor] --> TG[GeckoView: profil Tor]
    TG --> Arti[Arti SOCKS 127.0.0.1]
  end
  FFI --> Rust[Rust: osint, vault, netcheck]
  UI --> TUI
  Gecko --> Net[Langsung+DoH atau Proxy]
  Arti --> Onion[Jaringan Tor]
```

Pola: MVI satu arah, Hilt untuk DI, Coroutines/Flow. Dua runtime di proses terpisah adalah **hipotesis yang wajib dibuktikan di M0**. Kalau gagal, alternatifnya APK Tor terpisah.

## 2. Struktur repo
```
app/                 navigasi, DI
feature/             browser, tabs, shield, extensions, network, tor, osint, sync, settings
core/engine/         pembungkus GeckoView
core/network/        profil proxy, kill switch
core/privacy/        kebijakan per situs
core/data/           database, preferensi
core/ui/             tema, komponen
rust/arti-bridge/    Tor
rust/osint/          RDAP, DNS, CT, EXIF
rust/vault/          enkripsi sandi dan sync
rust/netcheck/       uji proxy
server/sync/         server sync (M5)
docs/                prd, design, ADR
```
Aturan dependensi: `feature` boleh memakai `core`, tidak boleh saling memakai. Hanya `core/engine` yang mengimpor GeckoView.

## 3. Integrasi engine
| Kebutuhan | Komponen GeckoView |
|---|---|
| Runtime dan setting | `GeckoRuntime`, `GeckoRuntimeSettings` |
| Tab | `GeckoSession` |
| Navigasi, izin, unduhan | Delegate pada session |
| Tracking protection | `ContentBlocking` |
| Add-on | `WebExtensionController` |
| Tab privat / container | Setting private mode dan context ID |

## 4. Antarmuka Rust (rancangan)
```
tor.start(state_dir) -> stream<BootstrapStatus>
tor.socks_port() -> u16
tor.new_identity()
tor.stop()
osint.rdap(domain, via: NetworkRoute) -> RdapResult
osint.dns(domain, type, via) -> [Record]
osint.certs(domain, via) -> [Cert]
exif.read(fd) / exif.strip(fd)
vault.unlock(wrapped_key) / seal(data) / open(blob)
netcheck.test(profile) -> Latency, ExitIp
```
Semua mengembalikan error bertipe, tidak boleh panic lintas FFI. OSINT wajib mengikuti rute jaringan aktif.

## 5. Model data
| Tabel | Kolom inti |
|---|---|
| tabs | id, url, title, container_id, last_access |
| history | id, url, title, visited_at |
| bookmarks | id, parent_id, title, url, position |
| downloads | id, url, path, status, sha256 |
| site_policy | origin, shield_level, permissions |
| proxy_profile | id, type, host, port, secret_ref |
| credentials | id, origin, username, sealed_blob |
| cases | id, name, notes, evidence_hash |

Tab privat dan Tor tidak pernah ditulis ke disk. Kunci database dibungkus Android Keystore.

## 6. Jaringan
State koneksi: `Mati → Menyambung → Siap → Gagal`. Request hanya boleh keluar saat `Siap` atau di mode langsung.

- Proxy/Tor: remote DNS, DoH lokal mati di Tor, WebRTC non-proxy diblokir, prefetch mati.
- Fail-closed: status `Gagal` menampilkan halaman error, tanpa fallback.
- Semua trafik aplikasi sendiri (update filter, add-on, favicon, OSINT) ikut rute aktif.
- Unduhan lewat proxy/Tor tidak boleh memakai DownloadManager sistem.
- Cara set proxy (pref Gecko atau WebExtension `proxy` API) diputuskan di M0.

## 7. Tor
- Tanpa add-on pihak ketiga dan tanpa kustomisasi fingerprint di mode Tor.
- Aktifkan resist fingerprinting dan letterboxing jika didukung.
- New Identity: hapus semua state, tutup tab, ganti circuit.
- Safest: JavaScript mati. Safer: fitur berisiko dibatasi.
- Banner beta: “Tidak setara Tor Browser”.
- Membuka app eksternal dari mode Tor selalu minta konfirmasi.

## 8. Model ancaman
| Ancaman | Kontrol | Sisa risiko |
|---|---|---|
| Tracker/iklan | uBlock, partisi cookie | First-party tracking |
| Fingerprinting | RFP, seragam di Tor | Tidak bisa nol |
| MITM | HTTPS-only | CA jahat |
| Bocor IP | Fail-closed, uji capture | Bug engine |
| Exploit engine | Patch cepat | Zero-day |
| HP hilang | Enkripsi, biometrik | HP ter-root |
| Add-on jahat | Tanda tangan, tampilkan izin | Izin luas disetujui pengguna |
| App lain | Minimal exported, validasi intent | |
| Supply chain | Versi dikunci, `cargo audit`, verifikasi dependensi Gradle | Upstream disusupi |
| Server sync bocor | E2E, server hanya simpan ciphertext | Metadata |

Kriptografi memakai library teraudit (Argon2id untuk turunan kunci, XChaCha20-Poly1305 untuk enkripsi). Tidak ada algoritma buatan sendiri.

## 9. Performa dan kompatibilitas
- Lazy load Arti dan OSINT; tidurkan tab lama.
- Baseline Profile, R8, APK per ABI, Rust LTO dan strip.
- JavaScript tetap aktif di Standar.
- Tingkat: Standar, Ketat (boleh merusak situs, ada peringatan), Mati per situs.
- Tombol “Laporkan situs rusak” membuat laporan lokal yang dikirim manual.

## 10. UI/UX: Aturan Desain

### 10.1 Prinsip
0. Setup bebas: semua fitur tambahan bisa nyala/mati.
1. Konten web nomor satu; chrome browser sekecil mungkin.
2. Satu layar, satu aksi utama.
3. Status keamanan selalu terlihat dan jujur.
4. Semua bisa dijangkau satu tangan.
5. Kustomisasi bebas, tapi selalu ada tombol reset.

### 10.2 Warna
| Token | Gelap | Terang | Pakai untuk |
|---|---|---|---|
| bg | #0F1216 | #FAFAFA | Latar layar |
| surface | #1A1F26 | #FFFFFF | Card, sheet |
| surface-2 | #242B34 | #F0F2F5 | Input, box di dalam card |
| outline | #343D49 | #D8DDE3 | Garis pemisah |
| text | #E8ECF1 | #14181D | Teks utama |
| text-muted | #9AA5B1 | #55606C | Teks pendukung |
| accent | #2DD4BF | #0F766E | Aksi utama |
| on-accent | #06201C | #FFFFFF | Teks di atas accent |
| tor | #A78BFA | #6D28D9 | Mode Tor |
| warning | #FBBF24 | #92400E | Peringatan |
| danger | #F87171 | #B91C1C | Bahaya, hapus |

Tambahan: tema AMOLED (bg #000000) dan warna dinamis Android. Dilarang hex langsung di komponen; selalu lewat token.

### 10.3 Teks
Font: sistem (Roboto). Monospace hanya untuk URL detail, kode, dan log.

| Gaya | Ukuran/tinggi baris (sp) | Bobot |
|---|---|---|
| display | 32/40 | 700 |
| title | 22/28 | 600 |
| subtitle | 16/24 | 600 |
| body | 16/24 | 400 |
| label | 14/20 | 500 |
| caption | 12/16 | 400 |

Maksimal 3 gaya per card. Rata kiri. Huruf kapital di awal kalimat saja. Domain ditebalkan, sisa URL muted. Domain tidak boleh terpotong dari ujung kanan (anti-phishing).

### 10.4 Spasi, bentuk, gerak
- Spasi: 4, 8, 12, 16, 24, 32, 48 dp. Margin layar 16dp.
- Radius: chip 8, input 12, card 16, sheet 24, tombol pill.
- Elevasi: 0 (rata), 1 (card), 2 (sheet/dialog). Gelap: beda warna surface, bukan bayangan.
- Animasi: 150ms (tekan), 250ms (pindah), mati jika “kurangi animasi” atau mode Hemat.

### 10.5 Layout
| Lebar | Kolom | Navigasi |
|---|---|---|
| < 600dp | 4 | Toolbar bawah |
| 600–839dp | 8 | Tab strip atas |
| ≥ 840dp | 12 | Tab strip + sidebar |

Lebar teks maksimal 600dp. Hormati safe area, keyboard, dan gestur sistem.

### 10.6 Komponen
**Hero (hanya di Beranda)**
- Isi: logo kecil, search box besar, status mode, ringkasan “iklan diblokir”.
- Tinggi maksimal 40% layar; mengecil saat scroll atau keyboard muncul.
- Latar gradien halus atau wallpaper dengan lapisan gelap. Tanpa video.

**Card**
- Padding 16, radius 16, jarak antar card 12.
- Susunan: ikon + judul, isi, satu aksi. Tidak ada card di dalam card.
- Varian: statistik, pintasan, hasil OSINT, profil proxy.

**Box / container**
- Info box: surface-2, ikon, teks maksimal 2 baris.
- Warning/danger box: garis kiri 4dp berwarna, ikon, teks, aksi.
- Code box: monospace, scroll horizontal, tombol salin.

**Tombol**
| Jenis | Pakai |
|---|---|
| Primary | Satu per layar |
| Secondary (outline) | Alternatif |
| Text | Aksi ringan |
| Danger | Hapus, panic; selalu konfirmasi kecuali panic |

**Lainnya**
- Address bar: tinggi 48, ikon perisai kiri, muat ulang kanan.
- Tab card: thumbnail, favicon, judul 1 baris, tombol tutup 48dp.
- List item: minimal 56, ikon 24, judul + keterangan.
- Bottom sheet untuk menu dan Panel Perisai; dialog hanya untuk keputusan penting.
- Input: label selalu terlihat, error di bawah field.
- Toggle untuk efek langsung; chip untuk filter; snackbar untuk undo.

### 10.7 Wireframe
```
BERANDA                    BROWSER
┌─────────────────────┐    ┌─────────────────────┐
│ [mode]       [menu] │    │                     │
│       HERO          │    │     Halaman web     │
│ [  Cari atau URL  ] │    │                     │
│ [Stat] [Stat]       │    ├─────────────────────┤
│ Pintasan  □ □ □ □   │    │[🛡 domain.com    ⟳]│
│ [Card aktivitas]    │    │ ←   →   ＋  [3]  ⋮  │
└─────────────────────┘    └─────────────────────┘
JARINGAN
┌─────────────────────┐
│ (Langsung|Proxy|Tor)│
│ [Card status + IP]  │
│ [Card profil proxy] │
│ [Uji]  [+ Tambah]   │
└─────────────────────┘
```

### 10.8 State, bahasa, aksesibilitas
- Setiap layar: kosong, memuat (skeleton), sukses, error dengan cara memperbaiki.
- Bahasa singkat dan jelas: “Proxy terputus. Semua koneksi ditahan.”
- Kontras teks ≥ 4,5:1, target sentuh ≥ 48dp, label TalkBack, font sampai 200%.
- Status tidak hanya dibedakan lewat warna.

### 10.9 Aturan untuk AI saat coding UI
- Pakai Material 3 dengan tema token di `core/ui`.
- Buat komponen dulu (`PButton`, `PCard`, `PHero`, `PBox`), baru layar.
- Setiap komponen punya preview gelap, terang, dan font besar.
- Dilarang angka ukuran atau warna acak di layar.

## 11. Testing dan CI
- Unit (Kotlin, Rust), instrumentasi, screenshot test
- Suite 100 situs, uji kebocoran DNS/IP/WebRTC, matikan proxy saat loading
- Fuzzing parser Rust
- CI: lint, test, `cargo audit`, build APK; kunci tanda tangan di luar repo

## 12. Urutan vibe coding
Satu nomor = satu sesi, commit setelah lulus.

1. App kosong + GeckoView membuka URL
2. Muat uBlock bawaan
3. Spike proxy dan uji kebocoran
4. Spike Arti via UniFFI
5. Spike proses Tor terpisah
6. Tab dan persistensi
7. Address bar dan search engine
8. Riwayat, bookmark, unduhan
9. Panel perisai dan kebijakan per situs
10. Kunci biometrik, enkripsi, panic
11. Add-on manager
12. Profil proxy dan kill switch
13. Vault sandi
14. Mode Tor penuh
15. Reader, terjemahan, fitur P1 lain
16. OSINT
17. Sync
18. Hardening dan persiapan audit

**Template prompt**
> Baca docs/prd.md dan docs/design.md. Kerjakan langkah N saja untuk fitur [ID]. Jelaskan rencana dulu. Pakai API yang ada di dokumentasi resmi; kalau tidak yakin, bilang. Tulis test, sebutkan cara verifikasi manual, jangan ubah modul lain tanpa izin.

---

## 13. Tambahan v1.1

### 13.1 Modul baru
```
feature/inspector/   panel DevTools
feature/sectools/    alat keamanan
feature/customize/   tema, toolbar, preset
core/memory/         suspend tab, pantau tekanan RAM
assets/devtools-ext/ WebExtension bawaan untuk inspect
rust/sectools/       hash, decoder, analisis header/JWT
```

### 13.2 Inspector
```mermaid
flowchart LR
  Page[Halaman] --> CS[Content script]
  CS --> BG[Background ext]
  BG -->|webRequest| BG
  BG -->|native messaging| App[Panel Compose]
```
- DOM, console, storage lewat content script; network lewat `webRequest`.
- Aktif hanya untuk tab yang dipilih, mati saat panel ditutup.
- Debugger dengan breakpoint tidak dibuat sendiri: pakai remote debugging.
- Mati total di mode Tor. Data tangkapan hanya di RAM sampai diekspor, token disamarkan.
- Pesan dari halaman dianggap tidak tepercaya.

### 13.3 Manajemen memori
| Kondisi | Aksi |
|---|---|
| Tab diam 5 menit (Hemat) | Tutup session, simpan state |
| `onTrimMemory` | Tidurkan semua tab latar, kosongkan cache |
| Panel/alat ditutup | Lepas modul |

Tab yang sedang memutar media, mengunduh, atau berisi form belum terkirim tidak ditidurkan. Ukur PSS semua proses, bukan hanya proses utama.

### 13.4 Preset
| Preset | Perisai | Jaringan | Jejak |
|---|---|---|---|
| Harian | Standar | Langsung + DoH | Riwayat aktif |
| Hemat | Standar | Langsung + DoH | Tab cepat tidur |
| Paranoid | Ketat | Tor | Tanpa Jejak |
| Peneliti | Standar | Proxy | Alat aktif |

### 13.5 Urutan kerja tambahan (setelah langkah 18 atau sesuai P)
19. Suspend tab dan pengukuran RAM (kerjakan bersama langkah 6)
20. Preset dan kustomisasi
21. View source dan remote debugging
22. Inspector DOM, console, network, storage
23. Sectools offline, lalu HTTP client
24. Fitur desktop

---

## 14. Proxy terenkripsi

```mermaid
flowchart LR
  G[GeckoView] --> L[SOCKS5 lokal Rust] --> T[Tunnel terenkripsi] --> S[Server milik pengguna] --> W[Web]
```
- Modul `rust/tunnel/`: `start(profile) -> port`, `status()`, `stop()`.
- Kandidat library: `shadowsocks` (shadowsocks-rust), `boringtun` (WireGuard), `russh` (SSH), `rustls` (TLS). WireGuard userspace juga butuh TCP/IP stack, jadi dibuktikan dulu lewat spike.
- Port lokal hanya di 127.0.0.1, acak, dengan autentikasi jika engine mendukung.
- Kredensial dan kunci disimpan terenkripsi, tidak masuk log atau ekspor.
- Verifikasi sertifikat tidak boleh bisa dilewati diam-diam.
- Remote DNS dan fail-closed berlaku sama seperti bagian 6.
- UDP/QUIC yang tidak lewat tunnel diblokir.

---

## 15. Fitur kenyamanan

### 15.1 Registry toggle
Satu sumber kebenaran di `core/features/`:
```
Feature(id, title, description, default, scope: GLOBAL|SITE, preset, needsRestart)
```
- Layar “Semua Fitur”: pencarian, kategori, toggle, reset per item dan total.
- Urutan berlaku: aturan situs > preset > global > default.
- Modul fitur yang mati tidak diinisialisasi.
- Kill switch tetap fail-closed selama menyala; mematikannya butuh konfirmasi.

### 15.2 Alias URL
`site_alias(host UNIQUE, alias UNIQUE, enabled)`. Dipakai hanya di lapisan tampilan address bar, tidak pernah oleh engine atau jaringan.
```
[✎ g.c                    ⟳]   ketuk → https://www.google.com/...
```
Test wajib: `chatgpt.com` ditolak, `g.c` diterima, subdomain mirip tidak ikut diganti.

### 15.3 Anti-download dan anti-klik iklan
- Unduhan dicegat sebelum file ditulis; tampilkan nama, ukuran, tipe, dan asal.
- Popup dan redirect tanpa interaksi pengguna ditahan, dengan snackbar “Izinkan”.
- Overlay transparan ditangani filter kosmetik uBlock.
- Intent ke aplikasi luar selalu lewat dialog, kecuali situs sudah diizinkan.

### 15.4 VPN
`VpnService` Android dengan tunnel WireGuard dari bagian 14. Mode “browser saja” memakai daftar aplikasi yang diizinkan. Minta izin sistem saat pertama dinyalakan dan tampilkan notifikasi status.
