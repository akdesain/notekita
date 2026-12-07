# Kebijakan Privasi — NoteKita

**Terakhir diperbarui:** Desember 2026  
**Pengembang:** Bangun Studio (`com.bangunstudio.notekita`)

NoteKita menghargai privasi Anda. Aplikasi ini dirancang dengan prinsip **local-first**: seluruh catatan, rekaman audio rapat, daftar tugas, dan proses perangkuman bawaan (*Smart Offline*) dijalankan dan disimpan **langsung di perangkat Anda** tanpa mengunggah data ke server pengembang.

## 1. Data yang Diproses
- **Catatan, Transkrip, & Daftar Tugas:** Disimpan secara lokal di penyimpanan internal aplikasi (`filesDir`) dan preferensi lokal (`SharedPreferences`).
- **Rekaman Audio Rapat:** File rekaman suara (`.m4a`) disimpan secara lokal di folder internal aplikasi (`filesDir/recordings`) dan tidak dikirim ke server pengembang.
- **Ekspor PDF & Teks:** File PDF notulen hanya dibuat di perangkat saat Anda menekan tombol ekspor/bagikan dan dikirim ke aplikasi tujuan yang Anda pilih sendiri.

## 2. Izin Aplikasi
- **Mikrofon (`RECORD_AUDIO`):** Digunakan hanya saat Anda menekan tombol **Rekam Audio** atau **Dikte Teks** untuk merekam suara rapat atau mengubah ucapan menjadi teks melalui layanan pengenalan suara sistem Android.
- **Internet (`INTERNET`):** Tidak dipakai saat Anda menggunakan mode bawaan **Smart Offline**. Izin ini hanya digunakan apabila Anda secara sukarela memilih penyedia AI Cloud (Google Gemini API atau OpenAI-compatible) dan memasukkan API key milik Anda sendiri di menu Pengaturan.

## 3. Penggunaan AI Cloud Opsional (BYOK)
- Jika Anda mengaktifkan **Google Gemini API** atau **OpenAI-compatible API**, API key Anda disimpan secara lokal di perangkat Anda.
- Teks catatan yang Anda pilih untuk dirangkum dikirim langsung dari perangkat Anda ke endpoint API penyedia AI pilihan Anda sesuai kebijakan privasi penyedia tersebut, tanpa melalui server perantara Bangun Studio.

## 4. Penyimpanan & Penghapusan Data
- Anda dapat mengedit, menghapus catatan beserta file rekamannya satu per satu di dalam aplikasi, atau menghapus seluruh data dengan mencopot (*uninstall*) aplikasi.

## 5. Iklan & Pelacak
- NoteKita **tidak** menampilkan iklan, **tidak** memakai SDK analitik pelacak, dan **tidak** menjual atau membagikan data pribadi pengguna ke pihak ketiga.

## 6. Kontak
Jika ada pertanyaan terkait kebijakan privasi ini, silakan hubungi pengembang melalui alamat email kontak resmi yang tertera di halaman Google Play Store NoteKita.
