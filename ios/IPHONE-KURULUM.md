# Cihazio – iPhone'a yükleme (Mac + Xcode)

Gerekenler: Xcode (App Store'dan, ücretsiz), Apple hesabı (ücretsiz), iPhone ve kablosu.

## 1. Projeyi açın
1. `Cihazio-iPhone-proje.zip` dosyasını Mac'te açın (ya da depoyu indirin).
2. `ios/iosApp/iosApp.xcodeproj` dosyasına çift tıklayın; Xcode açılır.

## 2. İmza (bir kez)
1. Xcode › **Settings › Accounts** › sol alttaki **+** › **Apple ID** ile kendi Apple hesabınızla girin.
2. Soldaki listede en üstteki **iosApp**'e, ortadaki **TARGETS › iosApp**'e, üstteki **Signing & Capabilities** sekmesine tıklayın.
3. **Team** kutusundan adınızın yanında "(Personal Team)" yazanı seçin.
4. "Bundle identifier ... is not available" derse **Bundle Identifier**'ı `com.cihazio.app.adiniz` gibi değiştirin.

## 3. iPhone'u hazırlayın (bir kez)
1. iPhone'u kabloyla Mac'e takın, "Bu bilgisayara güvenilsin mi?" sorusuna **Güven** deyin.
2. iPhone'da **Ayarlar › Gizlilik ve Güvenlik › Geliştirici Modu**'nu açın (telefon yeniden başlar).

## 4. Yükleyin
1. Xcode'un üstündeki cihaz listesinden kendi iPhone'unuzu seçin.
2. Sol üstteki **▶ (Run)** düğmesine basın.
   - İlk derleme **10–20 dakika** sürebilir: gerekli Java ve Kotlin araçları bir kez indirilir. Sonrakiler birkaç dakika.
3. Telefonda "Güvenilmeyen Geliştirici" derse: **Ayarlar › Genel › VPN ve Cihaz Yönetimi** › Apple hesabınız › **Güven**. Sonra Cihazio'yu açın.

## Bilinmesi gerekenler
- Derleme "Error occurred during initialization of VM" ya da "Unable to load native library" derse: Java bozuk inmiştir. Yeni sürümde derleme bunu kendisi fark edip Java'yı yeniden indirir; olmazsa Terminal'de proje klasöründe `rm -rf ios/.jdk` yazıp tekrar ▶'ye basın.
- Ücretsiz Apple hesabıyla yüklenen uygulama **7 gün** çalışır; sonra iPhone'u takıp ▶'ye yeniden basmak yeterlidir (kayıtlar silinmez, sunucuda da durur).
- Yıllık 99 $'lık Apple Developer hesabıyla TestFlight üzerinden 1 yıllık, kablosuz kurulum ve çalışanlara dağıtım yapılabilir.
- Sürüm 8.6 (Android'deki 8.6 ile aynı özellikler). Çalışanlar: giriş ve eşitleme, tamir / alım-satım / stok / kasa / cari hesap, dış servis ve teknisyenler, fiyat listesi, hatırlatmalar, raporlar, kamerayla barkod okuma (IMEI, stok barkodu, stok sayımı; fener düğmesiyle), galerideki fotoğraftan IMEI okuma, cihaz fotoğrafı çekme ve galeriden seçme, kimliği kamerayla otomatik çekme (TC no ve ad okunur), rehberden kişi seçme, yedeği kaydetme/yükleme ve Excel'den telefon aktarma (Dosyalar uygulamasıyla), e-Devlet sorgusu, etiket tasarımı ve Wi-Fi etiket yazıcısı, WhatsApp mesajları, teslim fişi ve alış/satış belgesi (imzalı PDF; iPhone'un paylaşma menüsüyle WhatsApp'a gönderme, AirPrint ile yazdırma), Excel dosyası, durum bağlantısı (QR), mağazalar ve çalışanlar. Klavye, formda boş bir yere dokununca kapanır. Tamir, alım-satım ve stok listelerinde karta uzun basarak (ya da “Seç” ile) birden çok kaydı seçip silebilirsiniz. Cihaz teslim edilince müşteriye WhatsApp'tan teslim mesajı gönderebilirsiniz; “Teslim edildi” durumu elle seçilmez, “Teslim et” düğmeleriyle verilir. Sağ üstte anlık dolar kuru (Harem Altın; alınamazsa TCMB) görünür, dokununca TL – Dolar çevirici açılır. “Müşteriler” bölümünde müşteriyi adla, telefonla, modelle ya da IMEI ile arayıp geçmiş tamirlerini ve alım-satımlarını görebilirsiniz. İmza alanı ekranın çoğunu kaplar. Müşteriler bölümündeki + düğmesiyle müşteri eklenir. Yeni tamir ya da telefon alım formu yanlışlıkla kapanırsa yazılanlar kaybolmaz; sağ üstteki “Temizle” ile form boşaltılır. Kayıt formlarında ad alanının yanındaki “Müşteri seç” düğmesiyle kayıtlı müşterinin adı ve telefonu doldurulur. Özet'in en üstündeki “Günlük özet” kartı seçilen günün gelir-giderini, gelen ve teslim edilen cihazları, alınan ve satılan telefonları gösterir. Telefon alırken RAM girilebilir; satış etiketi tasarımında “RAM” alanı eklenebilir. iPad gibi geniş ekranlarda solda sabit menü bulunan masaüstü düzeni açılır. Silinen tamir, telefon ve stok kayıtlarının kasa ve cari hesap hareketleri de silinir.
- İlk barkod okumada iPhone kamera izni sorar: **İzin Ver** deyin. Yanlışlıkla reddedildiyse okuyucudaki **Ayarlar** düğmesi veya Ayarlar › Cihazio › Kamera.
- Android'deki bütün özellikler iPhone'da da var.
- Fişler iPhone'da sayfa resmi olarak PDF'e gömülür (yazdırması ve okunması aynıdır, yalnızca yazı seçilemez).

## Sorun olursa
Xcode'un altındaki hata penceresindeki ilk kırmızı satırın ekran görüntüsünü gönderin.
