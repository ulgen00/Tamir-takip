# Cihazio Windows kurulumu

## Kurulum
1. `Cihazio-Windows-<sürüm>.zip` dosyasına sağ tıklayıp **Tümünü ayıkla** deyin. Örneğin `Belgeler\Cihazio` klasörüne çıkarın.
   Zip'in içinden doğrudan çalıştırmayın.
2. Klasördeki **Cihazio.exe**'yi açın. Kolay erişim için sağ tıklayıp **Başlat'a sabitle** ya da **Masaüstüne kısayol** oluşturabilirsiniz.
3. Windows "Bilinmeyen yayımcı" uyarısı verirse **Ek bilgi › Yine de çalıştır** deyin.
4. Telefondaki hesabınızla giriş yapın; kayıtlarınız eşitlenir.

Java ve telefon araçları programın içinde gelir, ayrıca bir şey kurmanız gerekmez. İki istisna var:

## iPhone için: Apple Devices
iPhone'un Windows'ta tanınması için Apple'ın sürücüsü gerekir.
- Microsoft Store'dan **Apple Devices** uygulamasını kurun (Windows 10/11). Eski Windows'ta **iTunes** da olur.
- Kurduktan sonra bir kez iPhone'u bağlayıp telefonda **Güven** deyin.

## Android için: USB hata ayıklama
1. Telefonda **Ayarlar › Telefon hakkında › Yazılım bilgileri**'nde **Yapım numarası**'na 7 kez dokunun.
2. **Ayarlar › Geliştirici seçenekleri › USB hata ayıklama**'yı açın.
3. Telefonu bağlayınca çıkan "USB hata ayıklamaya izin verilsin mi?" sorusuna **İzin ver** deyin.
4. Telefon görünmezse üreticinin USB sürücüsünü kurun (Samsung: "Samsung USB Driver", diğerleri: "Google USB Driver").
Testten sonra USB hata ayıklamayı tekrar kapatabilirsiniz.

## Cihaz bağla sekmesi
- **Bilgi ve test:** model, IMEI, seri no, depolama, yazılım sürümü, pil sağlığı ve şarj döngüsü, iCloud (Bul) / Google hesabı kilidi.
  "Yeni tamir kaydı" ya da "Telefon alımı" ile bilgiler ve test sonucu forma dolu gelir. Aynı IMEI'li kayıt varsa sonucu o kayda ekleyebilirsiniz.
- **Panic analizi:** kendiliğinden yeniden başlayan iPhone'un panic kayıtlarını telefondan alır (ya da .ips dosyasını açar) ve
  arızanın büyük ihtimalle hangi parçadan geldiğini yazar. Bu bir tahmindir; kesin teşhis için parçayı kontrol edin.
- **Yazılım yükle (iPhone):** Apple'ın imzaladığı iOS sürümünü indirip yükler.
  - **Güncelle:** veriler kalır.
  - **Geri yükle:** telefondaki her şey silinir. Bul (Find My) açıksa kurulumda iCloud şifresi istenir.
  - Açılmayan telefon için **Kurtarma moduna al** ya da DFU talimatını kullanın.
  - İnternetten indirmek yerine **Dosya seç (.ipsw)** ile bilgisayardaki bir yazılım dosyasını da yükleyebilirsiniz; dosyanın o modele ait olduğu kontrol edilir.
  - İnen iOS dosyaları `Kullanıcı klasörü\Cihazio\yazilim` içinde saklanır (her biri 6–9 GB). Yer açmak için silebilirsiniz.
  - Yükleme sırasında kabloyu çıkarmayın, bilgisayarı uyku moduna almayın. Arka USB girişleri ve orijinal kablo daha sorunsuzdur.
