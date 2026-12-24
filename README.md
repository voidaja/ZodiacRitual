# ZodiacRitual — Source untuk Paper 1.20.1

**Kebutuhan:** Paper 1.20.1, Java 17, Maven.

## Build
Jalankan `mvn clean package`. JAR akan muncul di `target/ZodiacRitual-1.0.0.jar`.

## Command (OP saja)
- `/zodiac give <player> <astral|celestial|tidal|void|all>`
- `/zodiac setcenter` — simpan titik tengah di lokasi OP.
- `/zodiac start` — memerlukan empat pemain BERBEDA dalam radius ritual, masing-masing memegang satu artefak berbeda di tangan utama.
- `/zodiac cancel`
- `/zodiac reload`

Artefak: Astral Shard (Amethyst Shard), Celestial Core (Nether Star), Tidal Constellation (Prismarine Crystals), Void Echo (Echo Shard). Hasil: ASTRAL DOMINION (Nether Star bernama custom + lore + glint). Tidak memakai resource pack.

## GitHub Actions
Upload folder proyek ini ke repository GitHub. Workflow `.github/workflows/build.yml` akan membangun JAR setiap push atau saat dijalankan manual. Unduh hasilnya dari tab Actions > workflow run > Artifacts.

## Cutscene kamera
Saat `/zodiac start`, semua pemain dalam `ritual.viewer-radius` dipindahkan sementara ke satu titik pandang sinematik yang menghadap altar selama 6 detik. Arah kamera dikunci selama intro dengan teleportasi berulang, lalu pemain dikembalikan ke posisi awal sebelum animasi artefak dimulai. Ini adalah simulasi kamera server-side, bukan kontrol FOV/optical zoom; Paper tidak menyediakan API kamera bebas. Tidak membutuhkan mod atau resource pack.


## Batas area efek
- `ritual.radius`: jarak maksimum empat peserta dari pusat ritual.
- `ritual.viewer-radius`: jarak maksimum pemain yang dapat melihat partikel/item ritual, menerima judul, dan mendengar suara ritual. Pemain di luar area ini tidak menerima efek tersebut.
- Efek dikirim secara khusus kepada pemain yang berada di dalam area penonton.
