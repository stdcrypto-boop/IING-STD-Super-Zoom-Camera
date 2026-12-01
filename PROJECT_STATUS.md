# Status proyek — 1 Desember 2026

## Versi 0.3 untuk uji Redmi Note 13 Pro Plus

Cadangan 0.2: branch `backup-camera-0.2`, commit `9bea6418d4865721e60d3f96c069ffcbb9ed9a5a`.

- Batas 8× sebelumnya adalah kebijakan aplikasi. Versi 0.3 menggunakan Camera2 sampai 10× jika dilaporkan tersedia. Setelah batas HAL, satu pembesaran tampilan membawa preview hingga 50×. Label menunjukkan rasio HAL yang sedang digunakan. Pembesaran tambahan hanya membantu membidik. JPEG dan MP4 memakai framing Camera2.
- Preview foto mencari stream 4:3 sekitar 1920 × 1440 saat perangkat dingin. Saat sesi dibuka pada status termal moderat atau lebih tinggi, target sebelumnya 1440 × 1080 dipakai. Negosiasi ukuran aktual dan fallback tetap memakai CameraX. Pipeline video tetap memakai konfigurasi sebelumnya.
- Crop pada zoom tinggi dan upscaling stream bisa membatasi detail meskipun ukuran output besar. Diagnostik mencatat ukuran sensor standar dan maksimum, daftar stream, hasil crop dan zoom Camera2, status AF/AE, ISO, waktu eksposur, noise reduction, OIS serta EIS. Hasil crop dan rasio zoom dibaca bersama karena koordinat crop bisa berubah makna saat HAL memakai CONTROL_ZOOM_RATIO.
- Mode sensor maksimum hanya dilaporkan bila tersedia. Daftar JPEG atau preview dalam stream map maksimum saja belum membuktikan sesi preview dengan JPEG/video kompatibel di Redmi. Versi ini tidak memaksa sensor pixel mode, pengurangan noise agresif, atau sharpening. AF kontinu, eksposur otomatis dan kebijakan stabilisasi tetap memakai kamera. Area tap fokus diperkecil secara ringan pada zoom jauh dan dikonversi kembali ke koordinat preview saat pembesaran tambahan aktif.

## Verifikasi

CI menguji batas HAL, pembesaran tunggal, koordinat fokus, semua posisi slider dan tanda tangan APK. Bandingkan preview versi 0.2, 0.3, dan Xiaomi Camera pada 2×, 5×, 8× dan 10× dengan objek dan cahaya yang sama. Simpan diagnostik 0.3 setelah fokus stabil. Ketajaman, crop aktual, kualitas noise dan stabilisasi dibanding kamera bawaan menunggu uji fisik.
