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

Android uygulaması 4.0'dan itibaren online çalışır: işletmenin kayıtları (tamir, alım-satım, stok, stok geçmişi, kasa)
sunucuda tutulur, işletme sahibi ve çalışanları kendi e-posta adresi ve şifresiyle girer, hepsi aynı kayıtları görür.

- **Hesap oluşturma:** ilk ekranda "Hesap oluştur" ile işletme adı, e-posta ve şifre yazılır; e-postaya gelen 6 haneli
  kod girilince hesap açılır (doğrulanmadan giriş yapılamaz; girişte kod ekranı yeniden gelir). Telefonda daha önce
  girilmiş kayıtlar yeni işletme hesabına yüklenir.
- **Çalışanlar:** işletme sahibi Ayarlar > Hesap > "Çalışan davet et" ile e-posta yazar ve aynı pencerede çalışanın
  katıldığı andan geçerli yetkilerini (ve birden çok mağaza varsa mağazalarını) seçer; çalışana davet kodu gider
  (7 gün geçerli). Çalışan giriş ekranında "Şifremi unuttum / Davet kodum var" ile kodu girip kendi şifresini belirler.
  Sahip daveti tekrar gönderebilir ya da çalışanı silebilir.
- **Çalışan yetkileri:** sahip Ayarlar > Hesap > Çalışanlar > "Yetkiler" ile her çalışan için açıp kapatır:
  cihaz ekleme/düzenleme, tamir ücretini düzeltme, teslim et, cihaz silme; telefon alma, satma, fiyat düzeltme, silme;
  stoğa ekleme, adet değiştirme, fiyat düzeltme, stoktan satış, stok silme; Kasa/Özet/kârı görme, kasa kaydı düzenleme;
  yedekten geri yükleme (`Perms.kt`). Yeni kayıtta fiyat yazmak serbest, "fiyat düzeltme" kayıtlı olanı değiştirmek için.
  Varsayılan: günlük işler açık; fiyat düzeltme, silme, kasa ve yedek yükleme kapalı. Yetki değişikliği çalışanın
  telefonuna bir sonraki eşitlemede gelir; çalışan kendi yetkilerini Ayarlar > Hesap'ta görür. Yetkiler uygulamada
  uygulanır (düğme/alan gizlenir ya da kilitlenir); sunucu kayıtları alan bazında denetlemez.
- **Mağazalar:** her mağazanın tamir, alım-satım, stok ve kasa kayıtları ayrıdır (her işletmenin "Merkez" mağazası vardır).
  Sahip Ayarlar > Hesap > Mağazalar'den mağaza ekler, adını değiştirir, kaydı olmayan mağazayı siler; çalışan satırındaki
  "Mağazalar" ile çalışanın hangi mağazaları göreceğini seçer (varsayılan Merkez). Birden çok mağazası olan kişi üst çubukta
  işletme adının altındaki mağaza adından mağaza değiştirir; her mağazanın kayıtları telefonda ayrı dosyada tutulur.
  Sahip için Özet'te "Tüm mağazalar" (ay içindeki gelir, gider, net ve açık iş, mağaza mağaza ve toplam; sunucudan) ve
  stok kaleminde "Mağazaya gönder" (karşı mağazada aynı adlı ürüne eklenir ya da yeni ürün açılır; iki mağazanın stok
  geçmişine yazılır). Birden çok mağaza varsa etiketlerde işletme adı "İşletme - Mağaza" olarak basılır.
- **Şifremi unuttum:** aynı ekrandan e-postaya kod istenir, kodla yeni şifre belirlenir (diğer oturumlar kapanır).
- **Çevrimdışı:** kayıtlar telefonda da durur; internet yokken eklenen/değiştirilen kayıtlar birikir, bağlantı gelince
  gönderilir. Uygulama öndeyken dakikada bir, ayrıca her değişiklikten kısa süre sonra eşitlenir. Sağ üstteki bulut
  simgesi durumu gösterir (dokununca hemen eşitler).
- **Aynı kayıt iki telefonda aynı anda değişirse** sunucuya son ulaşan geçerli olur.
- Var olan bir işletmeye, telefonda başka kayıtlar varken girilirse "İşletmeye ekle / Telefondan sil" diye sorulur.
- Çıkışta telefondaki kayıtlar silinir (tekrar girince sunucudan iner); gönderilemeyen değişiklik varsa uyarır.

Sunucu: `worker/api/` (Cloudflare Worker + D1 veritabanı), adres `https://api.cihazio.com` (eski adres `https://cep-atolyesi-api.hvt8b9y5zt.workers.dev` de çalışır). Tanıtım sitesi, gizlilik, hesap silme ve QR test sayfaları: `https://cihazio.com` (`worker/api/site.js`; ekran görüntüleri `site-gorseller.py` ile gömülür).
Şifreler PBKDF2-SHA256 (100.000 tur) ile saklanır; oturum anahtarının ve e-posta kodlarının yalnızca özeti tutulur;
kod 30 dakika (davet 7 gün) geçerli, en fazla 5 deneme, iki kod arasında en az 60 sn; 10 hatalı girişte hesap
15 dakika kilitlenir; şifre değişince diğer telefonlardaki oturumlar kapanır. "Şifremi unuttum" kayıtlı olmayan
adreslere de aynı yanıtı verir.

- `schema.sql` tablolar, `api-worker.js` sunucu, `test.mjs` testler (`node --no-warnings worker/api/test.mjs`),
  `dev-server.mjs` sunucuyu bilgisayarda bellekteki veritabanıyla çalıştırır (mail göndermez; Android testleri bunu kullanır).
- Yükleme: D1 veritabanı `cep-atolyesi` (şema `schema.sql`; var olan veritabanında sırayla `migrate-0002-yetkiler.sql`, `migrate-0003-subeler.sql`, `migrate-0004-fotograflar.sql`), Worker `cep-atolyesi-api`, D1 bağlantı adı `DB`.

### Mail gönderimi (Brevo) kurulumu

Kodlar Brevo ile gönderilir. Worker'da iki ayar gerekir (Cloudflare > Workers & Pages > `cep-atolyesi-api` >
Settings > Variables and Secrets):

| Ad | Tür | Değer |
|---|---|---|
| `BREVO_KEY` | Secret | Brevo > SMTP & API > API Keys'te oluşturulan anahtar |
| `MAIL_FROM` | Text | Brevo > Senders'ta doğrulanmış gönderici adresi |

İsteğe bağlı `MAIL_NAME` (Text): mailde görünen gönderici adı (varsayılan "Cihazio"). Bu ayarlar yokken kayıt
"E-posta gönderilemedi" hatası verir.

## Android uygulaması (APK)

`android/` klasöründe Kotlin + Jetpack Compose ile yazılmış **yerel** Android uygulaması var (sürüm 6.2, Android 16 hedefli). Google Play için hazırlanan dosyalar ve adım adım yükleme rehberi `play-store/` klasöründe.
Siteye bağlı değildir; internetsiz çalışır (internet yalnızca e-Devlet IMEI sorgusu için gerekir).
Geliştirmeye bu uygulama üzerinden devam ediliyor; iPhone için web sürümü (`index.html`) kullanılmaya devam ediyor.

- Hazır APK: `apk/cihazio.apk` (Pages açıksa: `https://ulgen00.github.io/Tamir-takip/apk/cihazio.apk`)
- Sayfalar: Tamir, Alım-Satım, Stok, Kasa, Özet, IMEI Sorgula, Ayarlar. İşletme adı (sol üst ve etiketteki {dukkan}) Ayarlar’dan değişir. Soldan menü ya da alt çubuk (Ayarlar'dan), güneş/ay ile tema.
- Alım-Satım: ikinci el telefon alışı (model, IMEI ile model ve e-Devlet kaydı, özellikler, kondisyon, alış fiyatı,
  satan kişi, telefonu, TC kimlik no) Kasa'ya "Telefon alışı" gideri olarak yazılır; satış (fiyat, alan kişi, garanti)
  "Telefon satışı" geliri olarak yazılır ve kâr hesaplanır; satış geri alınabilir. e-Devlet kaydı sorunluysa uyarır.
  Stok ve aylık satış kârı Özet'te görünür (`ui/PhoneScreens.kt`, `Store.buyPhone/sellPhone/undoSale`).
- Ekran kilidi (cihaz formu): Yok / PIN / Şifre / Desen. Desen 3×3 alanda parmakla çizilir ya da noktalara sırayla
  dokunularak girilir (1-9 olarak saklanır). Kartta görünür; hazır etikette sağda basılır: desen küçük 3×3 çizim
  (başlangıç noktası halkalı), PIN/şifre yazı olarak. Tasarımda "+ Kilit" öğesi ve `{sifre}` alanı var (`ui/LockInput.kt`).
- **WhatsApp:** cihaz formunda "WhatsApp" düğmesi hazır mesajları açar (Teslim alındı, Fiyat teklifi, Cihazınız hazır;
  wa.me bağlantısı, ücret/hesap gerekmez). Durum "Hazır"a geçince "Müşteriye WhatsApp ile haber verilsin mi?" sorulur
  (`WhatsApp.kt`).
- **Müşteri geçmişi:** telefon numarası yazılınca aynı numarayla önceki kayıtlar görünür; ad boşsa kendiliğinden dolar.
- **Ön ödeme:** cihaz formunda "Ön ödeme"; kasaya hemen "Ön ödeme: …" geliri olarak yazılır (tek kayıt, tutar değişince
  güncellenir, cihaz silinince silinir); teslimde yalnızca kalan tahsil edilir. Kartta "Ön ödeme · Kalan".
- **Garanti:** "Garanti (ay)"; teslim günü kaydedilir, kartta bitiş günü görünür. Aynı cihaz (IMEI ya da telefon + model)
  garanti içinde yeniden gelince formda uyarı çıkar. Etikette `{kapora}`, `{kalan}`, `{garanti}` alanları.
- **Bekleyen iş uyarıları:** Tamir ekranının üstünde "N cihaz hazır, 7 günden uzun süredir teslim alınmadı" ve
  "N cihaz 3 günden uzun süredir parça bekliyor" (dokununca yalnızca onlar listelenir); kartta "N gündür hazır".
  Durumun değiştiği gün kayıtta tutulur (`stDate`).
- **Raporlar (Özet):** son 6 ayın gelir-gider sütun grafiği, ayın en çok gelen arızaları ve modelleri, çalışanlara göre
  cihaz kaydı (kaydı açan kişi `by`), en çok değişen parçalar, geçen aya göre karşılaştırma, çalışanlara göre teslim
  edilen iş / ciro / kâr.
- **Dış servis:** tamir formunda Durum › "Dış serviste…" seçilince servis listeden seçilir ya da adı yazılıp eklenir
  (`services` koleksiyonu; Ayarlar › Dış servisler'den düzeltilir). Kayıtta durum "Tamirde" kalır, `svc/svcName/svcOut/svcBack/svcCost`
  alanları eklenir (eski sürümler ve müşteri sayfası "Tamirde" görür). Listede "Dış serviste" süzgeci; "Geri geldi" ya da başka duruma
  geçmek dönüş gününü yazar. Servis ücreti teslimde kasaya "Dış servis" gideri olur, raporlarda kârdan düşer.
- **Teknisyenler:** Ayarlar › Teknisyenler (sahip ya da hesapsız kullanım). Teknisyen yoksa formda alan, listede süzgeç, raporda döküm ve
  "Teknisyen" yetki grubu görünmez. Teknisyen bir çalışan hesabına bağlanabilir; yetkileri aynı yerden değiştirilir. "Bütün cihazları görme"
  (`tamir_hepsi`) kapalıysa bağlı teknisyen yalnızca kendisine atanan cihazları görür; "Teknisyen atama" (`teknisyen_ata`) kayıtlı cihazın
  teknisyenini değiştirmeyi açar/kapatır.
- **Sitede tamir takibi:** `https://cihazio.com/takip` (ana sayfada "Tamir takibi" bölümü) müşteriden kayıt numarasını
  (fiş, etiket ve WhatsApp mesajındaki 6 hane) ve kayıttaki telefon numarasını ister; ikisi tutarsa durum sayfası açılır
  (durum bağlantısı varsa `/d/<kod>`'a yönlendirir). Aynı IP'den 10 dakikada 15'ten fazla deneme engellenir. Hesabı açık
  işletmelerin teslim alma fişinde "Durum sorgulama: cihazio.com/takip" satırı çıkar.
- **Müşteri durum sayfası:** her tamir kaydının tahmin edilemez bir kodu (`pub`) vardır; eşitlenince
  `https://cihazio.com/d/<kod>` müşterinin ilk adını, cihazı, durumu, ücreti, değişen parçaları ve garantiyi gösterir
  (telefon, IMEI, kilit, soyad gösterilmez). "Teslim alındı" ve "Fiyat teklifi" WhatsApp mesajlarına bağlantı eklenir;
  formda "Durum bağlantısı" QR gösterir. Ayarlardan kapatılabilir.
- **Fiş ve belgeler:** tamir formunda "Fiş" (teslim alma fişi; hazır/teslimde teslim fişi), alım-satımda "Alış belgesi" /
  "Belgeler" (satış belgesi). Müşteri ekranda imzalar (imza kayda yazılır, eşitlenir); PDF WhatsApp'a gönderilir,
  paylaşılır ya da yazdırılır. Koşul metinleri Ayarlar > Uygulama ayarları > "Fiş ve belge yazıları".
- **Cari hesap:** "Cari hesap" sekmesinde veresiye müşteriler ve toptancılar; borç / ödeme hareketleri, ödeme isteğe
  bağlı kasaya işlenir. Tamir formunda "Veresiye teslim et" kalan tutarı müşterinin hesabına borç yazar.
- **Fiyat listesi:** Ayarlar > "Fiyat listesi" (model + iş + ücret; modeli boş olan bütün modellerde). Tamir formunda
  modele uyan işler çıkar, dokununca ücret yazılır.
- **Hatırlatmalar:** 7 günden uzun süredir hazır duran ve garantisi 7 gün içinde bitecek cihazlar için uyarı kartı;
  dokununca her müşteri için hazır WhatsApp mesajıyla "Hatırlat".
- **Excel'e aktar:** Ayarlar > "Excel dosyası oluştur" — tamirler, kasa, stok, telefonlar, cari hesap ayrı sayfalarda.
- **Kondisyon:** "Sıfır" ya da "İkinci el"; ikinci elin alt başlığı seçilebilir: "İkinci el (Çok iyi / İyi / Orta / Kötü / Arızalı)".
  Eski kayıtlardaki "İyi" gibi değerler okunurken "İkinci el (İyi)" olur (`normCond`, Model.kt).
- **Başka programdan aktar** (Ayarlar): Excel (.xlsx) ya da CSV telefon listesi (Vanta envanter raporu vb.) Alım-Satım stoğuna eklenir.
  Sütunlar başlıklarından tanınır (cihaz adı/model, marka, IMEI, renk/hafıza, kondisyon, alış fiyatı/tarihi, satıcı, not);
  "Apple iPhone 11 (İkinci El, Green)" model + kondisyon + özellik olarak ayrılır, tanınmayan sütunlar ve eski ad nota yazılır.
  Önce önizleme gösterilir; kayıtlı IMEI'ler atlanır, kasaya bir şey yazılmaz (`PhoneImport.kt`, `ui/ImportSection.kt`).
- **Stok sayımı:** Stok > "Stok sayımı"; barkod okutarak (ürün barkodu ya da kalemin kodu) ya da −/+ ile sayılır,
  fark raporu gösterilir, "Farkları stoğa işle" ile "Sayım" hareketi yazılır. Stok kaleminde "Barkod" alanı vardır.
- **Cihaz fotoğrafları:** cihaz formunda "Fotoğraf çek" (kamera) ve "Galeriden" (birden çok); uzun kenarı 1280 piksel
  JPEG olarak telefonda saklanır, eşitlemede sunucuya yüklenir (internet yokken bekler), başka telefonda açılınca
  indirilir. Büyütüp bakma ve silme. Sunucuda `photos` tablosu (D1, fotoğraf başına en fazla ~1 MB).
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
- IMEI: yazınca/yapıştırınca marka/model (önce işletmenin kendi kayıtları, sonra uygulama içindeki `tac/`
  veritabanı), 15 hane olunca e-Devlet kaydı (Worker üzerinden, `X-Cep-Atolyesi: android` başlığıyla).
- Barkod: CameraX + Google ML Kit (model uygulamanın içinde), kamera ve galeriden fotoğraf.
- Kayıtlar telefonda tek bir JSON dosyasında; biçim web sürümüyle aynı. Ayarlar > Yedekleme ile dışa/içe aktarılır.
- Uygulama simgesi sabittir (Cihazio logosu); simge/ad seçimi 7.1'de kaldırıldı. Eski sürümde başka simge seçenler için
  manifest'teki `Simge1`..`Simge7` takma adları duruyor (hepsi logoyu gösterir) ve açılışta `AppIcons.resetToDefault` `Simge0`'ı geri açar.
- Google Drive yedeklemesi 4.4'te kaldırıldı (kayıtlar artık online sistemde); eski sürümden kalan günlük görev ilk
  açılışta iptal edilir. Telefona yedek dosyası kaydetme (Ayarlar > Yedekleme) duruyor.
- Etiket yazdırma: ağdaki termal etiket yazıcısına (ham TCP 9100; TSPL, ZPL ya da EPL dili Ayarlar'dan seçilir) cihaz formundaki
  "Etiket yazdır" düğmesiyle ya da yeni kayıtta otomatik. Etiket (varsayılan 60x30 mm) uygulamada resim olarak çizilir
  (Türkçe karakterler için) ve BITMAP komutuyla gönderilir: işletme adı, tarih, müşteri, telefon, model, arıza,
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
kurulabilmesi için hep aynı anahtar kullanılmalı. Logo: uygulama simgesi `res/drawable/logo_on.xml` (ön yüz), `logo_arka.xml` (degrade zemin) ve `logo_tek_renk.xml` (Android 13 temalı simge) vektörleridir. Ana çizim `branding/cihazio-logo.svg`; mağaza simgesi ve öne çıkan grafik `node branding/uret.mjs` ile üretilir.

## Mac (ve Windows/Linux) sürümü

`desktop/` klasöründe masaüstü sürümü var: Android uygulamasının ekranları ve iş mantığı aynı dosyalardan derlenir (Compose Multiplatform). Android'e özgü birkaç parçanın (ayarlar, dosya seçme, etiket çizimi, bağlantı açma) masaüstü karşılığı `desktop/src/main/kotlin/uyum/` altında.

```
cd desktop
gradle run                 # bilgisayarda çalıştır
gradle test                # masaüstü testi (giriş, tamir kaydı, eşitleme, etiket, sekmeler)
./paketle-mac.sh           # Mac paketleri: build/mac/Cihazio-Mac-AppleSilicon-*.zip ve -Intel-*.zip (Java gömülü)
```

Kurulum talimatı: `desktop/MAC-KURULUM.md`.

## Web paneli (cihazio.com/panel)

`web/` klasöründe: Android uygulamasının kaynakları Kotlin/Wasm ile tarayıcı için derlenir.
- Aynı hesapla bilgisayardan ya da telefonun tarayıcısından giriş yapılır, eşitleme aynıdır.
- Tarayıcıya özgü parçalar ve yayınlama (`python3 worker/api/deploy.py`) için: `web/README.md`.
- Tarayıcıda olmayanlar: Wi-Fi etiket yazıcısı, kimlik kartı yazısını okuma; Safari ve Firefox'ta kamerayla barkod okuma.

## iPhone sürümü

`ios/` klasöründe iPhone projesi var: Android uygulamasının kaynakları Kotlin/Native ile (Compose Multiplatform) derlenir. Java ve Android'e özgü parçaların (JSON, tarih, dosya, HTTP, soket, grafik, zxing...) iPhone karşılıkları `ios/uygulama/src/iosMain/kotlin/uyum/` altında; bunların bir kısmı `ios/esdeger-test` ile JVM'de Android/Java'nın kendi davranışıyla karşılaştırılarak test edilir.

```
cd ios
gradle compileKotlinIosArm64        # Linux'ta da iPhone kodunu derler (denetim)
cd esdeger-test && gradle test       # JSON, tarih, para biçimi, barkod/QR eşdeğerlik testleri
```

Mac'te: `ios/iosApp/iosApp.xcodeproj` Xcode ile açılıp iPhone'a yüklenir. Adımlar: `ios/IPHONE-KURULUM.md`. Fiş/Excel için iPhone karşılıkları: `uyum/AndroidText.kt` (satır kaydırma), `AndroidPdf.kt` (yok → sayfa resmi PDF), `JavaZip.kt` (sıkıştırmasız ZIP; `esdeger-test`'te Java'nın ZIP okuyucusuyla denetlenir), `IosUi.kt` (paylaşma menüsü, AirPrint), `ui/ScannerIos.kt` (kamerayla barkod okuma: iPhone'un kendi AVFoundation okuyucusu, tam ekran; IMEI, stok barkodu ve sürekli stok sayımı; fotoğraftaki barkod Vision ile), `IosPickers.kt` (kamerayla fotoğraf çekme, galeriden seçme, Dosyalar'dan dosya açma ve Dosyalar'a kaydetme), `ui/IdScanIos.kt` (kimlik kartı: Vision ile yazı okuyup kendiliğinden çekme), `ui/ContactsIos.kt` (rehber penceresi), `ZipReadIos.kt` + `uyum/ZipOku.kt` (xlsx okuma; zlib, `esdeger-test`'te Java'nın ZIP yazıcısıyla denetlenir). Xcode'a açılan çerçeve `ios/` kökünde yalnızca ana ekranı içerir; kodun tamamı `ios/uygulama` alt projesinde. iPhone simgesi `node branding/uret.mjs` ile üretilir.
