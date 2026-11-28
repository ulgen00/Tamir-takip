# Tamir Defteri

Telefon tamircileri için cihaz takibi, kasa ve özet uygulaması (tek sayfa, `index.html`).
Veriler telefonun tarayıcısında (localStorage) saklanır.

## IMEI'den otomatik marka/model

Yeni cihaz kaydında IMEI yazıldığında ya da barkod tarandığında, IMEI'nin ilk 8 hanesi (TAC)
ile cihazın marka/modeli otomatik olarak "Cihaz (marka / model)" alanına yazılır.

Arama sırası:
1. **Kendi kayıtlarınız** – daha önce aynı TAC ile kaydettiğiniz model adı (düzeltmeleriniz önceliklidir).
2. **TAC veritabanı** – `tac/` klasörü (~275 bin TAC, 467 parça dosya). Sadece gereken küçük parça
   (en fazla ~70 KB) indirilir.

Veritabanı önce uygulamanın yanındaki `tac/` klasöründen, bulunamazsa
`cdn.jsdelivr.net/gh/ulgen00/Tamir-takip@main/tac/` adresinden okunur
(bu yedek adres yalnızca depo herkese açıksa çalışır).
Bu yüzden `index.html` ile `tac/` klasörünü birlikte yayınlayın (ör. GitHub Pages).

Alan elle doldurulmuşsa üzerine yazılmaz; bulunan model mesajda gösterilir.

### Veritabanını güncellemek

```
python3 tools/build_tac.py            # kaynaktan indirip tac/ klasörünü yeniden oluşturur
python3 tools/build_tac.py dosya.csv  # yerel CSV'den
```

Veri kaynağı: [MoazEb/tac-database](https://github.com/MoazEb/tac-database) (MIT lisansı, bkz. `tac/LICENSE`).

## e-Devlet IMEI kayıt sorgusu

IMEI 15 hane ve geçerli olduğunda uygulama, e-Devlet'teki BTK "IMEI Sorgulama" hizmetini otomatik
sorgular ve IMEI kutusunun altında sonucu gösterir: **Kayıtlı**, **Kayıtsız**, **Kapalı**
(kayıp/çalıntı/kapatılmış vb.) etiketi, e-Devlet'in durum metni ve sorgu tarihi. Sonuç cihaz kaydıyla
birlikte saklanır ve listede etiket olarak görünür. e-Devlet doğrulama kodu isterse kodun resmi ve bir
kutucuk açılır; kodu yazıp **Gönder**'e basarsınız.

Tarayıcı e-Devlet'e doğrudan bağlanamadığı için sorgu küçük bir Cloudflare Worker üzerinden yapılır
(`worker/imei-worker.js`). Kurulum:

1. Cloudflare panelinde **Workers & Pages → Create → Worker** ile yeni bir Worker açın
   (ör. adı `cep-atolyesi-imei`), **Edit code** ile `worker/imei-worker.js` içeriğini yapıştırıp
   **Deploy** deyin.
2. Worker'ın adresini (`https://cep-atolyesi-imei.<hesap>.workers.dev`) `index.html` içindeki
   `const EDV_API` satırına yazın (şu an: `https://cep-atolyesi-imei.hvt8b9y5zt.workers.dev`).
3. Uygulama `https://ulgen00.github.io` dışında bir adreste yayınlanıyorsa, Worker ayarlarında
   `ALLOWED_ORIGINS` değişkenine o adresi ekleyin (virgülle ayırarak birden fazla yazılabilir).

`EDV_API` boşken bu özellik görünmez. Sonuç bilgilendirme amaçlıdır; e-Devlet'in kendi notuna göre
kesin kayıt değildir.

## Online sistem (e-posta ve şifreyle giriş)

Android uygulaması 4.0'dan itibaren online çalışır: dükkanın kayıtları (tamir, alım-satım, stok, stok geçmişi, kasa)
sunucuda tutulur, dükkan sahibi ve çalışanları kendi e-posta adresi ve şifresiyle girer, hepsi aynı kayıtları görür.

- **Hesap oluşturma:** ilk ekranda "Hesap oluştur" ile dükkan adı, e-posta ve şifre yazılır; e-postaya gelen 6 haneli
  kod girilince hesap açılır (doğrulanmadan giriş yapılamaz; girişte kod ekranı yeniden gelir). Telefonda daha önce
  girilmiş kayıtlar yeni dükkan hesabına yüklenir.
- **Çalışanlar:** dükkan sahibi Ayarlar > Hesap > "Çalışan davet et" ile e-posta yazar; çalışana davet kodu gider
  (7 gün geçerli). Çalışan giriş ekranında "Şifremi unuttum / Davet kodum var" ile kodu girip kendi şifresini belirler.
  Sahip daveti tekrar gönderebilir ya da çalışanı silebilir.
- **Çalışan yetkileri:** sahip Ayarlar > Hesap > Çalışanlar > "Yetkiler" ile her çalışan için açıp kapatır:
  cihaz ekleme/düzenleme, tamir ücretini düzeltme, teslim et, cihaz silme; telefon alma, satma, fiyat düzeltme, silme;
  stoğa ekleme, adet değiştirme, fiyat düzeltme, stoktan satış, stok silme; Kasa/Özet/kârı görme, kasa kaydı düzenleme;
  yedekten geri yükleme (`Perms.kt`). Yeni kayıtta fiyat yazmak serbest, "fiyat düzeltme" kayıtlı olanı değiştirmek için.
  Varsayılan: günlük işler açık; fiyat düzeltme, silme, kasa ve yedek yükleme kapalı. Yetki değişikliği çalışanın
  telefonuna bir sonraki eşitlemede gelir; çalışan kendi yetkilerini Ayarlar > Hesap'ta görür. Yetkiler uygulamada
  uygulanır (düğme/alan gizlenir ya da kilitlenir); sunucu kayıtları alan bazında denetlemez.
- **Şifremi unuttum:** aynı ekrandan e-postaya kod istenir, kodla yeni şifre belirlenir (diğer oturumlar kapanır).
- **Çevrimdışı:** kayıtlar telefonda da durur; internet yokken eklenen/değiştirilen kayıtlar birikir, bağlantı gelince
  gönderilir. Uygulama öndeyken dakikada bir, ayrıca her değişiklikten kısa süre sonra eşitlenir. Sağ üstteki bulut
  simgesi durumu gösterir (dokununca hemen eşitler).
- **Aynı kayıt iki telefonda aynı anda değişirse** sunucuya son ulaşan geçerli olur.
- Var olan bir dükkana, telefonda başka kayıtlar varken girilirse "Dükkana ekle / Telefondan sil" diye sorulur.
- Çıkışta telefondaki kayıtlar silinir (tekrar girince sunucudan iner); gönderilemeyen değişiklik varsa uyarır.

Sunucu: `worker/api/` (Cloudflare Worker + D1 veritabanı), adres `https://cep-atolyesi-api.hvt8b9y5zt.workers.dev`.
Şifreler PBKDF2-SHA256 (100.000 tur) ile saklanır; oturum anahtarının ve e-posta kodlarının yalnızca özeti tutulur;
kod 30 dakika (davet 7 gün) geçerli, en fazla 5 deneme, iki kod arasında en az 60 sn; 10 hatalı girişte hesap
15 dakika kilitlenir; şifre değişince diğer telefonlardaki oturumlar kapanır. "Şifremi unuttum" kayıtlı olmayan
adreslere de aynı yanıtı verir.

- `schema.sql` tablolar, `api-worker.js` sunucu, `test.mjs` testler (`node --no-warnings worker/api/test.mjs`),
  `dev-server.mjs` sunucuyu bilgisayarda bellekteki veritabanıyla çalıştırır (mail göndermez; Android testleri bunu kullanır).
- Yükleme: D1 veritabanı `cep-atolyesi` (şema `schema.sql`; var olan veritabanında `migrate-0002-yetkiler.sql`), Worker `cep-atolyesi-api`, D1 bağlantı adı `DB`.

### Mail gönderimi (Brevo) kurulumu

Kodlar Brevo ile gönderilir. Worker'da iki ayar gerekir (Cloudflare > Workers & Pages > `cep-atolyesi-api` >
Settings > Variables and Secrets):

| Ad | Tür | Değer |
|---|---|---|
| `BREVO_KEY` | Secret | Brevo > SMTP & API > API Keys'te oluşturulan anahtar |
| `MAIL_FROM` | Text | Brevo > Senders'ta doğrulanmış gönderici adresi |

İsteğe bağlı `MAIL_NAME` (Text): mailde görünen gönderici adı (varsayılan "Cep Atölyesi"). Bu ayarlar yokken kayıt
"E-posta gönderilemedi" hatası verir.

## Android uygulaması (APK)

`android/` klasöründe Kotlin + Jetpack Compose ile yazılmış **yerel** Android uygulaması var (sürüm 4.2).
Siteye bağlı değildir; internetsiz çalışır (internet yalnızca e-Devlet IMEI sorgusu için gerekir).
Geliştirmeye bu uygulama üzerinden devam ediliyor; iPhone için web sürümü (`index.html`) kullanılmaya devam ediyor.

- Hazır APK: `apk/cep-atolyesi.apk` (Pages açıksa: `https://ulgen00.github.io/Tamir-takip/apk/cep-atolyesi.apk`)
- Sayfalar: Tamir, Alım-Satım, Stok, Kasa, Özet, IMEI Sorgula, Ayarlar. Dükkan adı (sol üst ve etiketteki {dukkan}) Ayarlar’dan değişir. Soldan menü ya da alt çubuk (Ayarlar'dan), güneş/ay ile tema.
- Alım-Satım: ikinci el telefon alışı (model, IMEI ile model ve e-Devlet kaydı, özellikler, kondisyon, alış fiyatı,
  satan kişi, telefonu, TC kimlik no) Kasa'ya "Telefon alışı" gideri olarak yazılır; satış (fiyat, alan kişi, garanti)
  "Telefon satışı" geliri olarak yazılır ve kâr hesaplanır; satış geri alınabilir. e-Devlet kaydı sorunluysa uyarır.
  Stok ve aylık satış kârı Özet'te görünür (`ui/PhoneScreens.kt`, `Store.buyPhone/sellPhone/undoSale`).
- Ekran kilidi (cihaz formu): Yok / PIN / Şifre / Desen. Desen 3×3 alanda parmakla çizilir ya da noktalara sırayla
  dokunularak girilir (1-9 olarak saklanır). Kartta görünür; hazır etikette sağda basılır: desen küçük 3×3 çizim
  (başlangıç noktası halkalı), PIN/şifre yazı olarak. Tasarımda "+ Kilit" öğesi ve `{sifre}` alanı var (`ui/LockInput.kt`).
- Stoktan parça (cihaz formu): "Parça toptancıdan alındı" anahtarı açıkken toptancı kutusu, kapalıyken stoktaki
  tamir parçalarından seçim (adet −/+). Parça maliyeti seçilenlerden hesaplanır; kaydedince stoktan düşer, cihazdan
  çıkarılınca ya da kayıt silinince stoğa döner. Stoktan takılan parçanın gideri teslimde tekrar yazılmaz (alışta
  yazılır). Stok kaleminde "Stok geçmişi": eklendi, düzeltildi, satıldı, hangi cihaza takıldı (kayıt no ile).
- Rehberden seç: müşteri, satan ve alan kişi adının yanındaki rehber düğmesiyle kişi seçilir; ad ve numara
  (+90/0090 temizlenip 0532 123 45 67 biçiminde) forma yazılır. Rehber izni istenmez (`ui/Contacts.kt`).
- Satış etiketi: tamir etiketinden ayrı, ayrı özelleştirilen şablon (Ayarlar > Etiket yazıcısı > Etiket tasarımları).
  Hazır tasarımda model, özellikler, kondisyon, IMEI ve IMEI barkodu, fiyat; alanlar {model} {ozellik} {kondisyon}
  {imei} {fiyat} {garanti} {edevlet} {tarih} {kayitno} {alan}. Stoktaki telefonda "Satış fiyatı (etiket)" basılır,
  satılanda satış fiyatı ve garanti. Telefon formunda "Etiket yazdır". "Satış etiketinde IMEI'yi sansürle" açıksa
  IMEI'nin ilk 3 ve son 3 hanesi kalır (356*********519); yazıda da barkodda da. Kayıttaki IMEI değişmez.
- Stok: tamir parçaları ve satış ürünleri (aksesuar vb.); adet −/+, uyarı adedine inince "Az kaldı", arama ve
  Azalanlar süzgeci. Yeni kalemin alışı Kasa'ya "Parça"/"Aksesuar alışı" gideri, satış ürünü satışı "Aksesuar satışı"
  geliri olarak yazılır. Alım-Satım'daki stoktaki telefonlar da satış ürünlerinde görünür. İki bölüm açıksa ikisi
  tek Stok sekmesinde, biri açıksa yalnızca onun stoğu görünür (`ui/StockScreens.kt`).
- Bölümler (Ayarlar): teknik servis ve alım-satım birlikte, yalnızca teknik servis (Alım-Satım gizlenir) ya da
  yalnızca alım-satım (Tamir gizlenir, uygulama Alım-Satım ile açılır). Kapalı bölümün Özet kartı ve Kasa
  kategorileri de gizlenir; kayıtlar silinmez.
- Renk paleti (Ayarlar): Kahve, Okyanus, Orman, Lavanta, Bordo, Gece ya da kaydırıcıyla özel ton; açık ve koyu temada.
  Yazı ve vurgu renkleri her tonda okunabilir kontrasta (WCAG) ayarlanır (`ui/Theme.kt`).
- IMEI: yazınca/yapıştırınca marka/model (önce dükkanın kendi kayıtları, sonra uygulama içindeki `tac/`
  veritabanı), 15 hane olunca e-Devlet kaydı (Worker üzerinden, `X-Cep-Atolyesi: android` başlığıyla).
- Barkod: CameraX + Google ML Kit (model uygulamanın içinde), kamera ve galeriden fotoğraf.
- Kayıtlar telefonda tek bir JSON dosyasında; biçim web sürümüyle aynı. Ayarlar > Yedekleme ile dışa/içe aktarılır.
- Google Drive yedekleme (Ayarlar > Google Drive yedekleme): Google hesabı bağlanır (yalnızca `drive.file` izni:
  uygulama Drive'da sadece kendi oluşturduğu dosyaları görür), kayıtlar her gün internet varken
  "Cep Atölyesi Yedekleri" klasörüne yüklenir (aynı gün tekrar yüklenirse o günün dosyası güncellenir,
  son 30 gün tutulur). "Şimdi yedekle" ve "Drive'dan geri yükle" düğmeleri var (`DriveClient.kt`, `DriveBackup.kt`).
- Etiket yazdırma: ağdaki termal etiket yazıcısına (ham TCP 9100; TSPL, ZPL ya da EPL dili Ayarlar'dan seçilir) cihaz formundaki
  "Etiket yazdır" düğmesiyle ya da yeni kayıtta otomatik. Etiket (varsayılan 60x30 mm) uygulamada resim olarak çizilir
  (Türkçe karakterler için) ve BITMAP komutuyla gönderilir: dükkan adı, tarih, müşteri, telefon, model, arıza,
  kayıt no ve barkodu. Yazıcı IP'si, boyut, 180° çevirme ve ters renk Ayarlar'da (`Label.kt`).
- Yazıcı dili: Xprinter/Gprinter çoğunlukla TSPL, Zebra ZPL, bazı HPRT modelleri EPL/ZPL. Ayarlar'daki "TSPL/ZPL/EPL dene"
  düğmeleri yazıcının kendi yazı tipiyle dilin adını basan basit bir etiket gönderir; çıkan dil seçilir.
- Ağda yazıcı arama (Ayarlar > Ağda yazıcı ara): telefonun bağlı olduğu ağın /24 bölümündeki adreslerde 9100
  portu açık cihazları listeler, dokununca IP ayarlanır. Yazıcıya komut göndermez (`PrinterScan.kt`).
- Etiket tasarımı (Ayarlar > Etiket tasarımını düzenle): yazı, barkod, QR kod, çizgi ve kutu eklenir; önizlemede
  dokunarak seçilir, sürükleyerek taşınır; yazı boyu, kalınlık, hizalama, boyut ve konum ayarlanır. Yazılarda
  `{ad}`, `{telefon}`, `{model}`, `{ariza}`, `{imei}`, `{tarih}`, `{kayitno}`, `{ucret}`, `{durum}`, `{toptanci}`
  kayıttaki bilgiyle doldurulur. Tasarım telefonda saklanır; "Varsayılana dön" hazır tasarıma döner (`LabelTemplate.kt`).

Kod düzeni (`android/app/src/main/java/com/cepatolyesi/app/`):
`Model.kt` (kayıtlar), `Label.kt` ve `LabelTemplate.kt` (etiket), `Util.kt` (IMEI, telefon, para), `Lookup.kt` (TAC ve e-Devlet), `AppState.kt`
(ayarlar ve IMEI mantığı), `ui/` (ekranlar).

Derleme ve test (Android SDK platform 35, Java 17+):

```
cd android
echo "sdk.dir=/android/sdk/yolu" > local.properties
gradle testDebugUnitTest      # birim + ekran testleri; ekran görüntüleri app/build/ekranlar/
gradle assembleRelease        # çıktı: app/build/outputs/apk/release/app-release.apk
```

Ekran testleri uygulamayı bilgisayarda Android taklidiyle (Robolectric) çalıştırır: cihaz ekleme, zorunlu alanlar,
IMEI'den model, teslim, kasa, sekmeler, tema ve gerçek bir e-Devlet sorgusu.

İmza: `android/keystore.properties` dosyası (depoya eklenmez) `storeFile`, `storePassword`, `keyAlias`,
`keyPassword` içerir. Dosya yoksa APK hata ayıklama anahtarıyla imzalanır. Güncellemelerin telefona
kurulabilmesi için hep aynı anahtar kullanılmalı. Simgeler `python3 tools/make_icons.py` ile üretilir.

### Google Drive yedekleme için bir kerelik Google Cloud kaydı

Google, bir Android uygulamasının Drive'a erişebilmesi için uygulama sahibinin Google Cloud'da kayıt yapmasını
şart koşar. Uygulamaya anahtar ya da kimlik yazmak gerekmez; Google uygulamayı paket adı ve imza parmak izinden tanır.

1. https://console.cloud.google.com adresinde yeni bir proje oluşturun (ör. "Cep Atolyesi").
2. **APIs & Services > Library** bölümünde **Google Drive API**'yi bulup **Enable** deyin.
3. **Google Auth Platform** (OAuth izin ekranı) > **Get started**: uygulama adı "Cep Atölyesi", destek e-postası,
   **Audience: External**, iletişim e-postası; kaydedin.
4. **Audience** bölümünde ya **Test users** kısmına uygulamayı kullanacak Gmail adreslerini ekleyin (en fazla 100),
   ya da **Publish app** ile yayına alın. `drive.file` hassas olmayan bir izin olduğu için Google incelemesi gerekmez.
5. **Clients > Create client**: Application type **Android**, Package name `com.cepatolyesi.app`,
   SHA-1 `54:F5:8D:FF:06:9C:86:C6:07:2B:A6:81:C3:B3:37:E1:CE:A1:B0:91` (`apk/cep-atolyesi.apk`'nın imzası). Kaydedin.

Kayıttan birkaç dakika sonra Ayarlar > Google Drive yedekleme > **Google hesabını bağla** çalışır. APK başka bir
anahtarla imzalanırsa SHA-1 değişir ve 5. adımda yeni değer eklenmelidir.
