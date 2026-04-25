# 📱 WaServerChat - Dokumentasi Lengkap

> **Plugin WA buatan opank with vibe code** 😎🔥  
> Bridge Minecraft Server Chat dengan WhatsApp Group secara real-time!

---

## 📋 Daftar Isi

1. [Overview](#overview)
2. [Fitur Utama](#fitur-utama)
3. [Quick Start](#quick-start)
4. [Commands](#commands)
5. [Konfigurasi](#konfigurasi)
6. [Notifikasi](#notifikasi)
7. [Progress & Bug](#progress--bug)
8. [Troubleshooting](#troubleshooting)

---

## Overview

**WaServerChat** adalah plugin Minecraft (Paper 26.1.2+) yang menghubungkan chat server Minecraft dengan grup WhatsApp menggunakan embedded Node.js process.

### Arsitektur
```
Minecraft Server (Java Plugin) ↔ Node.js Bridge ↔ WhatsApp
```

### Requirements
- **Minecraft**: Paper 26.1.2+ (atau fork kompatibel)
- **Java**: 21+
- **Internet**: Untuk download Node.js pertama kali (~50MB)
- **NO Node.js installation needed!** (auto-downloaded)

---

## Fitur Utama

### ✅ Sudah Selesai

| Fitur | Status | Keterangan |
|-------|--------|-----------|
| **Chat Sync 2-Arah** | ✅ | MC ↔ WA real-time |
| **QR Code Login** | ✅ | Scan QR di console |
| **Auto-Download Node.js** | ✅ | Dari nodejs.org |
| **Auto-Extract Files** | ✅ | Script JS ter-update otomatis |
| **Auto-Install Dependencies** | ✅ | npm install otomatis |
| **Manual Group Selection** | ✅ | Pilih grup via command |
| **Persistent Group Selection** | ✅ | Grup tetap aktif setelah restart |
| **Auto-Reconnect** | ✅ | Reconnect otomatis jika disconnect |
| **Server Start Notification** | ✅ | Notifikasi ke WA saat server nyala |
| **Server Stop Notification** | ✅ | Notifikasi ke WA saat server mati |
| **Player Join/Leave Notification** | ✅ | Notifikasi + jumlah pemain online |
| **Player Death Notification** | ✅ | Death message ke WA |
| **Player Advancement Notification** | ✅ | Achievement ke WA |
| **Media Support** | ✅ | Sticker, voice, image, video, dll |
| **Session Auto-Cleanup** | ✅ | Session terhapus saat logout |
| **Multi-Platform** | ✅ | Linux (x64, ARM64), Windows (x64) |

### ⏳ Belum Selesai / Known Issues

| Issue | Status | Catatan |
|-------|--------|---------|
| **@Mention Display** | ❌ | Masih tampil nomor, bukan nama |
| **View Once Messages** | ❌ | Tidak muncul di chat MC |
| **Edit Message** | ⏳ | Limitasi 15 menit dari WhatsApp |

---

## Quick Start

### 1️⃣ Install Plugin

```bash
# Copy JAR ke folder plugins
cp WaServerChat-260425-1013-SNAPSHOT.jar /path/to/minecraft/plugins/

# Start server
# Plugin akan otomatis:
# - Download Node.js v20.11.0
# - Extract JavaScript files
# - Install npm dependencies
```

### 2️⃣ Login WhatsApp

```
/wa qr
```

- QR code muncul di console server
- Buka WhatsApp di HP → **Linked Devices** → **Link a Device**
- Scan QR code
- Tunggu sampai "✓ WhatsApp connected!"

### 3️⃣ Pilih Grup

```
/wa listgroups
/wa selectgroup 1
```

- Pilih grup untuk chat sync
- Notifikasi otomatis dikirim ke grup
- Chat sync aktif! 🎉

### 4️⃣ Test Chat

- Chat di **Minecraft** → Muncul di **WhatsApp** ✅
- Chat di **WhatsApp** → Muncul di **Minecraft** ✅

---

## Commands

Semua command memerlukan permission `waserverchat.admin` (default: OP)

| Command | Deskripsi |
|---------|-----------|
| `/wa help` | Tampilkan daftar command |
| `/wa status` | Cek status koneksi plugin |
| `/wa qr` | Tampilkan QR code untuk login |
| `/wa logout` | Logout dari WhatsApp (session auto-cleanup) |
| `/wa listgroups` | Tampilkan daftar grup WhatsApp |
| `/wa selectgroup <number>` | Pilih grup untuk chat sync |
| `/wa reconnect` | Reconnect ke WhatsApp |
| `/wa reload` | Reload konfigurasi |

### Workflow Lengkap

**Setup Pertama Kali:**
```
/wa qr                  # Login WhatsApp
/wa listgroups          # Lihat grup
/wa selectgroup 1       # Pilih grup
/wa status              # Cek status
```

**Ganti Akun:**
```
/wa logout              # Logout + cleanup session
/wa qr                  # Login dengan akun baru
/wa selectgroup 1       # Pilih grup
```

**Troubleshooting:**
```
/wa status              # Cek status
/wa reconnect           # Reconnect jika error
/wa logout              # Logout jika stuck
/wa qr                  # Login lagi
```

---

## Konfigurasi

File: `plugins/WaServerChat/config.yml`

```yaml
# WhatsApp Settings
whatsapp:
  enabled: true
  group-id: ""  # Auto-detect atau isi manual

# Socket Communication
socket:
  port: 25566
  host: "localhost"

# Message Format
messages:
  minecraft-to-wa: "[MC] {player}: {message}"
  wa-to-minecraft: "&b[WA] &f{sender}: {message}"
  player-join: "&a{player} joined the game (Online: {online}/{max})"
  player-leave: "&c{player} left the game (Online: {online}/{max})"
  player-death: "&7{death_message}"

# Features
features:
  send-join-leave: true
  send-death-messages: true
  send-achievements: false

# Advanced
advanced:
  auto-reconnect: true
  max-reconnect-attempts: 3
  debug: false
```

### Format Placeholders

**Minecraft → WhatsApp:**
- `{player}` - Nama player
- `{message}` - Pesan chat

**WhatsApp → Minecraft:**
- `{sender}` - Nama pengirim
- `{message}` - Pesan chat
- `&a`, `&b`, `&c`, dll - Color codes

**Player Join/Leave:**
- `{player}` - Nama player
- `{online}` - Jumlah pemain online
- `{max}` - Max players

---

## Notifikasi

### 🟢 Server Start
```
🟢 Server Started

Minecraft server is now online!
Players can join now. 🎮
```

### 🔴 Server Stop
```
🔴 Server Stopped

Minecraft server is shutting down.

👋 Players left:
• Chomns
• Opank

Server is now offline.
```

### 👋 Player Join/Leave
```
Chomns joined the game (Online: 1/20)
Opank left the game (Online: 0/20)
```

### 🏆 Player Advancement
```
🏆 Chomns has made the advancement Stone Age
🏆 Opank has made the advancement Diamonds!
```

### 📱 Media Support
| Tipe | Tampilan |
|------|----------|
| Sticker | `[Sticker]` |
| Voice Note | `[Voice Note]` |
| Image | `[Image]` atau `[Image] caption` |
| Video | `[Video]` atau `[Video] caption` |
| Document | `[Document: filename.pdf]` |
| Location | `[Location]` |
| Contact | `[Contact: Name]` |
| Poll | `[Poll: Question]` |
| Reaction | `[Reaction: 👍]` |

---

## Progress & Bug

### 📊 Status Keseluruhan

**Completed Features: 16/18 (89%)**

### ✅ Fitur Selesai

1. **Chat Sync 2-Arah** - MC ↔ WA real-time
2. **QR Code Login** - Scan QR di console
3. **Auto-Download Node.js** - Dari nodejs.org
4. **Auto-Extract & Update** - Script JS ter-update otomatis
5. **Auto-Install Dependencies** - npm install otomatis
6. **Manual Group Selection** - Pilih grup via command
7. **Persistent Group Selection** - Grup tetap aktif setelah restart
8. **Auto-Reconnect** - Reconnect otomatis jika disconnect
9. **Server Notifications** - Start/stop notification
10. **Player Notifications** - Join/leave + online count
11. **Death Messages** - Death notification ke WA
12. **Advancement Notifications** - Achievement ke WA
13. **Media Support** - 15+ tipe media
14. **Session Auto-Cleanup** - Session terhapus saat logout
15. **Customizable Format** - Format pesan bisa diubah
16. **Multi-Platform** - Linux & Windows support

### ❌ Known Issues (2)

#### Issue 1: @Mention Masih Tampil Nomor
- **Status**: ❌ Belum Fixed
- **Deskripsi**: Saat user WA mention orang, tampil nomor bukan nama
  - Contoh: `@6281234567890` seharusnya `@Chomns`
- **Penyebab**: Baileys tidak bisa resolve nama dari JID
- **Solusi Alternatif**: Lupakan, gunakan mention nomor saja
- **Catatan**: Bukan prioritas karena mention jarang digunakan

#### Issue 2: View Once Messages Tidak Muncul
- **Status**: ❌ Belum Fixed
- **Deskripsi**: Foto/video view once tidak muncul di chat MC
- **Penyebab**: Message structure berbeda, tidak masuk event `messages.upsert`
- **Solusi Alternatif**: Lupakan, gunakan regular image/video
- **Catatan**: Bukan prioritas karena view once jarang digunakan

### ⏳ Fitur Belum Diimplementasi

1. **Edit Message** - Limitasi 15 menit dari WhatsApp (tidak bisa di-bypass)
2. **Delete Message** - Limitasi 48 jam dari WhatsApp
3. **Multi-Group Support** - Hanya 1 grup aktif per session
4. **Command dari WhatsApp** - (!online, !tps, dll)
5. **Web Dashboard** - Untuk QR code display

---

## Troubleshooting

### ❓ QR Code Tidak Muncul

**Solusi:**
1. Cek console server (bukan game chat)
2. Pastikan Node.js process running: `/wa status`
3. Tunggu 30 detik untuk download selesai
4. Coba `/wa reconnect`

### ❓ Chat Tidak Sync

**Solusi:**
1. Pastikan sudah pilih grup: `/wa listgroups` → `/wa selectgroup <n>`
2. Cek status: `/wa status` (harus "✓ Connected")
3. Cek socket bridge: harus "✓ Connected"
4. Coba `/wa reconnect`

### ❓ Node.js Process Crash

**Solusi:**
1. Cek log console untuk error
2. Coba `/wa logout` → `/wa qr` (fresh login)
3. Restart server
4. Hapus folder session: `rm -rf plugins/WaServerChat/whatsapp-bridge/auth_info_baileys/`

### ❓ Permission Denied (Linux)

**Solusi:**
```bash
chmod +x plugins/WaServerChat/binaries/node
```

### ❓ Koneksi Terputus Terus

**Solusi:**
1. Cek internet connection
2. Cek firewall (port 25566 harus open)
3. Cek WhatsApp di HP (jangan logout dari linked device)
4. Coba `/wa logout` → `/wa qr`

---

## 📁 File Structure

```
plugins/
├── WaServerChat-260425-1013-SNAPSHOT.jar    (Plugin)
└── WaServerChat/
    ├── config.yml                           (Config)
    ├── binaries/
    │   └── node                             (Node.js binary - auto-downloaded)
    └── whatsapp-bridge/
        ├── index.js                         (Bridge entry point)
        ├── wa-client.js                     (WhatsApp client)
        ├── socket-server.js                 (Socket server)
        ├── config.js                        (Node.js config)
        ├── package.json                     (Dependencies)
        ├── node_modules/                    (npm packages - auto-installed)
        └── session/                         (WhatsApp session - auto-created)
            ├── auth_info_baileys/           (Credentials)
            └── selected-group.json          (Saved group selection)
```

---

## 🔧 Technical Info

### Dependencies

**Java:**
- Gson 2.11.0 - JSON parsing

**Node.js:**
- @whiskeysockets/baileys 6.7.0 - WhatsApp Web API
- qrcode-terminal 0.12.0 - QR code display
- pino 9.5.0 - Logging

### Versions

- **Minecraft**: Paper 26.1.2+
- **Java**: 21+
- **Node.js**: v20.11.0 (auto-downloaded)
- **Plugin Version**: 260425-1013-SNAPSHOT

### Socket Protocol

- **Type**: TCP Socket
- **Port**: 25566 (localhost)
- **Format**: JSON
- **Encoding**: UTF-8

---

## 📝 Changelog

### v260425-1013-SNAPSHOT (Latest)

**Features:**
- ✅ Chat sync 2-arah (MC ↔ WA)
- ✅ QR code login
- ✅ Auto-download Node.js
- ✅ Auto-extract & update script JS
- ✅ Manual group selection + persistent
- ✅ Server start/stop notifications
- ✅ Player join/leave + online count
- ✅ Death messages
- ✅ Advancement notifications
- ✅ Media support (15+ tipe)
- ✅ Session auto-cleanup
- ✅ Multi-platform support

**Known Issues:**
- ❌ @Mention masih tampil nomor
- ❌ View once messages tidak muncul

---

## 🎯 Rekomendasi

### Untuk Production Server

1. **Setup WhatsApp & pilih grup saat first run**
   ```
   /wa qr → scan → /wa selectgroup 1
   ```

2. **Monitor koneksi secara berkala**
   ```
   /wa status
   ```

3. **Backup session jika perlu**
   ```
   cp -r plugins/WaServerChat/whatsapp-bridge/auth_info_baileys/ backup/
   ```

4. **Jangan logout tanpa alasan** (session auto-cleanup)
   ```
   /wa logout  # Hanya jika perlu ganti akun
   ```

### Untuk User Awam

**Hanya perlu 2 command:**
```
/wa logout  → Logout
/wa qr      → Login
```

**Tidak perlu:**
- ❌ Akses file system
- ❌ Command terminal
- ❌ Edit config
- ❌ Restart server

---

## 📞 Support

**Jika ada masalah:**
1. Cek console log untuk error
2. Cek troubleshooting section
3. Coba `/wa logout` → `/wa qr`
4. Restart server jika perlu

---

## 📄 License

GNU General Public License v3.0

---

## 👨‍💻 Author

Made with ❤️ by **opank**

**Plugin WA buatan opank with vibe code!** 😎🔥

---

**Last Updated**: 2026-04-25  
**Version**: 260425-1013-SNAPSHOT  
**Status**: ✅ Production Ready (89% Complete)
