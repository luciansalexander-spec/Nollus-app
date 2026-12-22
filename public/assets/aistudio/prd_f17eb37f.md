# PRD: Perisai Browser (nama sementara)

Versi 1.3 · 22 Desember 2026 · Platform: Android (APK) · Metode: vibe coding

## 0. Aturan pertama: setup bebas
Browser harus fleksibel, nyaman, dan sebebas mungkin. **Setiap fitur tambahan bisa dinyalakan dan dimatikan** lewat Pengaturan, global dan (jika relevan) per situs. Fitur yang mati tidak dimuat ke memori. Mematikan proteksi menampilkan penjelasan singkat, tanpa memaksa. Selalu ada “Kembalikan default”.

## 1. Visi
Satu browser Android yang menggabungkan proteksi ala Brave, kustomisasi ala Firefox, anonimitas jaringan ala Tor, ditambah proxy lanjutan dan toolkit OSINT. Semua fitur masuk roadmap, dirilis bertahap.

**Prinsip:** privat secara default, fail-closed, web tidak rusak, tanpa telemetri, pakai komponen matang.

## 2. Keputusan teknis
| Topik | Keputusan |
|---|---|
| Engine | GeckoView stable |
| UI | Kotlin, Jetpack Compose, Mozilla Android Components |
| Rust | Arti (Tor), OSINT, vault, filter DNS |
| Adblock | uBlock Origin bawaan |
| Search | Brave Search default; DuckDuckGo, Startpage, SearXNG, custom |
| Ekstensi | WebExtension Firefox (bukan Chrome Web Store) |
| Distribusi | APK bertanda tangan, repo F-Droid sendiri |

## 3. Persona
| Persona | Kebutuhan | Mode utama |
|---|---|---|
| Pengguna harian | Tanpa iklan, cepat, situs normal | Standar |
| Jurnalis/aktivis | Anonimitas, anti-sensor | Tor |
| Peneliti keamanan/OSINT | Proxy, info domain, inspeksi | Proxy + OSINT |
| Power user | Add-on, kustomisasi, sync | Standar/Ketat |

## 4. Katalog fitur
Prioritas: **P0** MVP, **P1** beta, **P2** v1.0, **P3** setelah v1.0.

### 4.1 Dasar browser
| ID | Fitur | P |
|---|---|---|
| B-01 | Tab, tab privat, grid, pencarian tab, tutup otomatis | P0 |
| B-02 | Address bar dengan saran lokal | P0 |
| B-03 | Riwayat, bookmark berfolder, unduhan (pause/resume) | P0 |
| B-04 | Cari di halaman, share, zoom, mode desktop | P0 |
| B-05 | Reader mode, dark mode web | P1 |
| B-06 | Koleksi tab, tab group, pintasan beranda | P1 |
| B-07 | Terjemahan on-device (Firefox Translations) | P1 |
| B-08 | Picture-in-picture, background play | P2 |
| B-09 | PWA, simpan halaman sebagai PDF | P2 |
| B-10 | Gestur, toolbar kustom, tema | P2 |

### 4.2 Perisai (ala Brave)
| ID | Fitur | P |
|---|---|---|
| S-01 | Blokir iklan dan tracker, filter list kustom | P0 |
| S-02 | HTTPS-only | P0 |
| S-03 | Blokir/partisi cookie pihak ketiga | P0 |
| S-04 | Panel perisai dan pengecualian per situs | P0 |
| S-05 | Proteksi fingerprinting | P1 |
| S-06 | Bersihkan parameter pelacak di URL | P1 |
| S-07 | Blokir banner cookie | P1 |
| S-08 | Forgetful browsing (hapus data situs saat ditutup) | P1 |
| S-09 | Speedreader | P2 |
| S-10 | Playlist media offline (hormati DRM) | P3 |

### 4.3 Fitur ala Firefox
| ID | Fitur | P |
|---|---|---|
| F-01 | Pasang, update, nonaktifkan add-on | P1 |
| F-02 | Add-on di tab privat (opt-in) | P1 |
| F-03 | Pengelola kata sandi dan autofill | P1 |
| F-04 | Container tab (cookie terpisah) | P2 |
| F-05 | Sync E2E: bookmark, riwayat, sandi, tab | P2 |
| F-06 | Kirim tab antar perangkat | P3 |
| F-07 | Autofill alamat dan kartu (terenkripsi) | P3 |

### 4.4 Tor (beta sampai diaudit)
| ID | Fitur | P |
|---|---|---|
| T-01 | Mode Tor terisolasi dengan Arti | P1 |
| T-02 | Status bootstrap, New Identity | P1 |
| T-03 | Akses .onion | P1 |
| T-04 | New circuit per situs, lihat circuit | P2 |
| T-05 | Level keamanan Standard/Safer/Safest | P2 |
| T-06 | Bridge dan pluggable transport (obfs4, Snowflake) | P2 |
| T-07 | Header Onion-Location | P2 |
| T-08 | Fallback ke Orbot | P1 |

### 4.5 Proxy dan jaringan
| ID | Fitur | P |
|---|---|---|
| N-01 | SOCKS5, HTTP, HTTPS dengan autentikasi | P1 |
| N-02 | Profil proxy, impor/ekspor | P1 |
| N-03 | Kill switch fail-closed | P1 |
| N-04 | DoH dengan resolver pilihan | P0 |
| N-05 | Aturan proxy per domain, PAC | P2 |
| N-06 | Uji proxy: latensi, IP keluar, kebocoran | P2 |
| N-07 | Proxy chaining | P3 |
| N-08 | VPN WireGuard dengan konfigurasi milik pengguna | P3 |

### 4.6 Keamanan
| ID | Fitur | P |
|---|---|---|
| K-01 | Kunci biometrik/PIN | P0 |
| K-02 | Hapus data saat keluar, panic button | P0 |
| K-03 | Database terenkripsi | P0 |
| K-04 | Peringatan phishing/malware pakai daftar lokal | P1 |
| K-05 | Izin situs (kamera, mikrofon, lokasi) default tolak/tanya | P0 |
| K-06 | Pemindai hash unduhan (opt-in) | P2 |
| K-07 | Blokir screenshot di tab privat | P1 |

### 4.7 OSINT (pasif)
| ID | Alat | P |
|---|---|---|
| O-01 | RDAP/WHOIS, DNS records | P2 |
| O-02 | Certificate transparency, daftar subdomain | P2 |
| O-03 | Info IP/ASN | P2 |
| O-04 | Header HTTP, TLS, teknologi halaman | P2 |
| O-05 | Wayback Machine | P2 |
| O-06 | EXIF viewer dan penghapus | P2 |
| O-07 | URL scanner, reverse image (pintasan) | P2 |
| O-08 | Cek kebocoran email milik sendiri (terverifikasi) | P3 |
| O-09 | Workspace kasus: catatan, bukti, hash, ekspor | P3 |

Tidak ada eksploitasi, port scanning, pengenalan wajah, atau profiling orang.

### 4.8 Tambahan
| ID | Fitur | P |
|---|---|---|
| X-01 | Asisten AI opt-in, pakai API key sendiri atau model lokal | P3 |
| X-02 | Pembaca RSS/berita | P3 |
| X-03 | Wallet kripto | P3, hanya setelah audit khusus |
| X-04 | Rewards/iklan | Tidak dikerjakan (bertentangan dengan prinsip) |

## 5. User story dan kriteria lulus utama
| Cerita | Kriteria lulus |
|---|---|
| Situs rusak, gw mau benerin cepat | Maksimal 2 ketukan untuk mematikan perisai; halaman muat ulang |
| Gw mau pakai Tor | Request ditahan sampai bootstrap 100%; situs cek Tor mendeteksi Tor |
| Proxy mati | Tidak ada satu paket pun keluar langsung |
| Gw pasang add-on | Izin ditampilkan sebelum pasang; bisa dihapus |
| Gw cek domain | Layanan penerima query tampil sebelum dikirim |
| Gw tekan panic | Tab, cookie, cache sesi hilang dalam < 2 detik |

## 6. Non-fungsional (target awal, divalidasi di M0)
| Metrik | Target |
|---|---|
| Cold start | < 1,5 detik |
| RAM 5 tab | < 700 MB |
| APK per ABI | < 130 MB |
| Crash-free session | > 99,5% |
| Situs uji normal | ≥ 95/100 |
| Patch keamanan engine | Rilis ≤ 72 jam |
| Aksesibilitas | TalkBack, font besar, kontras AA |
| Bahasa | Indonesia, Inggris |

## 7. Roadmap dan gerbang
| Tahap | Isi | Gerbang lulus |
|---|---|---|
| M0 | Spike: GeckoView, uBlock, proxy, Arti, proses terpisah | Semua terbukti di HP asli |
| M1 | P0 | 100 situs uji |
| M2 | Ekstensi, proxy, sandi | Uji kebocoran |
| M3 | Tor | Tanpa kebocoran DNS/IP/WebRTC |
| M4 | Sisa P1, lalu beta | Crash-free tercapai |
| M5 | P2: sync, OSINT, bridge | Review keamanan sync |
| M6 | v1.0 | Audit eksternal |
| M7+ | P3 | Per fitur |

Tanggal sengaja tidak dipatok sebelum M0 selesai.

## 8. Risiko
| Risiko | Mitigasi |
|---|---|
| Scope terlalu besar | Gerbang per tahap; P berikutnya tidak mulai sebelum lulus |
| AI menghasilkan kode tidak aman | Test, review, audit |
| Keterbatasan API GeckoView | Spike dulu; siapkan rencana fork Fenix |
| Kebocoran proxy/Tor | Fail-closed, packet capture tiap rilis |
| Isolasi situs belum setara desktop | Verifikasi di M0, dokumentasikan |
| Arti tertinggal dari C tor | Label beta, fallback Orbot |
| Lisensi/merek | MPL-2.0, GPLv3 (uBlock); tanpa nama/logo pihak lain |

## 9. Definisi selesai v1.0
Semua P0–P2 lulus, tidak ada bug keamanan kritis terbuka, audit selesai, build bisa direproduksi, kebijakan privasi terbit.

---

## 10. Tambahan v1.1

### 10.1 Inspect web (DevTools di HP)
| ID | Fitur | P |
|---|---|---|
| D-01 | View source dengan highlight dan pencarian | P1 |
| D-02 | Inspector DOM/CSS, ketuk elemen lalu edit live | P2 |
| D-03 | Console JavaScript | P2 |
| D-04 | Network log: request, header, body, waktu, ekspor HAR | P2 |
| D-05 | Editor cookie, localStorage, sessionStorage, IndexedDB | P2 |
| D-06 | Remote debugging dari Firefox desktop via USB (default mati) | P1 |

### 10.2 Tools cyber security
Untuk analisis dan pengujian situs milik sendiri atau yang sudah memberi izin.

| ID | Alat | P |
|---|---|---|
| C-01 | Skor header keamanan, analisis CSP dan atribut cookie | P2 |
| C-02 | Inspektur sertifikat/TLS | P2 |
| C-03 | Encoder/decoder (Base64, URL, hex), hash, JWT decoder | P2 |
| C-04 | HTTP client/repeater manual | P2 |
| C-05 | Intercept dan edit request dari browser ini saja | P3 |
| C-06 | Cek library JavaScript yang punya kerentanan diketahui | P3 |
| C-07 | Cek WiFi: captive portal, DNS dibajak, peringatan sertifikat | P2 |
| C-08 | Generator password/passphrase dan TOTP | P2 |

Tidak termasuk: scanner serangan otomatis, brute force, exploit, penyadapan perangkat lain.

### 10.3 Fitur ala desktop
| ID | Fitur | P |
|---|---|---|
| P-01 | Tab strip di tablet/landscape, vertical tabs | P2 |
| P-02 | Split view dua halaman | P3 |
| P-03 | Shortcut keyboard fisik dan dukungan mouse | P2 |
| P-04 | Sidebar, command palette | P2 |
| P-05 | Workspace/profil terpisah | P2 |
| P-06 | Userscript dan CSS per situs | P2 |

### 10.4 Irit memori
| ID | Fitur | P |
|---|---|---|
| M-01 | Tidurkan tab tidak aktif (hanya simpan URL dan state) | P0 |
| M-02 | Mode Hemat: batasi proses konten, tanpa autoplay dan prefetch | P1 |
| M-03 | Monitor RAM dan tombol bebaskan memori | P1 |
| M-04 | Modul berat dimuat saat dipakai, dilepas setelah ditutup | P0 |

Target awal: mode Hemat < 500 MB untuk 5 tab (4 di antaranya tidur). Engine penuh tidak bisa sekecil browser lite, dan angka ini diukur dulu di M0.

### 10.5 Anti-pelacakan dan jejak
| ID | Fitur | P |
|---|---|---|
| J-01 | Partisi cookie per situs, cookie hanya lewat HTTPS | P0 |
| J-02 | Mode Tanpa Jejak: riwayat, cache, cookie tidak ditulis ke disk | P1 |
| J-03 | Auto-hapus per situs atau per waktu | P1 |
| J-04 | Profil “WiFi Publik”: HTTPS-only ketat, DoH, proxy/Tor, kill switch | P1 |

**Apa yang masih bisa terlihat** (wajib ditampilkan di aplikasi):

| Mode | Pemilik WiFi/ISP bisa melihat |
|---|---|
| Langsung + HTTPS + DoH | Situs tujuan masih bisa ditebak dari IP/SNI; isi dan cookie terenkripsi |
| Proxy terenkripsi/VPN | Server proxy/VPN yang dipakai; penyedianya bisa melihat tujuan |
| Tor | Bahwa lu memakai Tor (bisa disamarkan dengan bridge) |

Aplikasi tidak boleh mengklaim “tidak bisa ketahuan”. Situs tempat lu login tetap tahu aktivitas lu di sana, dan aplikasi lain di HP tidak ikut terlindungi.

### 10.6 Kustomisasi bebas
| ID | Fitur | P |
|---|---|---|
| Z-01 | Tema, warna, ikon app, wallpaper beranda | P1 |
| Z-02 | Susun ulang toolbar, menu, gestur | P2 |
| Z-03 | Editor `about:config` terbatas dengan tombol reset | P2 |
| Z-04 | Preset: Harian, Hemat, Paranoid, Peneliti | P1 |
| Z-05 | Ekspor/impor seluruh konfigurasi (tanpa sandi/kunci) | P2 |

### 10.7 Proxy terenkripsi
| ID | Fitur | P |
|---|---|---|
| E-01 | HTTPS proxy (TLS ke server proxy) | P1 |
| E-02 | Shadowsocks (AEAD) | P2 |
| E-03 | SSH dynamic tunnel | P2 |
| E-04 | WireGuard userspace, hanya untuk trafik browser | P3 |
| E-05 | Impor profil via teks atau QR, uji kebocoran | P2 |

SOCKS5 biasa **tidak** mengenkripsi, dan UI harus menandainya. Server disediakan pengguna; aplikasi tidak menyediakan proxy gratis.

Kriteria lulus: di packet capture, pemilik WiFi hanya melihat koneksi ke server proxy, tanpa query DNS atau domain tujuan.

### 10.8 Fitur kenyamanan
| ID | Fitur | Default | P |
|---|---|---|---|
| Q-01 | Alias URL visual (`www.google.com` → `g.c`) | Mati | P1 |
| Q-02 | VPN WireGuard: browser saja atau seluruh HP | Mati | P3 |
| Q-03 | DNS/DoH pilihan atau custom | Nyala | P0 |
| Q-04 | Anti-iklan, global dan per situs | Nyala | P0 |
| Q-05 | Anti-download: tanya, blokir semua, atau per tipe | Tanya | P1 |
| Q-06 | Anti-kepencet iklan: popup, redirect paksa, overlay | Nyala | P1 |
| Q-07 | Blokir lempar ke Play Store/app lain | Tanya | P1 |
| Q-08 | Blokir permintaan notifikasi dan autoplay | Nyala | P1 |
| Q-09 | Quick toggle di toolbar | Nyala | P1 |
| Q-10 | Gestur tab dan buka lagi tab tertutup | Nyala | P1 |
| Q-11 | Mode satu tangan, ukuran teks per situs | Mati | P2 |
| Q-12 | Pratinjau link saat tekan lama | Mati | P2 |

Q-02 memperluas N-08 dan E-04; Android hanya mengizinkan satu VPN aktif.

### 10.9 Aturan alias URL
1. Hanya mengubah tampilan; koneksi, cookie, izin, dan sertifikat tetap domain asli.
2. Alias yang berakhiran TLD resmi (cek Public Suffix List) ditolak, jadi `chatgpt.com` gagal dan `g.c` lolos.
3. Alias dobel ditolak; hanya huruf, angka, titik, dan strip ASCII.
4. Ada ikon penanda; ketuk untuk melihat URL asli.
5. Cocok hanya untuk host yang persis sama.
6. Salin dan share selalu memakai URL asli.
7. Mengetik alias untuk membuka situs adalah opsi terpisah (default mati).

Fitur alias bisa dimatikan; validasi 2, 3, dan penanda selalu aktif selama fitur dipakai.
