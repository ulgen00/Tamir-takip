# Tamirix – Mac kurulumu

## 1. Doğru dosyayı seçin
Sol üstteki  menüsü › **Bu Mac Hakkında**:
- **Çip: Apple M1 / M2 / M3 / M4…** → `Tamirix-Mac-AppleSilicon-<sürüm>.zip`
- **İşlemci: Intel…** → `Tamirix-Mac-Intel-<sürüm>.zip`

## 2. Kurun
1. Zip dosyasına çift tıklayın; yanında **Tamirix** uygulaması çıkar.
2. Tamirix'i **Uygulamalar** (Applications) klasörüne sürükleyin.

## 3. İlk açılış (bir kez)
Uygulama Apple'a kayıtlı bir geliştirici imzası taşımadığı için Mac ilk açılışta uyarı verir:
1. Tamirix'e çift tıklayın; "doğrulanamadı" uyarısında **Bitti**'ye basın.
2. **Sistem Ayarları › Gizlilik ve Güvenlik**'i açın, aşağı kaydırın.
3. "Tamirix engellendi" satırındaki **Yine de Aç**'a basın, Mac şifrenizi girin.
4. Tamirix'i tekrar açın, çıkan pencerede **Aç**'a basın.

Daha eski macOS'larda (14 ve öncesi): Tamirix'e **sağ tıklayın › Aç › Aç** yeterlidir.

Alternatif (Terminal): `xattr -cr /Applications/Tamirix.app` yazıp Enter'a basın, sonra uygulamayı açın.

## 4. Kullanım
- Telefondaki e-posta ve şifrenizle girin; kayıtlar sunucudan iner, telefonlarla otomatik eşitlenir.
- **Barkod:** USB ya da Bluetooth barkod okuyucu, IMEI kutusuna tıklayınca doğrudan yazar. Fotoğraftaki barkod için "Galeriden seç".
- **Etiket yazıcısı:** Mac yazıcıyla aynı ağdaysa Ayarlar › Etiket yazıcısı bölümü telefondaki gibi çalışır.
- **Fotoğraflar:** Bilgisayardan seçilerek eklenir; telefonda çekilenler burada da görünür.
- **WhatsApp:** Mesaj WhatsApp Web ya da Mac'teki WhatsApp uygulamasında açılır.
- Mac'te olmayanlar: kamera ile barkod/fotoğraf, rehberden kişi seçme, uygulama simgesi değiştirme, telefonla arama.

## Veriler ve güncelleme
- Veriler: `~/Library/Application Support/Tamirix` (asıl kayıtlar sunucuda).
- Yeni sürümde eski Tamirix'i Uygulamalar'dan silip yenisini sürükleyin; giriş ve ayarlar korunur.
