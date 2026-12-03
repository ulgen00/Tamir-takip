// Müşterinin cihaz durumu sayfası (cihazio.com/d/<kod>): müşteri adının yalnızca ilk adı, cihaz, durum, ücret görünür.
// Telefon numarası, IMEI, ekran kilidi gibi bilgiler hiç gösterilmez.

const esc = (s) => String(s ?? "").replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
const tl = (n) => new Intl.NumberFormat("tr-TR", { maximumFractionDigits: 2 }).format(n) + " ₺";
const tarih = (s) => { const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(s || ""); return m ? `${m[3]}.${m[2]}.${m[1]}` : ""; };
const num = (v) => (typeof v === "number" && isFinite(v) ? v : 0);
function addMonths(d, n) { const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(d || ""); if (!m) return ""; const x = new Date(Date.UTC(+m[1], +m[2] - 1 + n, +m[3])); return x.toISOString().slice(0, 10); }

const STYLE = `:root{--bg:#F3EBDD;--kart:#FBF6EE;--cizgi:#E2D6C4;--yazi:#2b211b;--soluk:#6b5b50;--ana:#7A4A2A;--ok:#2E7D32;--uyari:#B26A00}
@media (prefers-color-scheme:dark){:root{--bg:#1d1814;--kart:#29221c;--cizgi:#3d332a;--yazi:#f1e8dc;--soluk:#bfae9c;--ana:#C98A55;--ok:#66BB6A;--uyari:#FFB74D}}
*{box-sizing:border-box}body{margin:0;font-family:system-ui,-apple-system,"Segoe UI",Roboto,sans-serif;background:var(--bg);color:var(--yazi);line-height:1.5}
main{max-width:520px;margin:0 auto;padding:22px 16px 40px}.ust{color:var(--soluk);font-size:14px}h1{font-size:24px;margin:4px 0 2px}
.kart{background:var(--kart);border:1px solid var(--cizgi);border-radius:16px;padding:16px;margin-top:14px}
.durum{font-size:22px;font-weight:800;color:var(--ana)}.not{color:var(--soluk);font-size:14px}
ol{list-style:none;margin:14px 0 0;padding:0}li{display:flex;gap:12px;align-items:flex-start;padding:6px 0;color:var(--soluk)}
li i{flex:0 0 22px;height:22px;border-radius:50%;border:2px solid var(--cizgi);margin-top:1px}li.ok{color:var(--yazi)}li.ok i{background:var(--ok);border-color:var(--ok)}
li.simdi{color:var(--yazi);font-weight:700}li.simdi i{border-color:var(--ana);background:radial-gradient(circle,var(--ana) 40%,transparent 45%)}
.satir{display:flex;justify-content:space-between;padding:4px 0}.satir b{font-size:17px}.kalan b{color:var(--ana);font-size:20px}
label{display:block;margin:10px 0 6px}input{width:100%;font:inherit;font-size:18px;padding:12px 14px;border-radius:12px;border:1px solid var(--cizgi);background:var(--bg);color:var(--yazi)}
button{margin-top:16px;width:100%;font:inherit;font-weight:700;font-size:17px;padding:13px;border:0;border-radius:26px;background:var(--ana);color:#FBF6EE;cursor:pointer}
footer{margin-top:22px;font-size:13px;color:var(--soluk);text-align:center}a{color:var(--ana)}`;

const page = (title, inner, status = 200) => new Response(`<!doctype html><html lang="tr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="robots" content="noindex"><title>${esc(title)}</title><style>${STYLE}</style></head><body><main>${inner}
<footer><a href="https://cihazio.com">Cihazio</a> ile takip ediliyor</footer></main></body></html>`,
  { status, headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store", "X-Robots-Tag": "noindex" } });

/** Tamir takibi: kayıt numarası + telefonla sorgulama formu (cihazio.com/takip) */
export function trackForm(msg = "", no = "", tel = "", status = 200) {
  return page("Tamir takibi – Cihazio", `<div class="ust"><a href="/">Cihazio</a></div><h1>Tamir takibi</h1>
<p class="not">Cihazınızı bıraktığınız mağazanın verdiği fişteki ya da WhatsApp mesajındaki <b>kayıt numarasını</b> ve kayıtta yazan telefon numaranızı girin.</p>
<form method="post" action="/takip" class="kart">
${msg ? `<p style="color:var(--uyari);margin:0 0 10px"><b>${esc(msg)}</b></p>` : ""}
<label for="no"><b>Kayıt no</b></label><input id="no" name="no" value="${esc(no)}" placeholder="Örn. K3F9A2" autocomplete="off" autocapitalize="characters" required maxlength="12">
<label for="tel"><b>Telefon numaranız</b></label><input id="tel" name="tel" value="${esc(tel)}" placeholder="05xx xxx xx xx" inputmode="tel" autocomplete="tel" required maxlength="20">
<button type="submit">Sorgula</button></form>
<p class="not" style="margin-top:14px">Bilgileriniz yalnızca bu sorgu için kullanılır. Telefon numaranız, IMEI ve ekran kilidi gibi bilgiler sayfada gösterilmez.</p>`, status);
}

export function statusGone() {
  return page("Kayıt bulunamadı", `<h1>Kayıt bulunamadı</h1><div class="kart"><p>Bu bağlantıya ait cihaz kaydı bulunamadı ya da kaldırıldı. Bilgi için mağazayı arayın.</p></div>`, 404);
}

/** r: tamir kaydının JSON'u (uygulamadaki Repair) */
export function statusHtml(shop, r) {
  const st = Number.isInteger(r.st) ? r.st : 0;
  const ad = String(r.name || "").trim().split(/\s+/)[0] || "";
  const steps = [["Teslim alındı", tarih(r.date)], ["Tamir ediliyor", ""], ["Hazır", ""], ["Teslim edildi", st === 3 ? tarih(r.doneDate) : ""]];
  // Uygulamadaki durumlar: 0 Bekliyor, 1 Tamirde, 2 Hazır, 3 Teslim edildi, 4 Parça bekliyor, 5 İade
  const at = { 0: 0, 1: 1, 4: 1, 2: 2, 3: 3 }[st] ?? 0;
  const baslik = { 0: "Sırada bekliyor", 1: "Tamir ediliyor", 2: "Cihazınız hazır", 3: "Teslim edildi", 4: "Parça bekleniyor", 5: "İade edildi" }[st] ?? "";
  const aciklama = {
    0: "Cihazınız teslim alındı, sırası gelince incelenecek.",
    1: "Cihazınız üzerinde çalışılıyor.",
    4: "Gerekli parça bekleniyor; parça gelince tamire devam edilecek.",
    2: "Cihazınızı mağazadan teslim alabilirsiniz.",
    3: "Cihazınız teslim edildi. Bizi tercih ettiğiniz için teşekkürler.",
    5: "Cihazınız tamir edilmeden iade edildi.",
  }[st] ?? "";
  const list = st === 5 ? "" : `<ol>${steps.map(([t, d], i) => `<li class="${i < at || (i === at && st === 3) ? "ok" : i === at ? "simdi" : ""}"><i></i><span>${t}${i === 1 && st === 4 ? " (parça bekleniyor)" : ""}${d ? ` <span class="not">· ${d}</span>` : ""}</span></li>`).join("")}</ol>`;
  const price = num(r.price), dep = num(r.deposit), left = Math.max(0, price - dep);
  const changed = Array.isArray(r.changed) ? r.changed.filter((x) => typeof x === "string" && x.trim()) : [];
  const until = st === 3 && r.warranty > 0 ? addMonths(r.doneDate, r.warranty) : "";
  const para = price > 0 ? `<div class="kart"><div class="satir"><span>Tamir ücreti</span><b>${tl(price)}</b></div>${dep > 0 ? `<div class="satir"><span>Ön ödeme</span><b>${tl(dep)}</b></div>` : ""}${st !== 3 && st !== 5 ? `<div class="satir kalan"><span>Teslimde ödenecek</span><b>${tl(left)}</b></div>` : ""}</div>` : "";
  return page(`${r.model || "Cihaz"} – ${shop}`, `<div class="ust">${esc(shop)}</div>
<h1>${ad ? `Merhaba ${esc(ad)}` : "Cihaz durumu"}</h1><div class="not">${esc(r.model || "")}${r.issue ? " · " + esc(String(r.issue).split("\n")[0].slice(0, 120)) : ""}</div>
<div class="kart"><div class="durum">${baslik}</div><div class="not">${aciklama}</div>${list}</div>${para}
${changed.length ? `<div class="kart"><b>Değişen parçalar</b><div class="not">${changed.map(esc).join(", ")}</div></div>` : ""}
${until ? `<div class="kart"><b>Garanti</b><div class="not">${tarih(until)} tarihine kadar (${r.warranty} ay)</div></div>` : ""}
<p class="not" style="text-align:center;margin-top:16px">Bu sayfa her açılışta güncel durumu gösterir.</p>`);
}
