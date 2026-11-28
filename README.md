# PISMAM TV

Windows PC paylaşımındaki (SMB) video ve resimleri **tam ekran, sırayla** oynatan Android uygulaması. Raspberry Pi üzerinde çalışan Android (ör. Emteria) için tasarlandı; herhangi bir Android cihazda da çalışır.

Reklam ekranları, bilgi panoları ve tanıtım döngüleri gibi kullanımlar için pratik bir çözüm: içeriği bir bilgisayarda yönetirsiniz, cihaz açıldığında otomatik olarak oynatmaya başlar.

## Özellikler

- **Açılış ekranı:** 30 saniye animasyonlu logo ve karşılama yazısı. Ekrana çift dokunarak ayarlara geçilir.
- **Ağdan oynatma:** Videolar SMB/CIFS üzerinden akar, cihaza kopyalanmadan oynatılır.
- **Yerel kopyalama (isteğe bağlı):** Cihazın boş alanı hesaplanır, içerik sığıyorsa cihaza kopyalanıp internetsiz de oynatılabilir.
- **Resimler:** jpg, png, webp ve bmp dosyaları, ayarlanabilir süreyle gösterilir.
- **Geçiş animasyonları:** Yok, Solma, Kaydırma, Yakınlaşma.
- **Oynatma sırası:** Dosyalar işaretlenir ve ▲ ▼ ile sıralanır. Liste bitince baştan başlar.
- **Ekran yönü:** Yatay veya dikey, sabit olarak seçilebilir.
- **Açılışta otomatik başlatma:** Cihaz açıldığında uygulama kendiliğinden başlar.
- **Hata toleransı:** Açılamayan dosya 3 saniye sonra atlanır, ağ kesilirse uygulama yeniden dener.

## Gereksinimler

- Android 7.0 (API 24) veya üzeri
- Aynı yerel ağda, SMB paylaşımı açık bir Windows bilgisayar (Windows 10/11)
- Yerel kopyalama için cihazda yeterli boş alan

## Kurulum

### 1. Windows paylaşımını hazırlayın

1. Video ve resim klasörünüzü paylaşın: **Özellikler > Paylaşım > Gelişmiş Paylaşım**.
2. Kullanıcınıza **Okuma** izni verin.
3. Anonim (şifresiz) giriş istiyorsanız Windows'ta misafir erişimini açmanız gerekir. Bu bir güvenlik riskidir; yalnızca güvenilen yerel ağlarda kullanın. Şifreli giriş önerilir.

Uygulama SMB2/SMB3 kullanır; Windows'un varsayılan ayarları yeterlidir.

### 2. APK'yı derleyin (geliştiriciler için)

Gereksinimler: JDK 17 ve Android SDK (compileSdk 36).

1. `local.properties` dosyası oluşturun ve Android SDK yolunu yazın:

   ```properties
   sdk.dir=C\:/Users/KULLANICI/AppData/Local/Android/Sdk
   ```

2. Derleyin:

   ```powershell
   .\gradlew.bat :app:assembleDebug
   ```

   Çıktı: `app\build\outputs\apk\debug\app-debug.apk`

Ya da Android Studio'da projeyi açıp **Build > Build APK(s)** seçin.

### 3. Cihaza kurun

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Raspberry Pi için ADB ağ üzerinden de bağlanabilir (`adb connect <cihaz-ip>:5555`).

## Kullanım

1. Uygulamayı açın; 30 saniyelik açılış ekranı gelir.
2. Ekrana **çift dokunun**, ayarlar açılır.
3. **Paylaşım yolunu** girin, örneğin `\\192.168.1.10\Videolar` veya `\\BILGISAYAR\Ortak\reklam`.
4. Gerekiyorsa kullanıcı adı ve şifreyi girin ya da anonim girişi seçin.
5. **Listeyi yükle**'ye basın. Klasördeki videolar ve resimler listelenir.
6. Oynatılacakları işaretleyin ve ▲ ▼ ile sırasını ayarlayın.
7. İsteğe bağlı ayarlar:
   - **Cihaza kopyala:** Açıkken boş alan kontrol edilir. Sığıyorsa tüm liste otomatik seçilir.
   - **Resim süresi:** Her resmin kaç saniye görüneceği.
   - **Animasyon:** Resim geçiş efekti.
   - **Ekran yönü:** Yatay veya dikey.
8. **Kaydet ve oynat**'a basın. Oynatma tam ekran başlar.

Oynatma ekranında da çift dokunarak ayarlara dönebilirsiniz.

## Açılışta otomatik başlatma

Uygulama, cihaz açılınca otomatik başlar. Daha güvenilir sonuç için PISMAM TV'yi cihazın **varsayılan ana ekranı** olarak seçebilirsiniz: Ana ekrana bastığınızda çıkan seçimde "PISMAM TV" ve "Her zaman" seçeneğini işaretleyin.

## Bilinen sınırlamalar

- Şifre cihazın uygulama alanında düz metin olarak saklanır. Güvenilen, kısıtlı bir ağda kullanılması amaçlanmıştır.
- Dosya adında `#` veya `?` geçen dosyalar oynatılamayabilir.
- Raspberry Pi 4 H.264'ü donanımla çözer. Pi 5'te H.264 yazılımsal çözülür; yüksek çözünürlükte HEVC (H.265) daha akıcıdır.
- Kopyalama sırasında ağ kesilirse o dosya yarım kalır ve tekrar kopyalanır.
- Cihaz yeniden başlatıldığında, uygulama "zorla durdur" ile kapatılmışsa otomatik başlamaz; bir kez açmanız yeterlidir.

## Proje yapısı

```
app/src/main/java/com/pismam/tv/
  SplashActivity.kt     Açılış ekranı ve logo animasyonu
  SettingsActivity.kt   Paylaşım, kopyalama, animasyon ve sıra ayarları
  PlayerActivity.kt     Video ve resim oynatıcı
  BootReceiver.kt       Cihaz açılışında başlatma
  VideoAdapter.kt       Medya listesi (işaretleme ve sıralama)
  Ui.kt                 Tam ekran, dokunma ve ekran yönü yardımcıları
  data/                 Ayar saklama ve medya modelleri
  net/SmbClient.kt      SMB bağlantısı ve dosya listeleme
  net/SmbDataSource.kt  ExoPlayer için ağdan akış kaynağı
  net/LocalMedia.kt     Yerel kopyalama ve boş alan kontrolü
```

Kullanılan kütüphaneler: [Media3 / ExoPlayer](https://developer.android.com/media/media3), [jcifs-ng](https://github.com/AgNO3/jcifs-ng) (SMB), Kotlin Coroutines, AndroidX.

## Lisans

Lisans henüz belirlenmedi.
