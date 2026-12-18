# Simge kütüphanesinden yalnızca uygulamanın kullandığı simgeler kalır (37 MB → birkaç yüz KB)
# Kullanım: python3 simge-kucult.py <jar-klasörü> <kaynak-klasörleri...>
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
