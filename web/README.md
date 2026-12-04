# Cihazio web paneli (cihazio.com/panel)

Telefondaki uygulamanın aynısı, tarayıcıda. Android uygulamasının Kotlin kaynakları Kotlin/Wasm + Compose ile
tarayıcı için derlenir. Ayrı bir web kodu yazılmadı: Android'de eklenen her özellik panele de gelir.

- `build.gradle.kts`: Android kaynaklarını (`android/app/src/main/java`) ve iPhone sürümünün platformdan bağımsız
  Java/Android karşılıklarını (`ios/uygulama/src/iosMain/kotlin/uyum`) kopyalayıp derler.
- `src/wasmJsMain/kotlin`: tarayıcıya özgü parçalar
  - dosyalar: tarayıcının veritabanında (IndexedDB)
  - sunucuya istekler: XMLHttpRequest
  - fotoğraf ve dosya seçme / indirme
  - kamerayla barkod okuma: BarcodeDetector; Chrome, Edge ve Android'de var
  - Excel okumak için deflate açıcı
- `src/wasmJsMain/resources/index.html`: sayfa, açılışta verileri yükler; kamera katmanı.

Tarayıcıda olmayanlar:
- **Wi-Fi etiket yazıcısı:** tarayıcı ağdaki yazıcıya bağlanamaz.
- **Kimlik kartındaki yazıyı okuma:** fotoğraf çekilir, TC ve ad elle yazılır.
- **Safari/Firefox'ta kamerayla barkod okuma.**

## Derleme

    cd web && gradle wasmJsBrowserDistribution

Çıktı: `web/build/dist/wasmJs/productionExecutable/`.

## Yayınlama

`python3 worker/api/deploy.py` yükler:
- sunucu kodunu,
- panel dosyalarını (derleme çıktısı ve `tac/` IMEI veritabanı) Cloudflare'in statik dosyalarına.

## Yerelde deneme

Derleme çıktısını `panel/` olarak, `tac/` klasörünü `panel/tac/` olarak sunan bir klasörde `python3 -m http.server` çalıştırın.
`http://localhost:8000/panel/` adresini açın.

Giriş yapmadan örnek verilerle denemek için sayfa açılmadan önce `globalThis.cihazioOzellik = {"cep.girisSiz": "1"}` verilir.
Örnek veri, Android'deki `StoreShotsTest` testinin yazdığı `android/app/build/web-ornek.json` dosyasındadır.
