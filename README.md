<p align="center">
  <img src="docs/images/banner.svg" alt="Asya Fly: kanatlı gülen yüz potaya doğru uçuyor" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.2.10">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose, Material 3">
</p>

**Asya Fly**, çocuklar için yapılmış, tek dokunuşla oynanan bir Android oyunu. Kanatlı topu uçur, potalardan geçir, 5 dakikada en yüksek skoru yap. Topun yüzüne istediğin fotoğrafı koyabilirsin.

<p align="center">
  <img src="docs/images/oynanis.gif" alt="Oynanış: top uçuyor ve basket atıyor" width="260">
</p>

## Nasıl oynanır?

- **Dokun:** Top her dokunuşta kanat çırpıp yükselir.
- **Basket at:** Turuncu pota sıradaki hedeftir. Topun çemberden yukarıdan aşağıya geçmesi gerekir.
- **Yanmak yok:** Top yere değince zıplar, kaçan pota oyunu bitirmez. Oyun yalnızca süre dolunca biter.

| Ne oldu? | Puan |
| --- | --- |
| Çembere değerek basket | +1, seri sıfırlanır |
| Çembere değmeden basket ("Harika!") | İlki +2, art arda geldikçe +3, +4, +5… |
| Kaçan pota | Puan gitmez, seri sıfırlanır |

İlk 8 potadan sonra çemberler eğik gelebilir.

## Hava durumları

Hava ana menüden seçilir. Yalnızca görünümü değiştirir, zorluğu etkilemez.

| ☀️ Güneşli | 🌙 Gece | 🌪️ Fırtına | ⛄ Karlı |
| :---: | :---: | :---: | :---: |
| <img src="docs/images/gunesli.png" alt="Güneşli havada oyun" width="200"> | <img src="docs/images/gece.png" alt="Gece, ay ve yıldızlar altında oyun" width="200"> | <img src="docs/images/firtina.png" alt="Yağmur ve kasırgada oyun" width="200"> | <img src="docs/images/karli.png" alt="Kar altında, kardan adamlarla oyun" width="200"> |

## Ekranlar

| Ana menü | Seçenekler | Rekorlar |
| :---: | :---: | :---: |
| <img src="docs/images/menu.png" alt="Ana menü" width="220"> | <img src="docs/images/secenekler.png" alt="Fotoğraf seçenekleri" width="220"> | <img src="docs/images/rekorlar.png" alt="En yüksek rekor" width="220"> |

**Seçenekler** ekranında üç ayrı fotoğraf seçilebilir: oyunda görünen yüz, basket olunca kısa süre görünen yüz ve Rekorlar ekranındaki yüz. Fotoğraf seçilmezse gülen yüz kullanılır.

> 🔒 Seçilen fotoğraflar yalnızca cihazda saklanır ve bulut yedeğine girmez. Uygulama internet izni istemez.

## Kurulum

Projeyi Android Studio'da açıp **Run**'a basman yeterli. Android 8.0 (API 26) veya üstü bir cihaz ya da emülatör gerekir.

Komut satırından:

```bash
git clone https://github.com/mehmetalikoker/AsyaFly.git
cd AsyaFly
./gradlew installDebug        # bağlı cihaza kurar
./gradlew testDebugUnitTest   # oyun motoru testlerini çalıştırır
```

Windows'ta (PowerShell) `./gradlew` yerine `.\gradlew.bat` kullan.

## Kod yapısı

Oyun motoru hazır bir kütüphane kullanmaz. Oyun sahnesi Compose `Canvas` ile çizilir, ses efektleri de kodla üretilir.

| Dosya | Görevi |
| --- | --- |
| [`GameEngine.kt`](app/src/main/java/com/example/asyafly/GameEngine.kt) | Fizik, çarpışma, puan ve süre. Ayarlar `Tuning` içinde |
| [`GameRenderer.kt`](app/src/main/java/com/example/asyafly/GameRenderer.kt) | Top, pota, zemin ve konfeti çizimi |
| [`Weather.kt`](app/src/main/java/com/example/asyafly/Weather.kt) | Hava durumları ve efektleri |
| [`GameSounds.kt`](app/src/main/java/com/example/asyafly/GameSounds.kt) | Kodla üretilen sesler |
| [`FacePhoto.kt`](app/src/main/java/com/example/asyafly/FacePhoto.kt) | Fotoğraf kırpma ve saklama |
| [`MenuScreens.kt`](app/src/main/java/com/example/asyafly/MenuScreens.kt) | Seçenekler, Rekorlar ve Aile ekranları |
| [`MainActivity.kt`](app/src/main/java/com/example/asyafly/MainActivity.kt) | Uygulama akışı ve oyun ekranı |

Süreyi, hızı veya pota aralığını değiştirmek için `GameEngine.kt` içindeki `Tuning` değerlerini düzenle.
