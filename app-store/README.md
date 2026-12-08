# App Store'a yükleme rehberi – Cihazio (iPhone)

Bu klasörde App Store Connect için gereken metinler ve ekran görüntüleri var. Uygulama tarafında hazır olanlar:

- **Paket kimliği (Bundle ID):** `com.cihazio.app`
- **Sürüm:** 8.2 (yapı numarası 63), `ios/iosApp/iosApp.xcodeproj` içinde
- **İzin açıklamaları:** kamera, fotoğraflar, rehber ve yerel ağ (etiket yazıcısı) için Türkçe metinler `Info.plist`'te
- **Şifreleme beyanı:** `ITSAppUsesNonExemptEncryption = NO` (yalnızca HTTPS); yüklemede ihracat sorusu çıkmaz
- **Hesap silme (Apple şartı):** uygulamada *Ayarlar › Hesap › Hesabı sil*; web'de https://cihazio.com/hesap-sil
- **Gizlilik politikası:** https://cihazio.com/gizlilik

## Dosyalar

| Dosya | App Store Connect'te nereye |
|---|---|
| `ekranlar/1…7.png` (1320×2868) | Uygulama › iOS Uygulaması › **iPhone 6,9" ekran** görüntüleri (en az 1, en fazla 10) |

Daha küçük iPhone boyutları için ayrı görüntü gerekmez; Apple 6,9" görüntüleri küçültür.

Sıra: 1 tamir listesi · 2 tamir kaydı · 3 alım-satım · 4 müşteri geçmişi · 5 özet (günlük ve aylık) · 6 stok · 7 koyu tema.
Yeniden üretmek için: `cd android && gradle testDebugUnitTest --tests '*AppStoreShotsTest*'`

## 1. Apple Geliştirici hesabı (sizin yapmanız gereken)

1. https://developer.apple.com/programs/ adresinden Apple Kimliğinizle katılın (yıllık 99 $).
   - **Bireysel:** Mağazada satıcı olarak adınız soyadınız görünür. Kimlik doğrulaması Apple Developer uygulamasıyla yapılır.
   - **Kuruluş:** Mağazada şirket adı görünür. D-U-N-S numarası gerekir; ücretsizdir ama birkaç gün ile iki hafta sürebilir.
2. Onay genelde 1–2 gün sürer.
3. Uygulama ücretsiz olduğu için banka/vergi sözleşmesi şart değildir.

## 2. Xcode'da imzalama (Mac'te)

1. `ios/IPHONE-KURULUM.md`'deki gibi projeyi derleyin ve `ios/iosApp/iosApp.xcodeproj`'u açın.
2. *iosApp* hedefi › *Signing & Capabilities* › **Team**: geliştirici hesabınızı seçin. "Automatically manage signing" açık kalsın.
3. Bundle Identifier `com.cihazio.app` olarak kalsın. İlk yüklemeden sonra değiştirilemez.

## 3. App Store Connect'te uygulama kaydı

https://appstoreconnect.apple.com › *Uygulamalar* › **+** › *Yeni Uygulama*

- Platform: **iOS**
- Ad: **Cihazio: Tamir, Stok ve Kasa** (en fazla 30 karakter)
- Birincil dil: **Türkçe**
- Paket kimliği: listeden `com.cihazio.app` (listede yoksa developer.apple.com › *Identifiers*'ta oluşturun; Xcode otomatik imzalamada çoğu zaman kendisi oluşturur)
- SKU: `cihazio-ios` (yalnızca sizin göreceğiniz bir kod)
- Kullanıcı erişimi: Tam erişim

### Mağaza metinleri

**Alt başlık (en fazla 30 karakter):**
> Telefon tamir ve alım-satım

**Tanıtım metni (en fazla 170 karakter; incelemeye girmeden değiştirilebilir):**
> Tamire gelen cihazlar, alınıp satılan telefonlar, müşteriler, stok ve kasa tek uygulamada. Mağazadaki bütün telefonlarda ve web panelinde aynı anda güncel.

**Anahtar kelimeler (en fazla 100 karakter, virgülle, boşluksuz):**
> tamir,servis,telefon,imei,stok,kasa,etiket,ikinci el,alım satım,müşteri,teknik servis,cep,atölye

**Açıklama:**

> Cihazio, telefon tamir ve ikinci el alım-satım mağazaları için hazırlanmış bir iş defteridir. Tamire gelen cihazlar, alınıp satılan telefonlar, müşteriler, parça stoğu ve kasa tek uygulamada; mağazadaki bütün telefonlarda ve web panelinde aynı anda güncel.
>
> TAMİR TAKİBİ
> • Müşteri, cihaz, arıza, ücret ve ön ödeme kaydı; rehberden ya da kayıtlı müşterilerden seçme
> • Bekliyor, Tamirde, Parça bekliyor, Hazır, Teslim edildi durumları
> • Ekran kilidi (PIN, şifre ya da desen) kaydı ve cihaz fotoğrafları
> • Hazır ve teslim edilen cihazı müşteriye WhatsApp'tan bildirme
> • İmzalı teslim fişi (PDF), garanti takibi, bekleyen iş uyarıları
>
> MÜŞTERİLER
> • Tamir ve alım-satım kayıtlarındaki müşteriler kendiliğinden listelenir
> • Ad, telefon, model ya da IMEI ile arama; müşterinin bütün geçmişi tek sayfada
>
> ALIM-SATIM
> • Alınan telefonun IMEI'si, satıcı bilgisi, alış ve satış fiyatı, kâr hesabı
> • İmzalı alış ve satış belgesi
> • IMEI'den marka/model bulma ve kayıt durumunu sorgulama
>
> STOK, KASA VE ÖZET
> • Parça ve aksesuar stoğu, azalan ürün uyarısı, kamerayla stok sayımı
> • Gelir-gider kaydı, günlük ve aylık özet, raporlar, Excel'e aktarma
> • Veresiye ve toptancı borcu (cari hesap)
> • Anlık dolar kuru ve TL – dolar çevirici
>
> ETİKET YAZICI
> • Wi-Fi etiket yazıcısıyla cihaza ve satılık telefona etiket basma, kendi etiket tasarımınız
>
> ÇALIŞANLAR VE MAĞAZALAR
> • Çalışanlarınızı e-postayla davet edin, yetkilerini ayrı ayrı belirleyin
> • Birden fazla mağaza ve mağazalar arası transfer
> • İnternet yokken de çalışır; bağlantı gelince eşitlenir
>
> Not: Cihazio T.C. devleti, e-Devlet Kapısı ya da herhangi bir kamu kurumuyla bağlantılı değildir. IMEI kayıt durumu, e-Devlet Kapısı'nın (turkiye.gov.tr) herkese açık IMEI sorgusundan alınır ve resmî belge yerine geçmez.

- **Destek URL'si:** https://cihazio.com
- **Pazarlama URL'si (isteğe bağlı):** https://cihazio.com
- **Telif hakkı:** `2026 <adınız ya da şirket adınız>`
- **Kategori:** Birincil **İş** (Business), ikincil **Verimlilik** (Productivity)
- **Fiyat:** Ücretsiz
- **Ülkeler:** Yalnızca Türkiye önerilir. AB ülkeleri seçilirse "tacir (trader) durumu" beyanı istenir; tacirseniz adres ve telefonunuz mağazada görünür.

### Yaş derecelendirmesi

Bütün sorulara **Hayır / Yok**. Kullanıcı tarafından oluşturulan içerik herkese açık paylaşılmıyor; yalnızca işletme içi kayıt. Sonuç: **4+**.

### Uygulama gizliliği (App Privacy)

- Veri topluyor musunuz? **Evet**
- Takip (tracking): **Hayır**. Reklam ya da üçüncü taraf analiz yok.

İşaretlenecek veri türleri (hepsi: **Uygulama İşlevselliği**, **kullanıcının kimliğine bağlı: Evet**, **takip için: Hayır**):

| Apple kategorisi | Veri türü | Not |
|---|---|---|
| İletişim Bilgileri | Ad | Kullanıcı ve müşteri adları |
| İletişim Bilgileri | E-posta Adresi | Giriş için |
| İletişim Bilgileri | Telefon Numarası | Müşteri telefonları |
| Kullanıcı İçeriği | Fotoğraflar veya Videolar | Cihaz fotoğrafları, satanın kimlik kartı fotoğrafı |
| Kullanıcı İçeriği | Diğer Kullanıcı İçeriği | Tamir notları, imzalar, stok ve kasa kayıtları |
| Tanımlayıcılar | Kullanıcı Kimliği | Hesap kimliği |
| Hassas Bilgiler | — | İşaretlemeyin |
| Finansal Bilgiler | Diğer Finansal Bilgiler | Kasa ve fiyat kayıtları (ödeme bilgisi değil) |

Konum, sağlık, tarama geçmişi, arama geçmişi, kişiler (rehberden yalnızca seçilen kişinin adı ve numarası okunur, liste gönderilmez), tanılama verisi: **toplanmıyor**.

## 4. Yükleme (Mac'te, Xcode)

1. Üstteki cihaz seçiminden **Any iOS Device (arm64)**.
2. *Product › Archive*. Bitince *Organizer* açılır.
3. *Distribute App › App Store Connect › Upload*.
4. 10–30 dakika sonra yapı App Store Connect'te *TestFlight* sekmesinde görünür.
5. **TestFlight** ile kendi iPhone'unuza kurun ve deneyin: kamera barkodu, fotoğraf, rehber, etiket yazıcısı, PDF paylaşma, giriş ve eşitleme.

## 5. İncelemeye gönderme

*Uygulama › iOS Uygulaması › 8.2* sayfasında:
- **Yapı (Build):** TestFlight'taki 8.2 (63)
- **Giriş bilgileri (Sign-in required):** Apple'ın inceleyicisi için bir işletme hesabı açın. E-postası doğrulanmış olsun, içinde birkaç örnek tamir ve telefon kaydı bulunsun. E-postasını ve şifresini buraya yazın.
- **İnceleme notu (önerilen):**

> Cihazio is a business tool for phone repair and second-hand phone shops (repair tickets, customers, stock, cash book, label printing). Please sign in with the demo account above; all tabs are available.
> The IMEI check uses the public IMEI query page of the Turkish e-Government portal (turkiye.gov.tr). The app is not affiliated with any government entity; this is stated in the app (IMEI result, Settings › About) and in the description.
> Accounts can be deleted in the app: Settings › Account › Delete account.

- *İncelemeye Gönder*. İnceleme genelde 1–3 gün sürer.
- Ret gelirse gerekçesi *Resolution Center*'da yazar. Bana iletin, düzeltip yeniden gönderelim.

## 6. Güncellemeler

Her yeni sürümde `project.pbxproj` içindeki `CURRENT_PROJECT_VERSION` (yapı numarası) artırılır, `MARKETING_VERSION` sürüm adı olur. Sonra yeniden *Archive › Upload* yapılır ve App Store Connect'te yeni sürüm açılır.

## Tanıtım görselleri (Header ve Search Results)

`tanitim/` klasöründe: ürün sayfası başlığı (`header-*.png`) ve arama sonucu görseli (`search-results-*.png`), 1920×1280. Apple'ın istediği büyük boylar (5244×2950, 3840×2560) aynı tasarımdan üretilir:
`cd app-store/tanitim && node cek2.js` (tasarım `tasarim.html`; Playwright gerekir).
