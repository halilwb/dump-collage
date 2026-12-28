# Dump Collage

Dump Collage, baskı ve sosyal medya için bir Android kolaj editörüdür. Alt araç çubuğundaki **Yerleşim** panelinden serbest, yan yana, alt alta veya ızgara düzenini seçebilirsiniz. Şablonlar eklenen fotoğrafları sırayla hücrelere yerleştirir ve ortadan kırpar. Serbest düzende küçük önizlemesine dokunarak seçtiğiniz fotoğrafı tek parmakla taşıyabilir ve iki parmakla ölçekleyebilirsiniz.

**Dışa aktar** menüsünden dikey/yatay A4 için tek sayfalık PDF veya 300 ppi PNG (2480 × 3508 px veya tersi) kaydedebilirsiniz. Sosyal medya çıktıları PNG olarak kaydedilir: hikâye 1080 × 1920, kare 1080 × 1080, geniş 1920 × 1080 px. Son kolaj cihazda otomatik saklanır; ana ekrandan devam edebilir veya yeni bir tuval seçebilirsiniz.

**Kenarlık** aracında tüm fotoğrafların kenarlık kalınlığını kısa kenarlarının %0–10’u arasında ayarlayabilir, paletten renk seçebilir veya `#RRGGBB` kodu girebilirsiniz. %0 kenarlığı kapatır. Kenarlık taslak, PDF ve PNG ile korunur.

**Yerleşim** panelinde ayrıca *Solda vurgu*, *Üstte vurgu*, *Film şeridi* ve *Rastgele düzen* bulunur. Rastgele düzene yeniden dokunmak yeni bir dağılım üretir; sonuç taslakta saklanır. Rastgele düzen deneme akışı için [PhotoCollage](https://github.com/adrienverge/PhotoCollage), bölmeli şablon seçenekleri için [PuzzleView](https://github.com/wuapnjie/PuzzleView) incelendi.

**Arka plan** ile bir renk veya galeri fotoğrafı seçebilirsiniz. Şablon tüm tuvali kaplıyorsa *Fotoğraflar arası boşluk* ayarını artırarak arka planı görünür kılabilirsiniz. Arka plan fotoğrafını **Arka plan bulanıklığı** kaydırıcısıyla %0–100 arasında bulanıklaştırabilirsiniz; ayar taslakta, önizlemede ve PNG/PDF çıktısında korunur. Bir fotoğrafı kaldırmak için küçük önizlemesini seçip **Kaldır**’a dokunun; orijinal dosya galeride kalır.

Serbest düzende fotoğrafa dokunup **Fotoğrafı kırp** seçeneğini açın. Yatay ve dikey aralıklarla dört kenarı ayarlayın ve **Uygula**’ya dokunun. Şablonlarda doğrudan hücrede sürükleyebilir veya iki parmakla yakınlaştırabilirsiniz; komşu hücreler ve orijinal dosya değişmez.

**Ekle** ile galeriden bir veya birden fazla fotoğraf seçebilirsiniz. Şablonlarda **Takas**’a dokunup fotoğrafı başka hücreye sürükleyin veya sırayla iki hücreye dokunun. **Geri al / Yinele**, toplu ekleme ve takas dahil son 30 düzenleme adımını destekler. Bir sürükleme veya yakınlaştırma tek adımdır. Geçmiş yeni kolaj başlatılana veya uygulama işlemi sonlanana kadar tutulur.

**Izgara** düzeninde seçili fotoğrafın dört kenarındaki beyaz tutamaçları sürükleyerek yalnızca o fotoğrafın boyutunu yatayda ve dikeyde ayrı ayrı değiştirebilirsiniz. Komşu fotoğrafların çerçevesi değişmez; büyüyen fotoğraf diğerlerinin üzerine çıkar. Sonuç taslak, PDF ve PNG çıktısında korunur. Fotoğraf ekleyip çıkarınca ızgara eşit hücrelere döner.

Küçük önizlemeye **uzun basınca** o fotoğraf için kaldırma onayı açılır; yanlışlıkla silinen fotoğraf **Geri al** ile yerine döner.

**Pul · A4** tuvali, 2,1 × 2,5 cm delgeçle basılmak üzere A4 sayfasına sabit **6 × 8 = 48** hücre yerleştirir. Her fotoğraf hücresi 26 × 30 mm, hücre arası boşluk 5 mm’dir; sayfa kenarlarında yanlarda 14,5 mm, üst ve altta 11 mm pay kalır. Editörde her dolu hücrenin ortasında 21 × 25 mm’lik delgeç penceresi kesikli kılavuzla gösterilir; kılavuzlar çıktıya basılmaz. Fotoğraflar sırayla boş hücrelere yerleşir, hücre içinde sürüklenip yakınlaştırılabilir. 48 fotoğraf dolunca ekleme kapanır. Çıktı A4 PDF veya 300 ppi PNG (2480 × 3508 px) olarak alınır.

## Çalıştırma

Projeyi Android Studio'da açıp Gradle senkronizasyonundan sonra `app` modülünü Android 6.0 veya üstü bir cihazda ya da emülatörde çalıştırın. Komut satırından debug APK oluşturmak için JDK 17 ve Android SDK Platform 35 kurulu ortamda `./gradlew assembleDebug` komutunu kullanın.
