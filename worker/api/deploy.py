#!/usr/bin/env python3
"""
Sunucuyu Cloudflare'e yükler: API/site kodu (bütün .js modülleri) ve web paneli (cihazio.com/panel).
Panel dosyaları (Kotlin/Wasm derlemesi + tac/ IMEI veritabanı) Cloudflare KV'ye (cihazio-panel) yazılır; Worker bunları
PANEL bağlantısıyla sunar. Panel derlenmemişse (web/build/dist yoksa) yalnızca kod yüklenir, paneldeki dosyalar korunur. Cloudflare API anahtarı ortamdan/vekilden gelir.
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
                if n.endswith(".map"): continue   # hata ayıklama haritası yayına gerekmez
                full = os.path.join(d, n)
                out[prefix + os.path.relpath(full, base).replace(os.sep, "/")] = full
    return out


KV = "0889e2a640e94502a4813a194e78b4c7"   # cihazio-panel
KVAPI = f"{API}/storage/kv/namespaces/{KV}"


def kv_bulk(method, payload):
    r = curl(["-X", method, f"{KVAPI}/bulk", "-H", f"Authorization: Bearer {TOKEN}", "-H", "Content-Type: application/json",
              "--data-binary", "@-"], json.dumps(payload).encode())
    if not r.get("success"): sys.exit(f"Panel dosyaları yazılamadı: {r.get('errors')}")


def upload_panel():
    """Panel dosyalarını KV'ye yazar: yalnızca değişenler (önceki yüklemenin listesi panel/.manifest'te); artık olmayanlar silinir"""
    files = panel_files()
    hashes = {path.lstrip("/"): hashlib.sha256(open(full, "rb").read()).hexdigest() for path, full in files.items()}
    r = subprocess.run(["curl", "-s", f"{KVAPI}/values/panel%2F.manifest", "-H", f"Authorization: Bearer {TOKEN}"], capture_output=True)
    try: old = json.loads(r.stdout)
    except Exception: old = {}
    if not isinstance(old, dict) or "errors" in old: old = {}
    changed = [k for k, h in hashes.items() if old.get(k) != h]
    gone = [k for k in old if k not in hashes]
    print(f"Panel: {len(files)} dosya, {len(changed)} tanesi yeni/değişmiş, {len(gone)} tanesi silinecek")
    batch, size = [], 0
    for k in changed:
        v = base64.b64encode(open(files["/" + k], "rb").read()).decode()
        if batch and size + len(v) > 50_000_000:
            kv_bulk("PUT", batch); batch, size = [], 0
        batch.append({"key": k, "value": v, "base64": True}); size += len(v)
    if batch: kv_bulk("PUT", batch)
    kv_bulk("PUT", [{"key": "panel/.manifest", "value": json.dumps(hashes)}])
    if gone: kv_bulk("DELETE", gone)


def deploy():
    meta = {"main_module": "api-worker.js", "compatibility_date": "2024-11-01",
            "bindings": [{"type": "d1", "name": "DB", "id": "d80d0c40-cc4f-4dd9-8249-38961085cb9a"},
                         {"type": "kv_namespace", "name": "PANEL", "namespace_id": KV}],
            "keep_bindings": ["secret_text", "plain_text"]}
    form = ["-F", "metadata=" + json.dumps(meta) + ";type=application/json"]
    for n in sorted(os.listdir(HERE)):
        if n.endswith(".js"): form += ["-F", f"{n}=@{os.path.join(HERE, n)};type=application/javascript+module"]
    r = curl(["-X", "PUT", f"{API}/workers/scripts/{SCRIPT}", "-H", f"Authorization: Bearer {TOKEN}"] + form)
    print("yüklendi" if r.get("success") else r.get("errors"))


if __name__ == "__main__":
    if os.path.isdir(DIST): upload_panel()
    else: print("Panel derlenmemiş (web/build/dist yok): yalnızca sunucu kodu yüklenir, paneldeki dosyalar korunur")
    deploy()
