# AMOLED Pixel Guard (Optimize untuk Samsung Galaxy Note20 Ultra)

Aplikasi Android Native (Kotlin) untuk mencegah *burn-in* pada layar Dynamic AMOLED 2X dengan melapisi seluruh layar menggunakan *overlay* pola papan catur (*checkerboard*) berbasis akselerasi GPU (`BitmapShader`) yang bergantian hidup dan mati secara berkala.

## Fitur Utama
- **Overlay Persisten Lintas Aplikasi:** Menggunakan `TYPE_APPLICATION_OVERLAY` dengan `FLAG_NOT_TOUCHABLE` sehingga sentuhan layar tetap berfungsi normal di aplikasi apa pun.
- **Optimasi Matriks PenTile Note20 Ultra:** Mendukung pola `1x1`, `2x2` (default untuk susunan Diamond PenTile WQHD+ 1440x3088), dan `4x4`.
- **Full Cutout Support:** Merambah hingga area kamera *punch-hole*, *Status Bar*, dan *Navigation Bar*.

