"""Tanıtım sitesindeki ekran görüntülerini küçültüp site-gorseller.js içine gömer (sunucu tek dosyalık kalır).
Kullanım: python3 worker/api/site-gorseller.py  (play-store/ekranlar'dan okur)"""
import base64, io, os
from PIL import Image
here = os.path.dirname(os.path.abspath(__file__))
src = os.path.join(here, "..", "..", "play-store", "ekranlar")
out = ["// Otomatik üretilir: site-gorseller.py. Tanıtım sitesindeki ekran görüntüleri (JPEG, base64).", "export const IMAGES = {"]
for name, f in [("tamir", "1-tamir-listesi.png"), ("alimsatim", "3-alim-satim.png"), ("ozet", "5-ozet.png")]:
    im = Image.open(os.path.join(src, f)).convert("RGB").resize((540, 960), Image.LANCZOS)
    b = io.BytesIO(); im.save(b, "JPEG", quality=80, optimize=True, progressive=True)
    out.append(f'  {name}: "{base64.b64encode(b.getvalue()).decode()}",')
    print(name, len(b.getvalue()) // 1024, "KB")
out.append("};")
open(os.path.join(here, "site-gorseller.js"), "w").write("\n".join(out) + "\n")
