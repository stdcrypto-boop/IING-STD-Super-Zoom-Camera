# Status proyek — 1 Desember 2026

Versi 0.2 untuk uji fisik Redmi Note 13 Pro Plus. Cadangan versi 0.1 ada di branch `backup-before-camera2` pada commit `62cb3ca5b4be3c74325c923e7284d8aa80971053`.

Versi lama membesarkan PreviewView setelah batas CameraX dan menerapkan sharpening GPU pada hasil pembesaran tersebut. Foto memakai beberapa bitmap dan inferensi opsional. Pemrosesan foto itu tidak meningkatkan detail yang terlihat langsung dalam preview.

- Zoom hanya melalui Camera2 melalui CameraX. Slider logaritmik dan pinch menggabungkan permintaan tiap 32 ms. Batas aplikasi 8× atau batas kamera jika lebih rendah. Rasio ini masih dapat melibatkan crop digital yang dilakukan hardware atau HAL.
- Preview menampilkan seluruh frame dengan FIT_CENTER. Pilihan kamera menggunakan ID yang bisa dibuka CameraX. Diagnostik Camera2 memuat kamera fisik yang dilaporkan, sensor, rentang zoom dan ukuran stream.
- Preview atau video meminta stabilisasi yang didukung. OIS diminta jika mode elektronik yang sesuai tidak tersedia, dan sesi mencoba konfigurasi standar jika kombinasi pilihan gagal dibuka.
- Foto ditulis langsung sebagai JPEG ke MediaStore. Resolusi standar memprioritaskan sekitar 12 MP dan resolusi maksimum kompatibel bisa dipilih. Video memprioritaskan FHD dengan HD jika status termal minimal moderat ketika sesi dibuka. Perekaman baru ditahan jika status termal parah. Perlindungan termal Android tetap aktif.
- Tap fokus, kunci fokus tengah, fokus infinity jika didukung, lampu, dan preset eksposur dipertahankan. Mode Detail lama menggunakan pemrosesan buatan dan diganti preset Siang.

## Verifikasi

CI menjalankan tes ZoomPolicy dengan semua posisi slider, merakit APK debug dan memverifikasi tanda tangan. Uji Redmi belum dilakukan. Bandingkan preview pada 1×, 2×, 3× dan 5× dengan kamera bawaan pada objek dan cahaya yang sama. Cek fokus jauh, ganti kamera, foto, rekaman dengan audio, stabilisasi sambil berjalan dan suhu selama rekaman. Ukuran dan mode yang dilaporkan hardware dapat berbeda antarperangkat dan versi firmware.
