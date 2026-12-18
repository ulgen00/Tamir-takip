#!/bin/bash
# Cihazio Windows paketi (x64, zip) — Linux'ta hazırlanır. İçinde: gömülü Java, Cihazio.exe başlatıcısı,
# iPhone araçları (libimobiledevice, irecovery, idevicerestore; tools/windows-arac/derle.sh ile derlenmiş) ve Android adb.
# Kullanım: desktop/ klasöründe  ./paketle-windows.sh <araç-derleme-klasörü> [indirme-klasörü]
set -euo pipefail
cd "$(dirname "$0")"
ARAC=${1:?derle.sh çalışma klasörü}; DL=${2:-build/indir}
VER=$(grep -o 'DESKTOP_VERSION = "[^"]*"' src/main/kotlin/DesktopMain.kt | cut -d'"' -f2)
JV=21.0.5_11; JT=jdk-21.0.5%2B11; JF=OpenJDK21U-jre_x64_windows_hotspot_${JV}.zip
mkdir -p "$DL"
[ -f "$DL/$JF" ] || curl -sSL -o "$DL/$JF" "https://github.com/adoptium/temurin21-binaries/releases/download/$JT/$JF"
# İndirilen Java'nın bütünlüğü yayıncının SHA-256 özetiyle doğrulanır
(cd "$DL" && curl -sSL "https://github.com/adoptium/temurin21-binaries/releases/download/$JT/$JF.sha256.txt" | sha256sum -c - >/dev/null)
# Android: Google'ın resmi platform-tools paketi (adb)
[ -f "$DL/platform-tools-windows.zip" ] || curl -sSL -o "$DL/platform-tools-windows.zip" https://dl.google.com/android/repository/platform-tools-latest-windows.zip
gradle -q winJars -Pkotlin.compiler.execution.strategy=in-process

OUT=build/windows; P=$OUT/Cihazio; rm -rf "$OUT"; mkdir -p "$P/app" "$P/runtime" "$P/araclar"
cp build/win-jars/*.jar "$P/app/"
python3 simge-kucult.py "$P/app" ../android/app/src/main/java src/main/kotlin
# Java
T=$(mktemp -d); unzip -q "$DL/$JF" -d "$T"; cp -r "$T"/*/* "$P/runtime/"; rm -rf "$T"
# Araçlar (Windows sistem kütüphaneleri dışında bağımlılığı yok)
for t in idevice_id ideviceinfo idevicepair idevicediagnostics idevicecrashreport ideviceenterrecovery irecovery idevicerestore ideviceactivation cihazio-kurulum; do
  x86_64-w64-mingw32-strip -o "$P/araclar/$t.exe" "$ARAC/out/bin/$t.exe"; done
unzip -q "$DL/platform-tools-windows.zip" 'platform-tools/adb.exe' 'platform-tools/AdbWinApi.dll' 'platform-tools/AdbWinUsbApi.dll' 'platform-tools/NOTICE.txt' -d "$P/araclar"
# Lisanslar: araçların kaynakları ve lisans metinleri
mkdir -p "$P/araclar/lisanslar"
for d in libplist glue libusbmuxd libtatsu libimobiledevice libirecovery idevicerestore libideviceactivation libxml2 curl openssl libzip zlib; do
  f=$( (ls "$ARAC/src/$d"/COPYING* "$ARAC/src/$d"/LICENSE* "$ARAC/src/$d"/Copyright 2>/dev/null || true) | head -1); [ -n "$f" ] && cp "$f" "$P/araclar/lisanslar/$d-$(basename "$f").txt"; done
cat > "$P/araclar/lisanslar/KAYNAKLAR.txt" <<TXT
Bu klasördeki iPhone araçları aşağıdaki açık kaynak projelerden, değiştirilmeden (yalnızca Windows için derlenerek) alınmıştır.
Kaynak kodları: https://github.com/libimobiledevice (libplist, libimobiledevice-glue, libusbmuxd, libtatsu, libimobiledevice, libirecovery, idevicerestore, libideviceactivation), https://github.com/GNOME/libxml2
Bağımlılıklar: OpenSSL 3.0, curl 8.11, libzip 1.11, zlib 1.3. Derleme betiği: tools/windows-arac/derle.sh
Android adb: Google Android SDK Platform-Tools (platform-tools/NOTICE.txt).
TXT
# Başlatıcı (Cihazio.exe, simgeli)
python3 - windows/cihazio.ico <<'PY'
import sys
from PIL import Image
Image.open("src/main/resources/simge.png").convert("RGBA").resize((256, 256), Image.LANCZOS).save(sys.argv[1], sizes=[(16,16),(24,24),(32,32),(48,48),(64,64),(128,128),(256,256)])
PY
(cd windows && x86_64-w64-mingw32-windres simge.rc -O coff -o "../$OUT/simge.o")
x86_64-w64-mingw32-gcc -O2 -municode -mwindows -o "$P/Cihazio.exe" windows/baslat.c "$OUT/simge.o"
x86_64-w64-mingw32-strip "$P/Cihazio.exe"
cp WINDOWS-KURULUM.md "$P/KURULUM.md"
(cd "$OUT" && zip -qr9 "Cihazio-Windows-$VER.zip" Cihazio)
ls -la "$OUT/Cihazio-Windows-$VER.zip"
