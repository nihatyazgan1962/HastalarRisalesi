# Hastalar Risalesi (Android)

Hastalık ve sıkıntı anlarında gönüllere ferahlık, kalplere teselli...

Bediüzzaman Said Nursi Hazretleri'nin Risale-i Nur Külliyatı'ndan **Hastalar Risalesi** (25. Lem'a), hastalarımız ve yakınları için sade, göz yormayan ve kolay kullanımlı bir Android uygulaması olarak hazırlanmıştır.

İster okuyun, ister gözlerinizi dinlendirerek sesli dinleyin. İnternet bağlantısına ihtiyaç duymadan her yerde yanınızda.

---

## Öne Çıkan Özellikler

- **25 Devâ'nın Tamamı ve Sesli Dinleme:** Tüm bölümleri okuyabilir veya telefonunuzun ekranı kapalıyken bile yerleşik ses kayıtlarıyla huzurla dinleyebilirsiniz.
- **Dokunarak Kelime Anlamı (Lügatçe):** Okurken anlamını merak ettiğiniz kelimelerin üzerine dokunarak anlamını anında görebilir, ayrıca tüm kelimelere **Lügatçe** sekmesinden ulaşabilirsiniz.
- **Bugün Nasılsınız?:** O anki ruh halinize göre size en uygun teselli bölümünü kolayca bulabilir, her gün için önerilen Devâ'yı okuyabilirsiniz.
- **Şifa Duaları ve Zikirmatik:** Hastalar için şifa dualarına tek dokunuşla ulaşabilir, sesli dinleyebilir ve dahili zikirmatik ile tesbihatınızı rahatça takip edebilirsiniz.
- **Günlük Hatırlatmalar:** Günün dilediğiniz saatlerinde (sabah, öğle, akşam) sizi teselli edecek günlük hatırlatmalar kurabilirsiniz.
- **Göz Yormayan Rahat Okuma:** Yazı boyutunu dilediğiniz gibi büyütüp küçültebilir, tam ekran okuyabilir ve akşamları rahat okumak için **Gece Modu**'nu açabilirsiniz.
- **Favoriler ve Hızlı Geçiş:** Sevdiğiniz bölümleri favorilerinize ekleyebilir, içindekiler (**Fihrist**) listesinden istediğiniz Devâ'ya anında geçebilirsiniz.
- **Tamamen İnternetsiz ve Reklamsız:** Uygulama internet izni gerektirmez ve hiçbir reklam içermez.

---

## Teknik Bilgiler

- **Platform:** Android (minSdk 24 / Android 7.0+, targetSdk 34)
- **Teknoloji:** Kotlin + Jetpack Compose (Material 3)
- **Paket Adı:** `com.nihatyazgan.hastalarrisalesi`
- **Ses ve Bildirimler:** 25 Devâ için yerleşik ses dosyaları (`res/raw/*.ogg`), dualar için Türkçe TTS desteği (cihazda Türkçe ses verisi yüklü olmalıdır) ve zamanlanmış günlük hatırlatmalar.
- **İçerik Yapısı:** Bölüm metinleri ve ruh haline göre öneri eşleşmeleri (`moods`) `app/src/main/java/com/nihatyazgan/hastalarrisalesi/Content.kt` dosyasında, kelime anlamları `Lugat.kt` dosyasında yer alır.

---

## Kurulum ve Derleme (Geliştiriciler İçin)

### Android Studio ile Çalıştırma

1. Android Studio'da **File > Open** ile proje klasörünü açın.
2. Gradle senkronizasyonu tamamlandığında **Run ▶** ile uygulamayı çalıştırın.

### Tek Komutla Release APK Derleme (Android Studio'suz)

Sisteminizde **JDK 17** kurulu olmalıdır. Proje klasöründe aşağıdaki komutu çalıştırın:

- **Windows (Çift Tıklama / CMD):**
  `apk-yap.bat` dosyasına çift tıklayın veya komut satırından çalıştırın:
  ```bat
  apk-yap.bat
  ```
- **Windows (PowerShell):**
  ```powershell
  powershell -ExecutionPolicy Bypass -File apk-yap.ps1
  ```
- **macOS / Linux:**
  ```bash
  bash apk-yap.sh
  ```

Android SDK ve derlenen imzalı APK (`Hastalar Risalesi.apk`) varsayılan olarak `%USERPROFILE%\gemini` (macOS/Linux: `~/gemini`) klasörüne yerleştirilir. Farklı bir klasör belirtmek için:

- **Windows (BAT):** `apk-yap.bat -Klasor C:\yol\Gemini`
- **Windows (PowerShell):** `powershell -ExecutionPolicy Bypass -File apk-yap.ps1 -Klasor C:\yol\Gemini`
- **macOS / Linux:** `bash apk-yap.sh /klasor/yolu`

---

*Tüm hastalarımıza Rabbimizden acil şifalar, yakınlarına sabır ve metanet dileriz.*
