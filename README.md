# Dump Collage

Dump Collage, baskı ve sosyal medya için tasarlanan bir native Android kolaj editörü projesidir. A4 veya sosyal medya tuvaline galeriden birden fazla fotoğraf eklenebilir. Tuvalin altındaki numaralardan bir fotoğraf seçip tek parmakla taşıyabilir, iki parmakla ölçekleyebilir veya yerleşimini koruyarak değiştirebilirsiniz. Dışa aktarma ve kalıcı taslak kaydı henüz uygulanmadı.

## Çalıştırma

Projeyi Android Studio'da açıp Gradle senkronizasyonundan sonra `app` modülünü Android 6.0 veya üstü bir cihazda ya da emülatörde çalıştırın. Komut satırından debug APK oluşturmak için JDK 17 ve Android SDK Platform 35 kurulu ortamda `./gradlew assembleDebug` komutunu kullanın.

## Planlanan özellikler

- **A4 baskı:** Dikey veya yatay, gerçek 210 × 297 mm sayfa ölçüsünde PDF ya da 300 ppi PNG. Çıktı, ekran önizlemesi yerine orijinal fotoğraflardan üretilecek.
- **Sosyal medya:** Instagram Story ve gönderi, X (Twitter) gönderisi, 9:16 ve 16:9 tuvaller için PNG çıktısı.
- **Düzenleme:** Kolaj şablonları, serbest fotoğraf yerleşimi, ayarlanabilir kenarlıklar ve bulanıklaştırılabilen arka plan fotoğrafı.
- **Taslaklar:** Otomatik yerel kayıt; açılışta önceki projeye devam etme veya yeni proje başlatma.
- **Arayüz:** Kotlin, Jetpack Compose ve Material 3 Expressive; Türkçe ve İngilizce dil desteği.
