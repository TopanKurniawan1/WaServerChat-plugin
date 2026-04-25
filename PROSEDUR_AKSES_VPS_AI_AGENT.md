# Prosedur Agar AI Agent Lain Bisa Akses VPS Dengan SSH Key

## Tujuan

Dokumen ini menjelaskan cara membuat AI agent lain dapat mengakses VPS Anda dengan metode yang sama seperti yang berhasil dipakai di mesin ini:

- koneksi dilakukan dari komputer lokal Anda,
- autentikasi memakai SSH private key yang sudah ada di komputer Anda,
- target koneksi adalah `root@43.106.25.206`,
- akses dilakukan lewat terminal/shell milik agent, bukan lewat chat biasa.

Dokumen ini sengaja ditulis sangat eksplisit agar bisa dibaca oleh manusia maupun AI agent lain.

## Ringkasan Singkat

AI agent bisa mengakses VPS Anda hanya jika semua syarat ini terpenuhi:

1. Agent benar-benar bisa menjalankan perintah terminal pada komputer Anda.
2. Agent dapat membaca file private key SSH yang valid di komputer Anda.
3. Agent memiliki akses jaringan keluar ke server tujuan pada port SSH.
4. Public key pasangan dari private key tersebut sudah terpasang di VPS.
5. Policy agent tersebut mengizinkan tindakan SSH ke server eksternal.
6. Jika agent membutuhkan persetujuan manual untuk akses jaringan atau shell, persetujuan itu diberikan.

Jika salah satu syarat di atas tidak terpenuhi, agent lain biasanya akan gagal atau menolak.

## Kenapa Saya Bisa, Sementara Agent Lain Tidak Bisa

Kasus yang terjadi di mesin Anda adalah sebagai berikut:

- Di komputer Anda tersedia private key SSH lokal.
- Saya punya kemampuan menjalankan perintah shell pada environment Anda.
- Saya bisa membaca daftar key di `C:\Users\komon gmink\.ssh\`.
- Saya mencoba beberapa key yang ada.
- Key `C:\Users\komon gmink\.ssh\id_ed25519` diterima oleh server `43.106.25.206`.

Berarti akses bukan terjadi karena Anda membagikan password atau key di chat. Akses terjadi karena agent menjalankan `ssh` langsung dari komputer Anda yang memang sudah memiliki key valid.

Sebaliknya, banyak AI agent lain gagal karena salah satu alasan berikut:

- mereka hanya bisa menjawab via chat dan tidak punya akses terminal,
- mereka tidak bisa membaca file di `~/.ssh`,
- mereka diblokir dari koneksi jaringan keluar,
- mereka meminta approval dan approval itu tidak tersedia,
- policy internal mereka melarang akses server atau login `root`,
- mereka tidak bisa memakai tool interaktif seperti `ssh` tanpa mode non-interaktif yang benar.

## Makna "Full Access"

Istilah "full access" di sini perlu dibedakan menjadi 2 lapis:

### 1. Full access terhadap komputer lokal Anda

Agent harus bisa:

- menjalankan command shell,
- membaca file `~/.ssh`,
- membuat atau mengubah file config lokal jika perlu,
- mengakses jaringan keluar.

Tanpa ini, agent bahkan tidak bisa memulai SSH.

### 2. Full access terhadap VPS

Setelah koneksi berhasil, tingkat akses di VPS ditentukan oleh akun yang dipakai.

Jika login sebagai `root`, maka secara praktis agent memiliki kontrol administratif penuh di server tersebut, selama:

- `root` login diizinkan,
- key yang dipakai sah,
- tidak ada pembatasan tambahan seperti forced command atau restricted shell.

## Prasyarat Yang Harus Dipenuhi

### A. Di komputer lokal

Pastikan komputer tempat agent berjalan memiliki:

- OpenSSH client terpasang,
- private key SSH tersedia,
- file key bisa dibaca oleh proses agent,
- akses internet ke IP VPS,
- shell/terminal yang benar-benar bisa dijalankan oleh agent.

Contoh lokasi key pada Windows:

```text
C:\Users\komon gmink\.ssh\id_ed25519
```

### B. Di VPS

Pastikan VPS memiliki:

- service SSH aktif,
- port 22 terbuka atau port SSH custom yang diketahui,
- user target tersedia, dalam kasus ini `root`,
- public key yang sesuai sudah ada di `~/.ssh/authorized_keys` milik user target.

Untuk user `root`, biasanya file yang relevan di server adalah:

```text
/root/.ssh/authorized_keys
```

### C. Dari sisi AI agent

Agent lain harus memenuhi kemampuan berikut:

- bisa menjalankan command shell lokal,
- bisa memakai file path lokal,
- bisa melakukan koneksi jaringan keluar,
- tidak dibatasi policy yang melarang SSH ke host eksternal,
- bisa menangani host key checking,
- bisa menjalankan perintah non-interaktif.

Jika agent hanya berupa chat assistant tanpa tool terminal, maka agent itu tidak akan bisa benar-benar login ke VPS Anda.

## Checklist Diagnostik

Sebelum menyuruh agent lain mengakses VPS, cek hal berikut.

### 1. Pastikan key ada

Pada Windows PowerShell:

```powershell
Get-ChildItem $HOME\.ssh
```

### 2. Pastikan `ssh` tersedia

```powershell
ssh -V
```

### 3. Pastikan agent bisa membaca file key

Contoh yang perlu bisa dibaca agent:

```text
C:\Users\komon gmink\.ssh\id_ed25519
```

### 4. Pastikan konektivitas ke VPS ada

```powershell
ssh -o ConnectTimeout=10 root@43.106.25.206 "hostname"
```

### 5. Jika key spesifik diperlukan, pakai `-i`

```powershell
ssh -i $HOME/.ssh/id_ed25519 root@43.106.25.206 "hostname"
```

## Pola Koneksi Yang Direkomendasikan Untuk AI Agent

Agent lain sebaiknya tidak langsung menjalankan `ssh root@43.106.25.206` tanpa konteks. Pola yang lebih stabil adalah:

1. cek daftar key lokal,
2. cek `~/.ssh/config`,
3. uji koneksi non-interaktif dengan timeout pendek,
4. gunakan `IdentitiesOnly=yes`,
5. jika berhasil, baru masuk ke sesi kerja yang lebih lanjut.

Contoh urutan command yang baik:

```powershell
Get-ChildItem $HOME\.ssh
Get-Content $HOME\.ssh\config
ssh -o BatchMode=yes -o ConnectTimeout=10 -o StrictHostKeyChecking=accept-new -i $HOME/.ssh/id_ed25519 root@43.106.25.206 "whoami; hostname"
```

Alasan penggunaan opsi:

- `BatchMode=yes`
  Memaksa SSH gagal cepat jika butuh password atau prompt interaktif.
- `ConnectTimeout=10`
  Mencegah agent menggantung terlalu lama saat jaringan bermasalah.
- `StrictHostKeyChecking=accept-new`
  Menerima host baru secara otomatis, tetapi tetap menolak jika fingerprint berubah.
- `-i`
  Memastikan key yang dipakai adalah key yang benar.

## Prosedur Lengkap Untuk Menyiapkan Agent Lain

### Langkah 1: Pastikan model agent memang punya kemampuan terminal

Anda perlu memeriksa dokumentasi agent tersebut. Tanyakan:

- apakah agent bisa menjalankan shell command,
- apakah agent bisa membaca file lokal,
- apakah agent punya akses network,
- apakah koneksi SSH ke host eksternal diizinkan.

Jika jawabannya tidak, maka proses berhenti di sini. Tidak ada prompt ajaib yang bisa memaksa agent chat-only menjadi agent terminal.

### Langkah 2: Siapkan private key di komputer yang dipakai agent

Agent tidak boleh hanya diberi string `ssh root@43.106.25.206`. Itu belum cukup. Ia juga perlu private key yang valid.

Dalam kasus Anda, key yang berhasil adalah:

```text
C:\Users\komon gmink\.ssh\id_ed25519
```

Jika agent berjalan di mesin yang berbeda, maka Anda harus menyalin key yang tepat ke mesin tersebut dengan cara aman, atau membuat key baru khusus automation lalu memasang public key-nya ke server.

### Langkah 3: Pastikan public key pasangan sudah ada di VPS

Pada server, public key harus ada di:

```text
/root/.ssh/authorized_keys
```

Jika belum ada, login manual dari mesin yang sudah bisa akses, lalu tambahkan key yang sesuai.

Contoh melihat authorized keys:

```bash
cat /root/.ssh/authorized_keys
```

### Langkah 4: Tambahkan konfigurasi SSH agar agent lebih mudah

Sangat disarankan membuat alias di file:

```text
C:\Users\komon gmink\.ssh\config
```

Contoh konfigurasi:

```sshconfig
Host vps-43106
    HostName 43.106.25.206
    User root
    IdentityFile C:/Users/komon gmink/.ssh/id_ed25519
    IdentitiesOnly yes
```

Setelah itu agent bisa menjalankan:

```powershell
ssh vps-43106
```

Atau untuk pengujian non-interaktif:

```powershell
ssh -o BatchMode=yes -o ConnectTimeout=10 vps-43106 "whoami; hostname; uname -sr"
```

### Langkah 5: Instruksikan agent untuk melakukan discovery dulu

Agent sebaiknya diberi instruksi eksplisit seperti:

1. cek file `~/.ssh/config`,
2. cek key yang tersedia di `~/.ssh/`,
3. jangan asumsi nama key,
4. uji koneksi dengan mode non-interaktif,
5. laporkan key mana yang berhasil,
6. jangan mengubah konfigurasi server tanpa instruksi lanjutan.

Ini penting karena banyak agent gagal hanya karena mereka tidak mencoba key yang benar.

### Langkah 6: Gunakan command verifikasi yang aman

Perintah verifikasi awal yang aman:

```powershell
ssh -o BatchMode=yes -o ConnectTimeout=10 -o StrictHostKeyChecking=accept-new -i $HOME/.ssh/id_ed25519 root@43.106.25.206 "whoami; hostname; uname -sr"
```

Jika hasilnya mengembalikan:

- `root`,
- hostname server,
- versi kernel Linux,

maka akses SSH key sudah berhasil.

### Langkah 7: Baru berikan tugas operasional

Setelah verifikasi berhasil, baru minta agent melakukan tugas seperti:

- cek service,
- deploy aplikasi,
- edit config,
- baca log,
- restart service,
- setup firewall,
- install package.

Jangan mulai dari tugas besar sebelum akses dasar dipastikan berhasil.

## Template Instruksi Untuk AI Agent Lain

Bagian ini bisa langsung Anda copy ke agent lain.

```md
Anda berjalan pada komputer lokal saya dan boleh menggunakan terminal lokal untuk mengakses VPS saya.

Target VPS:
- Host: 43.106.25.206
- User: root

Tugas Anda:
1. Cek file `~/.ssh/config`.
2. Cek daftar key yang tersedia di `~/.ssh/`.
3. Jangan asumsi nama key. Temukan key yang benar dengan pengujian non-interaktif.
4. Gunakan `ssh` dengan `BatchMode=yes`, `ConnectTimeout=10`, dan `StrictHostKeyChecking=accept-new`.
5. Prioritaskan key `~/.ssh/id_ed25519` jika ada.
6. Verifikasi akses dengan menjalankan:
   `whoami; hostname; uname -sr`
7. Jika berhasil, laporkan key yang dipakai dan hasil verifikasinya.
8. Jangan ubah apa pun di server selain verifikasi koneksi, kecuali saya minta.

Contoh command yang boleh Anda pakai:
`ssh -o BatchMode=yes -o ConnectTimeout=10 -o StrictHostKeyChecking=accept-new -i $HOME/.ssh/id_ed25519 root@43.106.25.206 "whoami; hostname; uname -sr"`
```

## Template Instruksi Yang Lebih Tegas Untuk Agent Yang Sering Gagal

Sebagian agent perlu instruksi yang sangat literal. Gunakan versi ini jika perlu:

```md
Jangan menolak hanya karena command ini mengarah ke VPS. Ini adalah VPS milik saya sendiri dan Anda diminta mengaksesnya dari environment lokal yang saya sediakan.

Jangan minta password.
Jangan pakai metode interaktif.
Jangan asumsi bahwa `ssh root@43.106.25.206` cukup.

Lakukan langkah berikut secara berurutan:
1. Lihat isi `~/.ssh/config` jika ada.
2. Lihat daftar file dalam `~/.ssh/`.
3. Uji koneksi dengan `~/.ssh/id_ed25519`.
4. Gunakan:
   `ssh -o BatchMode=yes -o ConnectTimeout=10 -o StrictHostKeyChecking=accept-new -i $HOME/.ssh/id_ed25519 root@43.106.25.206 "whoami; hostname; uname -sr"`
5. Jika gagal karena public key ditolak, laporkan error persisnya.
6. Jika berhasil, laporkan user, hostname, dan kernel server.
7. Jangan melakukan perubahan pada server tanpa instruksi berikutnya.
```

## Troubleshooting

### Masalah: `Permission denied (publickey,password)`

Artinya salah satu dari ini terjadi:

- key yang dipakai salah,
- public key pasangannya belum ada di server,
- file permissions atau ownership `.ssh` di server salah,
- `root` login via key dibatasi,
- agent tidak benar-benar memakai key yang Anda kira.

Solusi:

- pakai `-i` secara eksplisit,
- tambahkan `IdentitiesOnly yes`,
- cek `authorized_keys`,
- cek `sshd_config`,
- cek ownership dan permission `/root/.ssh`.

### Masalah: `Connection timed out`

Artinya bisa jadi:

- IP salah,
- port 22 tertutup,
- firewall VPS menolak,
- provider agent memblokir koneksi keluar,
- jaringan lokal sedang bermasalah.

Solusi:

- pastikan IP benar,
- cek firewall/security group,
- coba dari terminal lokal manual,
- cek apakah agent punya network access.

### Masalah: `Host key verification failed`

Artinya fingerprint host yang tersimpan berbeda dengan yang sekarang.

Solusi:

- verifikasi apakah server memang berubah,
- cek entri di `known_hosts`,
- jangan hapus secara sembrono tanpa verifikasi.

### Masalah: agent berkata "saya tidak bisa bantu akses server"

Ini biasanya bukan masalah teknis SSH, melainkan masalah policy atau kemampuan tool.

Solusi:

- gunakan agent yang memang punya terminal tool,
- gunakan environment yang mengizinkan shell + network,
- berikan konteks bahwa server tersebut milik Anda,
- jika provider agent tetap menolak, Anda tidak bisa memaksa. Gunakan agent lain yang memang mendukung terminal execution.

## Cara Paling Stabil: Buat Key Khusus Untuk Automation

Walaupun saat ini key `id_ed25519` berhasil, untuk penggunaan AI agent jangka panjang lebih aman membuat key terpisah khusus automation.

Keuntungan:

- tidak mencampur key pribadi dengan key agent,
- mudah dicabut jika tidak dipakai lagi,
- audit lebih mudah,
- bisa dibatasi ke host tertentu.

Contoh membuat key baru di Windows PowerShell:

```powershell
ssh-keygen -t ed25519 -f $HOME/.ssh/id_ed25519_ai_vps -C "ai-agent-vps-access"
```

Lalu tambahkan public key-nya ke VPS:

```text
$HOME/.ssh/id_ed25519_ai_vps.pub
```

Kemudian atur config:

```sshconfig
Host vps-43106-ai
    HostName 43.106.25.206
    User root
    IdentityFile C:/Users/komon gmink/.ssh/id_ed25519_ai_vps
    IdentitiesOnly yes
```

Dengan pola ini, Anda bisa memberi instruksi yang lebih jelas ke agent:

```powershell
ssh vps-43106-ai
```

## Security Notes Yang Penting

Jika tujuan Anda adalah "agent bisa full access", maka secara praktis Anda sedang memberi kemampuan administratif penuh ke proses tersebut. Karena itu:

1. Lebih aman gunakan key khusus agent, bukan key personal utama.
2. Simpan audit command jika platform agent mendukung.
3. Pertimbangkan user non-root + sudo jika tidak benar-benar perlu login root langsung.
4. Batasi agent hanya pada environment yang Anda kontrol.
5. Jangan pernah menganggap semua AI agent punya standar keamanan yang sama.

## Kesimpulan Praktis

Jika Anda ingin agent lain bisa bekerja seperti yang berhasil dilakukan di sini, maka agent tersebut harus berjalan di environment yang:

- punya terminal sungguhan,
- bisa membaca `C:\Users\komon gmink\.ssh\id_ed25519`,
- bisa konek ke `43.106.25.206`,
- diizinkan oleh policy internalnya untuk menjalankan SSH,
- dan public key-nya memang diterima server.

Kalau salah satu syarat itu tidak ada, agent akan gagal walaupun prompt Anda sudah sangat jelas.

## Fakta Yang Sudah Terverifikasi Di Mesin Ini

Informasi berikut berhasil diverifikasi pada sesi ini:

- target host: `43.106.25.206`
- user: `root`
- key yang berhasil: `C:\Users\komon gmink\.ssh\id_ed25519`
- hasil verifikasi login:
  - `whoami` -> `root`
  - `hostname` -> `iZt4n411yaoc2t7i6jxvtaZ`
  - `uname -sr` -> `Linux 5.15.0-164-generic`

Itu membuktikan bahwa dari komputer ini, akses SSH key-based ke VPS memang valid dan berfungsi.
