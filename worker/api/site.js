// cihazio.com tanıtım sayfası (ana sayfa) ve ekran görüntüleri
import { IMAGES } from "./site-gorseller.js";

const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));

// Logo: kahverengi zemin, krem telefon, ekranda C (uygulama simgesiyle aynı; kaynak branding/cihazio-logo.svg)
const LOGO = `<svg viewBox="0 0 108 108" aria-hidden="true"><defs><linearGradient id="lz" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#9A6038"/><stop offset="1" stop-color="#5A341C"/></linearGradient></defs><rect width="108" height="108" rx="25" fill="url(#lz)"/><g transform="translate(54 54) scale(0.86) translate(-54 -54)"><rect x="36" y="25" width="36" height="58" rx="9" fill="#FBF6EE"/><path d="M61.07 45.93A10 10 0 1 0 61.07 60.07" fill="none" stroke="#7A4A2A" stroke-width="5.2" stroke-linecap="round"/><circle cx="63.5" cy="53" r="3" fill="#D9935A"/><rect x="49" y="76" width="10" height="2.2" rx="1.1" fill="#C9B79F"/></g></svg>`;

const FEATURES = [
  ["Tamir takibi", "Gelen cihaz, arıza, ücret, ön ödeme ve durum tek ekranda. Bekleyen ve uzun süredir hazır duran cihazlar için uyarı."],
  ["WhatsApp bildirimi", "“Teslim alındı”, “Fiyat teklifi”, “Cihazınız hazır” mesajları tek dokunuşla müşteriye gider; değişen parçalar da yazılır."],
  ["Etiket yazdırma", "Barkodlu tamir ve satış etiketleri ağdaki etiket yazıcısından basılır; etiketi kendiniz tasarlarsınız."],
  ["QR ile cihaz testi", "Müşterinin telefonu QR'ı okutur; dokunmatik, ekran, hoparlör, mikrofon, kamera ve sensörler sırayla test edilir, sonuç kayda gelir."],
  ["Alım-satım", "IMEI'den marka/model, e-Devlet kayıt durumu ve çalıntı, yurt dışı, yenilenmiş gibi durumlarda uyarı. Satanın kimliği kamerayla kendiliğinden çekilir."],
  ["Stok ve kasa", "Parça ve ürün stoğu, tamirde kullanılan parçalar stoktan düşer, barkod okutarak stok sayımı. Gelir, gider ve aylık net kâr özeti."],
  ["Birden çok mağaza", "Mağazalar arası stok transferi, bütün işletmenin toplu özeti, çalışanlara mağaza ve yetki tanımlama."],
  ["Müşteri durum sayfası", "Müşteri WhatsApp'tan gelen bağlantıyla cihazının durumunu, ücretini ve garantisini görür; sizi aramasına gerek kalmaz."],
  ["Fiş ve imza", "Teslim alma ve teslim fişi, telefon alış ve satış belgesi PDF olarak hazırlanır; müşteri ekranda imzalar, WhatsApp'tan gönderilir ya da yazdırılır."],
  ["Cari hesap", "Veresiye müşteriler ve toptancı borçları; ödemeler kasaya işlenir, borçlu müşteriye tek dokunuşla hatırlatma."],
  ["Raporlar ve Excel", "Çalışan başına iş ve kâr, en çok değişen parçalar, geçen aya göre karşılaştırma. Bütün kayıtlar tek Excel dosyasında."],
  ["Bulutta eşitleme", "Kayıtlar bütün telefonlarda aynı; telefon değişse de kaybolmaz. İnternet yokken de çalışır, bağlanınca eşitlenir."],
];

export function sitePage(env) {
  const mail = env.MAIL_FROM || "";
  const shots = [["tamir", "Tamir listesi"], ["alimsatim", "Alım-satım"], ["ozet", "Aylık özet"]]
    .map(([k, t]) => `<figure><img src="/img/${k}.jpg" width="270" height="480" alt="${t} ekranı" loading="lazy"><figcaption>${t}</figcaption></figure>`).join("");
  const feats = FEATURES.map(([t, d]) => `<div class="f"><h3>${t}</h3><p>${d}</p></div>`).join("");
  return new Response(`<!doctype html><html lang="tr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Cihazio – Telefon tamir ve alım-satım uygulaması</title>
<meta name="description" content="Cihazio: telefon tamir ve alım-satım mağazaları için tamir takibi, WhatsApp bildirimi, etiket, QR cihaz testi, IMEI sorgusu, stok ve kasa.">
<meta property="og:title" content="Cihazio"><meta property="og:description" content="Telefon tamir ve alım-satım mağazanızın defteri">
<link rel="icon" href="data:image/svg+xml,${encodeURIComponent(LOGO)}">
<style>
:root{--bg:#F3EBDD;--kart:#FBF6EE;--cizgi:#E2D6C4;--yazi:#2b211b;--soluk:#6b5b50;--ana:#7A4A2A;--ana2:#5E3820;--vurgu:#D9A877}
@media (prefers-color-scheme:dark){:root{--bg:#1d1814;--kart:#29221c;--cizgi:#3d332a;--yazi:#f1e8dc;--soluk:#bfae9c;--ana:#C98A55;--ana2:#7A4A2A}}
*{box-sizing:border-box}body{margin:0;font-family:system-ui,-apple-system,"Segoe UI",Roboto,sans-serif;background:var(--bg);color:var(--yazi);line-height:1.6}
a{color:var(--ana)}.w{max-width:1040px;margin:0 auto;padding:0 18px}
header{display:flex;align-items:center;gap:10px;padding:18px 0}header svg{width:38px;height:38px}header b{font-size:22px;letter-spacing:-.3px}
header nav{margin-left:auto;display:flex;gap:18px;font-size:15px}header nav a{text-decoration:none;color:var(--soluk)}
.hero{display:grid;grid-template-columns:1.1fr .9fr;gap:36px;align-items:center;padding:36px 0 48px}
.hero h1{font-size:clamp(34px,5vw,54px);line-height:1.1;margin:0 0 16px;letter-spacing:-1px}.hero h1 span{color:var(--ana)}
.hero p{font-size:19px;color:var(--soluk);margin:0 0 24px;max-width:34em}
.btns{display:flex;gap:12px;flex-wrap:wrap}.btn{display:inline-block;padding:13px 22px;border-radius:28px;font-weight:700;text-decoration:none;font-size:16px}
.btn.a{background:var(--ana2);color:#FBF6EE}.btn.b{border:1.5px solid var(--cizgi);color:var(--yazi);background:var(--kart)}
.hero .tel{justify-self:center;width:min(300px,80vw);border-radius:34px;border:8px solid #2b211b;box-shadow:0 24px 60px rgba(60,35,15,.28);overflow:hidden;background:#000}
.hero .tel img{display:block;width:100%;height:auto}
h2{font-size:30px;letter-spacing:-.5px;margin:0 0 8px}.alt{color:var(--soluk);margin:0 0 24px}
section{padding:40px 0}.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(230px,1fr));gap:14px}
.f{background:var(--kart);border:1px solid var(--cizgi);border-radius:16px;padding:18px}.f h3{margin:0 0 6px;font-size:17px;color:var(--ana)}.f p{margin:0;font-size:15px;color:var(--soluk)}
.shots{display:flex;gap:22px;overflow-x:auto;padding-bottom:10px;scroll-snap-type:x mandatory}
figure{margin:0;flex:0 0 auto;scroll-snap-align:start;text-align:center}figure img{width:230px;height:auto;border-radius:22px;border:1px solid var(--cizgi);display:block}
figcaption{font-size:14px;color:var(--soluk);margin-top:8px}
.cta{background:var(--ana2);color:#FBF6EE;border-radius:22px;padding:30px;display:flex;gap:20px;align-items:center;justify-content:space-between;flex-wrap:wrap}
.cta h2{color:#FBF6EE}.cta p{margin:0;color:#ecd9c0}.cta .btn{background:#FBF6EE;color:#5E3820}
.takipLink{margin:14px 0 0;font-size:15px;color:var(--soluk)}.takipLink a{color:var(--ana);font-weight:700}
.takip{display:grid;grid-template-columns:1fr 1fr;gap:28px;align-items:center;background:var(--kart);border:1px solid var(--cizgi);border-radius:22px;padding:28px}
.takip p{color:var(--soluk);margin:0}.takip label{display:block;font-weight:700;font-size:14px;margin-bottom:10px}
.takip input{display:block;width:100%;box-sizing:border-box;margin-top:6px;font:inherit;font-size:17px;padding:12px 14px;border-radius:12px;border:1px solid var(--cizgi);background:var(--bg);color:var(--yazi)}
.takip button{width:100%;margin-top:4px;font:inherit;font-weight:700;font-size:16px;padding:13px;border:0;border-radius:26px;background:var(--ana);color:#FBF6EE;cursor:pointer}
@media (max-width:760px){.takip{grid-template-columns:1fr;padding:20px}}
footer{padding:30px 0 40px;color:var(--soluk);font-size:14px;border-top:1px solid var(--cizgi);margin-top:30px}footer .l{display:flex;gap:18px;flex-wrap:wrap;margin-bottom:10px}
@media (max-width:760px){.hero{grid-template-columns:1fr;padding-top:12px}.hero .tel{width:min(260px,72vw)}header nav{display:none}}
</style></head><body>
<div class="w">
<header>${LOGO}<b>Cihazio</b><nav><a href="/panel/"><b>Web paneli</b></a><a href="#takip">Tamir takibi</a><a href="#ozellikler">Özellikler</a><a href="#ekranlar">Ekranlar</a>${mail ? `<a href="mailto:${esc(mail)}">İletişim</a>` : ""}</nav></header>
<div class="hero"><div>
<h1>Telefon tamir ve alım-satım mağazanızın <span>defteri</span></h1>
<p>Tamire gelen cihazlar, müşteri bildirimleri, etiketler, cihaz testi, IMEI sorgusu, alım-satım, stok ve kasa. Hepsi telefonunuzda, bütün çalışanlarınızda aynı.</p>
<div class="btns"><a class="btn a" href="/panel/">Web panelini aç</a><span class="btn b">Yakında Google Play'de</span><a class="btn b" href="#ozellikler">Neler yapabilir?</a></div>
<p class="takipLink">Hesabınızla bilgisayardan da girin: tamir, alım-satım, stok, kasa ve cari hesap tarayıcıda.</p>
<p class="takipLink">Cihazınız tamirde mi? <a href="#takip">Durumunu sorgulayın →</a></p>
</div><div class="tel"><img src="/img/tamir.jpg" width="540" height="960" alt="Cihazio tamir listesi ekranı"></div></div>
<section id="takip"><div class="takip"><div><h2>Tamir takibi</h2><p>Cihazınızı Cihazio kullanan bir mağazaya bıraktıysanız; fişteki ya da WhatsApp mesajındaki <b>kayıt numarası</b> ve telefon numaranızla tamirin ne durumda olduğunu görün.</p></div>
<form method="post" action="/takip"><label>Kayıt no<input name="no" placeholder="Örn. K3F9A2" autocomplete="off" autocapitalize="characters" required maxlength="12"></label>
<label>Telefon numaranız<input name="tel" placeholder="05xx xxx xx xx" inputmode="tel" autocomplete="tel" required maxlength="20"></label><button type="submit">Sorgula</button></form></div></section>
<section id="ozellikler"><h2>Mağazanın bütün işi tek uygulamada</h2><p class="alt">Kâğıt defter, not uygulaması ve hesap tablosu yerine.</p><div class="grid">${feats}</div></section>
<section id="ekranlar"><h2>Ekranlar</h2><p class="alt">Açık ve koyu tema, büyük yazılar, tek elle kullanım.</p><div class="shots">${shots}</div></section>
<section><div class="cta"><div><h2>Mağazanıza uygun mu?</h2><p>Kurulum, deneme ve sorularınız için bize yazın.</p></div>${mail ? `<a class="btn" href="mailto:${esc(mail)}?subject=Cihazio">Bize yazın</a>` : ""}</div></section>
<footer><div class="l"><a href="/gizlilik">Gizlilik politikası</a><a href="/hesap-sil">Hesap silme</a>${mail ? `<a href="mailto:${esc(mail)}">${esc(mail)}</a>` : ""}</div>
<div>Cihazio; T.C. devleti, e-Devlet Kapısı ya da herhangi bir kamu kurumuyla bağlantılı değildir. IMEI kayıt durumu e-Devlet'in herkese açık sorgusundan alınır.</div>
<div>© ${new Date().getFullYear()} Cihazio</div></footer>
</div></body></html>`, { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "public, max-age=300" } });
}

export function siteImage(name) {
  const b64 = IMAGES[name];
  if (!b64) return null;
  const bin = atob(b64), buf = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) buf[i] = bin.charCodeAt(i);
  return new Response(buf, { headers: { "Content-Type": "image/jpeg", "Cache-Control": "public, max-age=86400" } });
}
