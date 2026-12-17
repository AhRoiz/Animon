# Animon: Elemental Clash - Panduan LAN Multiplayer & Packaging

Dokumen ini menjelaskan cara membangun executable Fat JAR, menjalankan duel 1v1 LAN Multiplayer pada 1 atau 2 perangkat, membungkus aplikasi mandiri dengan `jpackage`, dan membuka izin firewall port `5000/TCP`.

## Persyaratan
- **Java 21 LTS** atau lebih baru (terverifikasi pada JDK 21 dan JDK 25 LTS).
- **Apache Maven 3.9+** (atau executable Maven bawaan NetBeans, mis. `"C:\Program Files\NetBeans-22\netbeans\java\maven\bin\mvn.cmd"`).

## 1. Build Executable Fat JAR (Maven Shade)

Jalankan dari folder root proyek:

```powershell
# Jika mvn tersedia di PATH:
mvn clean package

# Jika menggunakan Maven bawaan NetBeans di Windows:
& "C:\Program Files\NetBeans-22\netbeans\java\maven\bin\mvn.cmd" clean package
```

Output build berada di:
- `target/animon.jar` (executable Fat JAR berisi seluruh kelas game, dependensi Gson, 26 sprite 64x64, 2 font TTF, `data_hewan.json`, dan `data_item.json`).

## 2. Menjalankan Aplikasi dari Fat JAR

### Mode GUI (Offline Hotseat & Multiplayer LAN)
```bash
java -jar target/animon.jar
```

Opsi argumen opsional:
- `--seed <angka>`: seed RNG deterministik.
- `--data <folder>`: override katalog JSON dari folder eksternal.
- `--no-motion`: matikan animasi transisi dan tween.

### Mode CLI (Konsol Offline)
```bash
java -cp target/animon.jar animon.Main
```

### Lokasi Penyimpanan Data Pengguna
Berkas yang dapat ditulis (`savegame.json` untuk mode offline dan `riwayat_pertandingan.json` untuk riwayat serta replay laga offline/LAN) disimpan otomatis di:
- Windows: `%USERPROFILE%\.animon\`
- Linux/macOS: `~/.animon/`

## 3. Cara Bermain Multiplayer LAN

### Uji Coba 2 Jendela di 1 Laptop (`127.0.0.1`)
1. Buka terminal pertama dan jalankan `java -jar target/animon.jar`.
2. Pilih **MULTIPLAYER LAN**, isi Nama Host dan Ukuran Tim (1-6), biarkan Port `5000`, lalu klik **BUKA ROOM (HOST)**.
3. Buka terminal kedua dan jalankan `java -jar target/animon.jar`.
4. Pilih **MULTIPLAYER LAN**, isi Nama Client, pastikan IP Host `127.0.0.1` dan Port `5000`, lalu klik **HUBUNGKAN (JOIN)**.
5. Kedua layar otomatis masuk alur penuh Animon: Pilih Animon Pembuka -> Draft Item Awal (4 pilih 2) -> Battle (dengan Items, Forced Switch, One More, Kill Reward, dan Fase Toko tiap 3 ronde) -> Ringkasan Akhir & Replay.

### Bermain di 2 Laptop Berbeda (Wi-Fi / Hotspot Sama)
1. Pastikan Laptop 1 (Host) dan Laptop 2 (Client) terhubung ke jaringan Wi-Fi atau hotspot yang sama.
2. Pada Laptop 1, buka **MULTIPLAYER LAN** lalu klik **BUKA ROOM (HOST)**; catat alamat **IP LAN** yang tampil (misalnya `192.168.1.15`).
3. Pada Laptop 2, buka **MULTIPLAYER LAN**, masukkan IP LAN tersebut pada kolom **IP HOST** dan port `5000`, lalu klik **HUBUNGKAN (JOIN)**.

Catatan mekanisme LAN:
- **Host-Authoritative:** hanya Laptop 1 (Host) yang menjalankan `MatchSession` dan `BattleEngine`; Client mengirim aksi (`PLAYER_ACTION`) dan merender layar dari `STATE_UPDATE` Host.
- **Turn-Locking:** tombol aksi dan pemilihan item/toko terkunci otomatis saat giliran berada di pihak lawan.
- **Save/Load:** dinonaktifkan khusus saat mode LAN (tetap aktif pada mode offline). Riwayat laga tetap tersimpan di kedua perangkat saat pertandingan selesai (`GAME_OVER`).

## 4. Packaging Mandiri dengan `jpackage`

Pastikan `target/animon.jar` sudah ter-build via `mvn clean package` dan siapkan direktori staging input berisi hanya `animon.jar` (agar `jpackage` tidak membungkus folder `target/` lain):

### Windows (`app-image` atau installer `.exe`)
```powershell
New-Item -ItemType Directory -Force dist\input | Out-Null
Copy-Item target\animon.jar dist\input\animon.jar

# Folder aplikasi mandiri (portable, tidak butuh WiX Toolset):
jpackage --type app-image `
  --name Animon `
  --input dist\input `
  --main-jar animon.jar `
  --main-class animon.gui.MainFrame `
  --app-version 1.0.0 `
  --dest dist

# Installer .exe (membutuhkan WiX Toolset terpasang):
jpackage --type exe `
  --name Animon `
  --input dist\input `
  --main-jar animon.jar `
  --main-class animon.gui.MainFrame `
  --app-version 1.0.0 `
  --win-shortcut `
  --win-menu `
  --dest dist
```

### Linux (`app-image` atau paket `.deb`)
```bash
mkdir -p dist/input
cp target/animon.jar dist/input/animon.jar

# Direktori aplikasi mandiri:
jpackage --type app-image \
  --name Animon \
  --input dist/input \
  --main-jar animon.jar \
  --main-class animon.gui.MainFrame \
  --app-version 1.0.0 \
  --dest dist

# Paket .deb (Debian/Ubuntu):
jpackage --type deb \
  --name animon \
  --input dist/input \
  --main-jar animon.jar \
  --main-class animon.gui.MainFrame \
  --app-version 1.0.0 \
  --linux-shortcut \
  --dest dist
```

## 5. Pengaturan Firewall untuk Port `5000/TCP`

Jika Client mengalami timeout saat menghubungkan ke IP LAN Laptop Host (sementara uji `127.0.0.1` berhasil), izinkan koneksi masuk port `5000/TCP` pada Laptop Host:

### Windows Defender Firewall (PowerShell Administrator)
```powershell
New-NetFirewallRule -DisplayName "Animon LAN Host (TCP 5000)" -Direction Inbound -Protocol TCP -LocalPort 5000 -Action Allow -Profile Private
```
Pastikan profil jaringan Wi-Fi pada kedua laptop disetel ke **Private** (bukan Public), atau ubah `-Profile Private` menjadi `-Profile Private,Public` bila bermain lewat hotspot sementara.

### Linux (`ufw` / `firewalld`)
```bash
# Ubuntu / Debian (ufw):
sudo ufw allow 5000/tcp

# Fedora / RHEL (firewalld):
sudo firewall-cmd --add-port=5000/tcp --permanent
sudo firewall-cmd --reload
```
