#!/bin/bash
# Cihazio Mac paketi (.app, zip) — Linux'ta da çalışır. Apple Silicon ve Intel için Java gömülü.
# Kullanım: desktop/ klasöründe  ./paketle-mac.sh [jre-klasörü]
set -euo pipefail
cd "$(dirname "$0")"
VER=$(grep -o 'DESKTOP_VERSION = "[^"]*"' src/main/kotlin/DesktopMain.kt | cut -d'"' -f2)
JRE_DIR=${1:-build/jre}
JV=21.0.5_11; JT=jdk-21.0.5%2B11
mkdir -p "$JRE_DIR"
for a in aarch64 x64; do
  f=OpenJDK21U-jre_${a}_mac_hotspot_${JV}.tar.gz
  [ -f "$JRE_DIR/$f" ] || curl -sSL -o "$JRE_DIR/$f" "https://github.com/adoptium/temurin21-binaries/releases/download/$JT/$f"
  # İndirilen Java'nın bütünlüğü yayıncının SHA-256 özetiyle doğrulanır
  (cd "$JRE_DIR" && curl -sSL "https://github.com/adoptium/temurin21-binaries/releases/download/$JT/$f.sha256.txt" | sha256sum -c - >/dev/null)
done
gradle -q macJars

OUT=build/mac; rm -rf "$OUT"; mkdir -p "$OUT/jars"
cp build/mac-jars/*.jar "$OUT/jars/"
# Simge kütüphanesinden yalnızca uygulamanın kullandığı simgeler kalır (37 MB → birkaç yüz KB)
python3 - "$OUT/jars" ../android/app/src/main/java src/main/kotlin <<'PY'
import sys, re, os, zipfile, glob
jars, *srcs = sys.argv[1:]
used = set()
for d in srcs:
    for root, _, fs in os.walk(d):
        for f in fs:
            if not f.endswith(".kt"): continue
            t = open(os.path.join(root, f), encoding="utf-8").read()
            for m in re.finditer(r"Icons\.(AutoMirrored\.)?(Filled|Outlined|Rounded|Default)\.([A-Za-z0-9]+)", t):
                used.add((("automirrored/" if m.group(1) else "") + m.group(2).lower().replace("default", "filled"), m.group(3)))
            for m in re.finditer(r"^import androidx\.compose\.material\.icons\.([a-z.]+)\.([A-Za-z0-9]+)$", t, re.M):
                used.add((m.group(1).replace(".", "/"), m.group(2)))
src = glob.glob(os.path.join(jars, "material-icons-extended-*.jar"))[0]
dst = src + ".tmp"
with zipfile.ZipFile(src) as zi, zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as zo:
    for e in zi.infolist():
        m = re.match(r"androidx/compose/material/icons/(.+)/([A-Za-z0-9]+)Kt(\$.*)?\.class$", e.filename)
        if m and (m.group(1), m.group(2)) not in used: continue
        zo.writestr(e, zi.read(e.filename))
os.replace(dst, src)
print("simge:", len(used), "kullanılan,", os.path.getsize(src) // 1024, "KB")
PY

# Her işlemci için ayrı paket: Apple Silicon (aarch64) ve Intel (x64)
for a in aarch64 x64; do
  if [ $a = aarch64 ]; then NAME=AppleSilicon; SK=macos-arm64; else NAME=Intel; SK=macos-x64; fi
  APP=$OUT/$NAME/Cihazio.app; C=$APP/Contents
  mkdir -p "$C/MacOS" "$C/Resources" "$C/app" "$C/runtime"
  cp "$OUT"/jars/*.jar "$C/app/"
  rm -f "$C"/app/skiko-awt-runtime-macos-*.jar; cp "$OUT"/jars/skiko-awt-runtime-$SK-*.jar "$C/app/"
  tar xzf "$JRE_DIR/OpenJDK21U-jre_${a}_mac_hotspot_${JV}.tar.gz" -C "$C/runtime" --strip-components=3 --wildcards '*/Contents/Home/*'
# Simge (1024 → icns)
python3 - "$C/Resources/Cihazio.icns" <<'PY'
import sys
from PIL import Image
im = Image.open("src/main/resources/simge.png").convert("RGBA").resize((1024, 1024), Image.LANCZOS)
im.save(sys.argv[1], sizes=[(16,16),(32,32),(64,64),(128,128),(256,256),(512,512),(1024,1024)])
PY

cat > "$C/MacOS/Cihazio" <<'SH'
#!/bin/bash
DIR="$(cd "$(dirname "$0")/.." && pwd)"
exec "$DIR/runtime/bin/java" -Xdock:name=Cihazio -Xdock:icon="$DIR/Resources/Cihazio.icns" \
  -Dapple.awt.application.name=Cihazio -Dapple.awt.application.appearance=system -Dfile.encoding=UTF-8 \
  -Xmx768m -cp "$DIR/app/*" com.cepatolyesi.app.DesktopMainKt
SH
chmod 755 "$C/MacOS/Cihazio"

cat > "$C/Info.plist" <<PL
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
  <key>CFBundleName</key><string>Cihazio</string>
  <key>CFBundleDisplayName</key><string>Cihazio</string>
  <key>CFBundleIdentifier</key><string>com.cihazio.app</string>
  <key>CFBundleExecutable</key><string>Cihazio</string>
  <key>CFBundleIconFile</key><string>Cihazio</string>
  <key>CFBundlePackageType</key><string>APPL</string>
  <key>CFBundleShortVersionString</key><string>$VER</string>
  <key>CFBundleVersion</key><string>$VER</string>
  <key>CFBundleDevelopmentRegion</key><string>tr</string>
  <key>LSMinimumSystemVersion</key><string>11.0</string>
  <key>LSApplicationCategoryType</key><string>public.app-category.business</string>
  <key>NSHighResolutionCapable</key><true/>
  <key>NSSupportsAutomaticGraphicsSwitching</key><true/>
</dict></plist>
PL

  (cd "$OUT/$NAME" && zip -qry9 "../Cihazio-Mac-$NAME-$VER.zip" Cihazio.app)
done
rm -rf "$OUT/jars"
ls -la "$OUT"/*.zip
