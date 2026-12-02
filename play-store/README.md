# Google Play'e yükleme rehberi – Cihazio

Bu klasörde mağaza için gereken her şey var. Uygulama tarafında yapılması gerekenler tamam:

- **Hedef sürüm:** Android 16 (API 36) – Google Play'in istediği en yeni sürüm.
- **Yükleme dosyası (AAB):** Geliştirme bitince, yayından hemen önce imzalı olarak üretilecek (`gradle bundleRelease`). Play Console'a APK değil bu dosya yüklenir.
- **Hesap silme:** Uygulamada *Ayarlar › Hesap › Hesabı sil*; web'de https://cep-atolyesi-api.hvt8b9y5zt.workers.dev/hesap-sil
- **Gizlilik politikası:** https://cep-atolyesi-api.hvt8b9y5zt.workers.dev/gizlilik
- **e-Devlet açıklaması:** IMEI sonucunun altında, Ayarlar › Hakkında'da ve gizlilik politikasında "T.C. devleti ile bağlantılı değildir, bilgi e-Devlet'in herkese açık sorgusundan alınır" yazıyor.

## Dosyalar

| Dosya | Play Console'da nereye |
|---|---|
| `simge-512.png` | Ana mağaza girişi › Uygulama simgesi |
| `tanitim-1024x500.png` | Ana mağaza girişi › Öne çıkan grafik |
| `ekranlar/1…6.png` (1080×1920) | Ana mağaza girişi › Telefon ekran görüntüleri |

## 1. Geliştirici hesabı (sizin yapmanız gereken)

1. https://play.google.com/console adresinde Google hesabınızla **kişisel** ya da **kuruluş** hesabı açın (25 $ bir kerelik).
   - Kuruluş hesabı için D-U-N-S numarası gerekir; şahıs şirketiyseniz kişisel hesap daha hızlıdır.
2. Kimlik doğrulamasını yapın (nüfus cüzdanı/ehliyet fotoğrafı, adres). Birkaç gün sürebilir.
3. Telefon numaranızı Play Console uygulamasıyla doğrulayın.

## 2. Uygulamayı oluşturma

*Tüm uygulamalar › Uygulama oluştur*
- Uygulama adı (Play'de görünen başlık, en fazla 30 karakter): **Cihazio: Tamir, Stok ve Kasa**
- Paket adı (uygulama kimliği): `com.cihazio.app` — ilk yüklemeden sonra değiştirilemez
- Varsayılan dil: **Türkçe – tr-TR**
- Uygulama mı oyun mu: **Uygulama**
- Ücretsiz mi ücretli mi: **Ücretsiz**

## 3. Mağaza metinleri

**Kısa açıklama (en fazla 80 karakter):**

> Telefon tamircisi ve alım-satım mağazası için tamir, stok, kasa ve etiket defteri

**Tam açıklama:**

> Cihazio, telefon tamir ve ikinci el alım-satım mağazaları için hazırlanmış bir iş defteridir. Tamire gelen cihazlar, alınıp satılan telefonlar, parça stoğu ve kasa tek uygulamada; mağazadaki bütün telefonlarda aynı anda güncel.
>
> TAMİR TAKİBİ
> • Müşteri, cihaz, arıza, ücret ve ön ödeme kaydı; rehberden müşteri seçme
> • Bekliyor, Tamirde, Parça bekliyor, Hazır, Teslim edildi, İade durumları
> • Ekran kilidi (PIN, şifre ya da desen) kaydı
> • Cihaz fotoğrafları
> • Hazır olan cihazı müşteriye WhatsApp'tan bildirme
> • Uzun süredir bekleyen işler için uyarı, garanti takibi ve müşteri geçmişi
>
> ALIM-SATIM
> • Alınan telefonun IMEI'si, satıcı bilgisi, alış ve satış fiyatı
> • Satışta garanti süresi, kâr hesabı
> • IMEI'den marka/model bulma ve kayıt durumunu sorgulama
>
> STOK VE KASA
> • Parça ve aksesuar stoğu, azalan ürün uyarısı
> • Tamirde kullanılan parça stoktan düşer, stok geçmişinde hangi cihaza takıldığı görünür
> • Gelir-gider kaydı, aylık özet, kâr ve grafikler
>
> ETİKET YAZICI
> • Wi-Fi etiket yazıcısıyla cihaza ve satılık telefona etiket basma
> • Kendi etiket tasarımınızı yapın (QR, barkod, IMEI, şifre, fiyat…)
>
> ÇALIŞANLAR VE MAĞAZALAR
> • İşletme hesabı açın, çalışanlarınızı e-postayla davet edin
> • Her çalışanın yetkilerini ayrı ayrı belirleyin
> • Birden fazla mağaza, mağazalar arası stok transferi ve tüm mağazaların özeti
> • İnternet yokken de çalışır; bağlantı gelince eşitlenir
>
> BARKOD VE IMEI
> • Kutudaki barkodu kamerayla ya da ekran görüntüsünden okuyun
>
> Not: Cihazio T.C. devleti, e-Devlet Kapısı ya da herhangi bir kamu kurumuyla bağlantılı değildir. IMEI kayıt durumu, e-Devlet Kapısı'nın (turkiye.gov.tr) herkese açık IMEI sorgusundan alınır ve resmî belge yerine geçmez.

- Uygulama kategorisi: **İş** (Business)
- E-posta: destek için kullanacağınız e-posta
- Gizlilik politikası URL'si: https://cep-atolyesi-api.hvt8b9y5zt.workers.dev/gizlilik

## 4. Uygulama içeriği formları (Politika › Uygulama içeriği)

**Gizlilik politikası:** yukarıdaki adres.

**Uygulama erişimi:** "Tüm veya bazı işlevler kısıtlı" → *Talimat ekle*:
Google'ın inceleyicisi için bir işletme hesabı açıp e-postasını ve şifresini buraya yazın (e-posta doğrulaması yapılmış olsun). Örnek: `inceleme@...` / şifre. Açıklama: "Uygulama mağaza hesabıyla açılır. Bu hesapla girildiğinde bütün sekmeler kullanılabilir."

**Reklamlar:** Hayır, reklam yok.

**İçerik derecelendirmesi:** Anketi doldurun → Kategori: *Yardımcı program, üretkenlik, iletişim veya diğer*. Şiddet, cinsellik, kumar vb. sorulara **Hayır**. Kullanıcılar arası etkileşim: **Hayır** (yalnızca mağaza içi kayıt). Sonuç: 3+ / Herkes.

**Hedef kitle:** 18 yaş ve üzeri. "Çocukların ilgisini çekebilir mi" → Hayır.

**Haber uygulaması:** Hayır. **COVID-19:** Hayır. **Devlet uygulaması:** **Hayır** (uygulama devlete ait değil; açıklama metninde bağlantısız olduğu yazıyor).

**Finansal özellikler:** Hiçbiri.

**Sağlık:** Hiçbiri.

### Veri güvenliği formu

- Uygulama kullanıcı verisi topluyor ya da paylaşıyor mu? **Evet**
- Aktarılan bütün veriler şifreleniyor mu? **Evet** (HTTPS)
- Kullanıcılar verilerinin silinmesini isteyebilir mi? **Evet** → Hesap silme URL'si: https://cep-atolyesi-api.hvt8b9y5zt.workers.dev/hesap-sil

İşaretlenecek veri türleri (hepsi: **Toplanıyor**, **Paylaşılmıyor**, işleme **Zorunlu**, amaç **Uygulama işlevselliği** ve **Hesap yönetimi**):

| Kategori | Veri türü | Not |
|---|---|---|
| Kişisel bilgiler | Ad | Kullanıcı ve müşteri adları |
| Kişisel bilgiler | E-posta adresi | Giriş için |
| Kişisel bilgiler | Telefon numarası | Müşteri telefonları |
| Kişisel bilgiler | Diğer bilgiler | IMEI, satıcının TC kimlik numarası (girilirse) |
| Fotoğraflar ve videolar | Fotoğraflar | Cihaz fotoğrafları, satanın kimlik kartı fotoğrafı (alım-satım) |
| Finansal bilgiler | Diğer finansal bilgiler | Kasa ve fiyat kayıtları |
| Uygulama etkinliği | Diğer kullanıcı tarafından oluşturulan içerik | Tamir notları, stok |
| Cihaz veya diğer kimlikler | Cihaz veya diğer kimlikler | Oturumda telefon modeli |

Konum, kişiler listesi (rehberden yalnızca seçilen kişi okunur, liste gönderilmez), sağlık, mesajlar, tarama geçmişi: **toplanmıyor**.

## 5. Kapalı test (yeni kişisel hesaplar için zorunlu)

2023'ten sonra açılan **kişisel** geliştirici hesaplarında üretime çıkmadan önce:
1. *Test › Kapalı test* bölümünde bir test kanalı oluşturun, AAB dosyasını yükleyin.
2. Test edenler listesine **en az 12 kişinin** Gmail adresini ekleyin (çalışanlar, tanıdık mağazalar).
3. Katılım bağlantısını bu kişilere gönderin; hepsi testi kabul edip uygulamayı Play'den kursun.
4. Bu kişilerin **14 gün boyunca** kesintisiz testte kalması gerekir. Arada uygulamayı açıp kullanmaları iyi olur.
5. 14 gün dolunca *Kontrol paneli › Üretime erişim başvurusu*ndaki soruları cevaplayın; onaydan sonra üretim sürümünü yayınlayın.

Kuruluş hesaplarında bu şart yoktur; doğrudan *Üretim* kanalına yükleyebilirsiniz.

## 6. İmza anahtarı

Play App Signing varsayılan olarak açıktır: Google, uygulamayı kendi anahtarıyla imzalar; bizim anahtarımız **yükleme anahtarı** olur. `android/keystore.properties` ve `.jks` dosyasını **kaybetmeyin ve kimseyle paylaşmayın**; sonraki güncellemeler aynı yükleme anahtarıyla yüklenmelidir.

Not: Play'den kurulan sürüm Google'ın anahtarıyla imzalandığı için, telefona daha önce APK olarak kurduğunuz sürümün üzerine güncelleme olarak kurulmaz. Play sürümüne geçerken önce eski uygulamayı kaldırın (kayıtlar sunucuda olduğu için tekrar giriş yapınca geri iner).

## 7. Güncelleme yüklerken

Her yeni sürümde `android/app/build.gradle.kts` içindeki `versionCode` bir artırılır, `gradle bundleRelease` ile yeni AAB üretilir.
