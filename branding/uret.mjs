// Cihazio marka görsellerini cihazio-logo.svg'den üretir: Play Store simgesi (512), öne çıkan grafik (1024x500), iPhone simgesi (1024).
// Kullanım: node branding/uret.mjs   (depo kökünden; Playwright gerekir)
import { chromium } from '/opt/node-tools/node_modules/playwright/index.mjs';
import { readFileSync } from 'node:fs';
const dir = new URL('.', import.meta.url).pathname;
const svg = readFileSync(dir + 'cihazio-logo.svg', 'utf8');
const inline = (w, extra = '') => svg.replace('width="512" height="512"', `width="${w}" height="${w}" ${extra}`);
const b = await chromium.launch();
async function shot(html, w, h, out) {
  const p = await b.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: 1 });
  await p.setContent(`<!doctype html><html><head><meta charset="utf-8"><style>html,body{margin:0}</style></head><body>${html}</body></html>`);
  await p.screenshot({ path: dir + '../' + out, omitBackground: false }); await p.close();
}
await shot(inline(512, 'style="display:block"'), 512, 512, 'play-store/simge-512.png');
// iPhone simgesi: 1024 kare, köşesiz ve saydamsız (köşeleri iPhone kendisi yuvarlar)
await shot(inline(1024, 'style="display:block"'), 1024, 1024, 'ios/iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/simge-1024.png');
await shot(`<div style="width:1024px;height:500px;background:linear-gradient(135deg,#8E5832,#5A341C);display:flex;align-items:center;gap:56px;padding:0 80px;box-sizing:border-box;font-family:Inter,system-ui,sans-serif">
  <div style="border-radius:58px;overflow:hidden;box-shadow:0 22px 50px rgba(30,15,5,.45);flex:0 0 auto">${inline(240, 'style="display:block"')}</div>
  <div style="color:#FBF6EE"><div style="font-size:84px;font-weight:800;letter-spacing:-2px;line-height:1">Cihazio</div>
  <div style="font-size:31px;color:#F1DFC8;margin-top:18px;line-height:1.3">Telefon tamir ve alım-satım<br>mağazanızın defteri</div>
  <div style="font-size:23px;color:#E2BF97;margin-top:26px">Tamir · Alım-satım · Stok · Kasa · Cari hesap</div></div></div>`, 1024, 500, 'play-store/tanitim-1024x500.png');
await b.close(); console.log('ok');
