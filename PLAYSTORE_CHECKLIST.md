# Panduan Lengkap Upload NoteKita ke Google Play Console

Semua aset, konfigurasi signing, dan file rilis **NoteKita** (`com.bangunstudio.notekita`) tersedia di folder `playstore_assets/` dan `app/src/main/play/`.

---

## 1. File yang Sudah Siap Upload
| Komponen | Lokasi File | Keterangan |
|---|---|---|
| **Release AAB (Signed)** | `playstore_assets/NoteKita-v1.0.0-playstore.aab` | Siap upload ke Play Console |
| **Release APK (Signed)** | `playstore_assets/NoteKita-v1.0.0-release.apk` | Untuk instal/sebar manual di HP Android |
| **Debug APK (Tes HP)** | `playstore_assets/NoteKita-v1.0.0-debug.apk` | Untuk tes internal |
| **App Icon (512×512)** | `playstore_assets/icon_512.png` | PNG 32-bit |
| **Feature Graphic (1024×500)** | `playstore_assets/feature_1024x500.png` | Banner promosi Play Store |
| **Phone Screenshots (1080×1920)** | `playstore_assets/screenshot_1_home.png` s.d. `screenshot_4_tasks.png` | 4 screenshot siap upload |
| **Privacy Policy HTML** | `docs/index.html` | Siap di-host (Netlify / GitHub Pages) |
| **Listing Teks Indonesia** | `app/src/main/play/listings/id/` | Judul (24 kar), singkat (76 kar), lengkap |

---

## 2. Langkah Upload Pertama Kali di Play Console Web
*(Google Play API hanya bisa mengupdate aplikasi yang entri pertamanya sudah dibuat di web Play Console)*

1. **Siapkan URL Privacy Policy**:
   - Host `docs/index.html` di Netlify / GitHub Pages dan salin URL publiknya.
2. **Buat Aplikasi Baru** di [Google Play Console](https://play.google.com/console):
   - **App name:** `NoteKita - AI Note Taker`
   - **Default language:** `Indonesian (id)`
   - **App or game:** `App`
   - **Free or paid:** `Free`
3. **Isi Bagian App Content (Kepatuhan):**
   - **Privacy Policy:** Masukkan URL `docs/index.html` yang sudah live.
   - **App access:** *All functionality is available without special access* (tidak perlu login).
   - **Ads:** *No, my app does not contain ads*.
   - **Content rating (IARC):** Kategori *Utility, Productivity, Communication, or Other* → rating **Semua Umur / Everyone (3+)**.
   - **Target audience:** `18 and over` (atau `13-15, 16-17, 18 and over`).
   - **Data safety:**
     - Seluruh catatan & rekaman audio disimpan lokal di perangkat. Apabila pengguna memilih mode AI Cloud (opsional), teks dikirim langsung ke endpoint API pilihan pengguna dengan API key miliknya sendiri.
   - **Permissions declaration:** Jelaskan `RECORD_AUDIO` dipakai untuk merekam suara rapat dan dikte suara ke teks atas perintah pengguna.
4. **Isi Store Listing (`Main store listing`):**
   - Salin judul, deskripsi singkat, dan deskripsi lengkap dari `app/src/main/play/listings/id/`.
   - Upload `icon_512.png`, `feature_1024x500.png`, dan 4 file `screenshot_*.png`.
   - **App category:** `Productivity`.
5. **Upload `.aab` ke Track Testing:**
   - Buka **Testing → Internal testing** (atau **Closed testing** untuk akun personal baru).
   - Upload `playstore_assets/NoteKita-v1.0.0-playstore.aab`.
   - Simpan & kirim untuk review.

---

## 3. Update Versi Berikutnya Secara Otomatis (1 Perintah)
Setelah aplikasi dibuat sekali di Play Console:
1. Aktifkan **Google Play Android Developer API** di Google Cloud Console.
2. Buat Service Account → download JSON key → simpan sebagai `NoteKita/play-service-account.json`.
3. Undang email Service Account di Play Console → *Users and permissions* dengan role **Release Manager**.
4. Setiap kali ada update `versionCode`, jalankan:
   ```powershell
   .\auto-upload-playstore.ps1 -Track internal -IncludeListing
   ```
