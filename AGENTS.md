# Notera — Kalıcı Geliştirme, Açık Kaynak ve Sürüm Kuralları

Bu kurallar Notera (`/home/ertugrul/.gemini/antigravity/scratch/InkNote` — `Ertugrul30/Notera`) üzerinde yapılan tüm çalışmalarda geçerlidir:

## 1. Açık Kaynak ve Güvenlik (GPL-3.0)
- `Ertugrul30/Notera` herkese açık (public) ve **GNU GPL-3.0** lisanslı bir açık kaynak deposudur (`LICENSE` korunmalıdır).
- **Gizli dosyalar asla commit/push edilmez:** `keystore.properties`, `keystore/`, `*.jks`, `*.keystore`, `local.properties`, `.env*`, `build/`, `.gradle/` ve `*.apk` dosyaları her zaman `.gitignore` içinde kalır ve her `git push` öncesinde `git diff --cached --name-only` ile kontrol edilir.

## 2. Derleme, Test ve APK Doğrulama
- Derleme ortamı: `JAVA_HOME=/home/ertugrul/Android/jdk-17` ve `/home/ertugrul/Android/gradle-8.10.2/bin/gradle`.
- Her geliştirme/faz sonunda `testDebugUnitTest assembleRelease --no-daemon` çalıştırılarak birim testleri ve R8 release derlemesi doğrulanır.
- Üretilen release APK için **16 KB sayfa hizalama** (`zipalign -c -P 16 4`) ve **`CN=Notera` imzası** (`apksigner verify`) kontrol edilir; güncel APK `/home/ertugrul/İndirilenler/Notera.apk` konumuna kopyalanır.

## 3. Sürüm Yayınlama (GitHub Release) Akışı
- Sürüm biçimi **`2.0`** ile başlayarak **iki haneli** (`X.Y`) olarak sürdürülür ve her sürümde `0.1` artar (`2.0 → 2.1 → 2.2 → ...`, `2.0.0` formatı kullanılmaz).
- `versionCode` / `versionName` yükseltme ve GitHub Release yayını **yalnızca kullanıcı tablet testini tamamlayıp "Yayınla" onayı verdiğinde** yapılır.
- Her yeni sürümde sıralama zorunludur:
  1. Önce güncel kaynak kodlar ve sürüm numarası değişikliği `main` dalına commit + push edilir.
  2. Ardından bu commit üzerinden sürüm etiketi (ör. `V2.0`) oluşturulur ve GitHub Release (`gh release create`) ile imzalı `Notera.apk` eklenerek yayınlanır (böylece her sürümün `Source code (zip/tar.gz)` arşivi o sürümün tam açık kaynak kodunu içerir).
