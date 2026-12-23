# Jadwal Adzan

Aplikasi Android pengingat waktu salat. Tanpa iklan. Jadwal dihitung di HP, tanpa internet.

## Fitur

- Tiap salat punya mode sendiri: bunyi adzan, getar, diam (notifikasi saja), atau mati.
- Suara adzan dari file audio pilihan sendiri, dengan file terpisah untuk Subuh.
- Lokasi awal Kaohsiung, bisa juga mengikuti lokasi HP.
- Lima metode perhitungan, pilihan mazhab untuk Asar, dan koreksi ±30 menit per salat.
- Alarm dipasang lagi setelah HP dinyalakan ulang.

## Membuat APK di GitHub

Setiap perubahan di branch `main` otomatis membuat APK. Kalau tab **Actions** sudah hijau,
unduh `JadwalAdzan.apk` dari halaman **Releases**.

## Pengaturan pertama

1. Izinkan notifikasi.
2. Ketuk **Suara adzan** dan pilih file adzan. Sebelum dipilih, yang berbunyi nada alarm HP.
3. Ketuk **Izinkan berjalan di latar belakang**. Di Xiaomi, Oppo, Vivo, dan Realme,
   aktifkan juga **Mulai otomatis** (autostart) di Setelan HP.
4. Coba **Tes pengingat** dengan layar terkunci.
5. Cocokkan jadwal dengan masjid setempat, lalu ubah metode atau koreksi menit bila perlu.

Adzan memakai volume **alarm**, jadi tetap berbunyi saat HP dalam mode senyap.
Setelah HP dinyalakan ulang, buka kuncinya sekali supaya alarm aktif lagi.

## Kunci tanda tangan

Kunci `app/adzan.keystore` tidak disimpan di sini selama repositori ini public. Tanpa kunci itu,
setiap APK dari GitHub memakai kunci sementara, jadi versi lama harus dihapus dulu sebelum memasang
versi baru. Kalau repositori dijadikan private, kunci bisa ditambahkan ke `app/adzan.keystore`
supaya APK baru langsung menimpa yang lama.
