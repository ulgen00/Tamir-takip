#!/usr/bin/env python3
"""
Sunucuyu Cloudflare'e yükler: API/site kodu (bütün .js modülleri) ve web paneli (cihazio.com/panel).
Panel dosyaları (Kotlin/Wasm derlemesi + tac/ IMEI veritabanı) Cloudflare'in statik dosyalarına (Workers Static Assets)
yüklenir; Worker bunlara ASSETS bağlantısıyla ulaşır. Panel derlenmemişse (web/build/dist yoksa) yalnızca kod yüklenir
ve önceki panel dosyaları korunur. Cloudflare API anahtarı ortamdan/vekilden gelir.
Kullanım: python3 deploy.py
"""
import base64, hashlib, json, mimetypes, os, subprocess, sys

ACC = "e3b318cbbcd578ebc7cf18101fa11d18"
SCRIPT = "cep-atolyesi-api"
API = f"https://api.cloudflare.com/client/v4/accounts/{ACC}"
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
DIST = os.path.join(ROOT, "web", "build", "dist", "wasmJs", "productionExecutable")
TAC = os.path.join(ROOT, "tac")
TOKEN = os.environ.get("CF_TOKEN", "dummy")
mimetypes.add_type("application/wasm", ".wasm"); mimetypes.add_type("text/javascript", ".mjs"); mimetypes.add_type("text/javascript", ".js")


def curl(args, data=None):
    r = subprocess.run(["curl", "-s", "--retry", "3"] + args, input=data, capture_output=True)
    try:
        return json.loads(r.stdout)
    except Exception:
        sys.exit("Cloudflare'den anlaşılmayan cevap: " + r.stdout[:300].decode(errors="replace"))


def panel_files():
    """Yayın yolu -> yerel dosya"""
    out = {}
    for base, prefix in ((DIST, "/panel/"), (TAC, "/panel/tac/")):
        for d, _, names in os.walk(base):
            for n in names:
                full = os.path.join(d, n)
                out[prefix + os.path.relpath(full, base).replace(os.sep, "/")] = full
    return out


def upload_assets():
    files = panel_files()
    manifest, by_hash = {}, {}
    for path, full in files.items():
        b = open(full, "rb").read()
        h = hashlib.sha256(b + os.path.splitext(full)[1].encode()).hexdigest()[:32]
        manifest[path] = {"hash": h, "size": len(b)}
        by_hash[h] = full
    s = curl(["-X", "POST", f"{API}/workers/scripts/{SCRIPT}/assets-upload-session", "-H", f"Authorization: Bearer {TOKEN}",
              "-H", "Content-Type: application/json", "--data-binary", "@-"], json.dumps({"manifest": manifest}).encode())
    if not s.get("success"): sys.exit(f"Yükleme oturumu açılamadı: {s.get('errors')}")
    jwt, buckets = s["result"]["jwt"], s["result"].get("buckets") or []
    print(f"Panel: {len(files)} dosya, {sum(len(b) for b in buckets)} tanesi yeni/değişmiş")
    done = jwt
    for i, bucket in enumerate(buckets):
        form = []
        for h in bucket:
            full = by_hash[h]
            tmp = os.path.join("/tmp", "cihazio-asset-" + h)
            open(tmp, "wb").write(base64.b64encode(open(full, "rb").read()))
            form += ["-F", f"{h}=@{tmp};type={mimetypes.guess_type(full)[0] or 'application/octet-stream'}"]
        r = curl(["-X", "POST", f"{API}/workers/assets/upload?base64=true", "-H", f"Authorization: Bearer {jwt}"] + form)
        for h in bucket: os.remove(os.path.join("/tmp", "cihazio-asset-" + h))
        if not r.get("success"): sys.exit(f"Panel dosyaları yüklenemedi: {r.get('errors')}")
        if r.get("result", {}).get("jwt"): done = r["result"]["jwt"]
        print(f"  {i + 1}/{len(buckets)} grup yüklendi")
    return done


def deploy(assets_jwt):
    meta = {"main_module": "api-worker.js", "compatibility_date": "2024-11-01",
            "bindings": [{"type": "d1", "name": "DB", "id": "d80d0c40-cc4f-4dd9-8249-38961085cb9a"}, {"type": "assets", "name": "ASSETS"}],
            "keep_bindings": ["secret_text", "plain_text"]}
    if assets_jwt:
        meta["assets"] = {"jwt": assets_jwt, "config": {"html_handling": "auto-trailing-slash", "not_found_handling": "none"}}
    else:
        meta["keep_assets"] = True
    form = ["-F", "metadata=" + json.dumps(meta) + ";type=application/json"]
    for n in sorted(os.listdir(HERE)):
        if n.endswith(".js"): form += ["-F", f"{n}=@{os.path.join(HERE, n)};type=application/javascript+module"]
    r = curl(["-X", "PUT", f"{API}/workers/scripts/{SCRIPT}", "-H", f"Authorization: Bearer {TOKEN}"] + form)
    print("yüklendi" if r.get("success") else r.get("errors"))


if __name__ == "__main__":
    deploy(upload_assets() if os.path.isdir(DIST) else None)
