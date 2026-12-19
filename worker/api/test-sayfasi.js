// Cihaz testi sayfası: QR ile test edilen telefonda açılır, testleri yaptırır, sonucu /t/<kod>/sonuc'a gönderir.
// Uygulama kurulmaz; iPhone ve Android tarayıcısında çalışır.

const esc = (s) => String(s ?? "").replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));

export function testPage(token, shop, model) {
  return new Response(`<!doctype html><html lang="tr"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no,viewport-fit=cover">
<meta name="robots" content="noindex"><title>Cihaz testi – ${esc(shop)}</title><style>
:root{--bg:#F3EBDD;--kart:#FBF6EE;--ac:#7A4A2A;--yazi:#2b211b;--sil:#6b5b50;--ok:#2E7D32;--hata:#B3261E;--cizgi:#E2D6C4}
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
html,body{margin:0;height:100%;background:var(--bg);color:var(--yazi);font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;overscroll-behavior:none}
main{max-width:560px;margin:0 auto;padding:18px 16px calc(28px + env(safe-area-inset-bottom))}
h1{color:var(--ac);font-size:24px;margin:6px 0}h2{font-size:20px;margin:4px 0 8px}
.not{color:var(--sil);font-size:15px;line-height:1.45}.kart{background:var(--kart);border:1px solid var(--cizgi);border-radius:16px;padding:16px;margin-top:12px}
button{font:inherit;font-weight:700;border:0;border-radius:24px;padding:13px 18px;margin:6px 6px 0 0;background:var(--ac);color:#fff}
button.ikinci{background:transparent;color:var(--ac);border:1.5px solid var(--ac)}button.kotu{background:var(--hata)}button.iyi{background:var(--ok)}
.adim{color:var(--sil);font-size:14px}.bar{height:6px;background:var(--cizgi);border-radius:3px;margin:8px 0 2px}.bar i{display:block;height:100%;background:var(--ac);border-radius:3px}
.tam{position:fixed;inset:0;z-index:5;touch-action:none}.ust{position:fixed;left:8px;right:8px;top:calc(8px + env(safe-area-inset-top));z-index:6;display:flex;gap:6px;justify-content:center;pointer-events:none}
.ust button{pointer-events:auto;margin:0;padding:9px 14px;font-size:14px;opacity:.92}
video{width:100%;max-height:52vh;border-radius:12px;background:#000;object-fit:cover}
.seviye{height:14px;background:var(--cizgi);border-radius:7px;overflow:hidden}.seviye i{display:block;height:100%;width:0;background:var(--ok)}
.satir{display:flex;align-items:center;justify-content:space-between;gap:8px;padding:10px 0;border-bottom:1px solid var(--cizgi)}.satir:last-child{border:0}
.secim button{padding:8px 12px;font-size:14px;margin:0 0 0 4px}.secim button.sec{outline:3px solid #0003}
.sonuc{font-weight:700}.sonuc.ok{color:var(--ok)}.sonuc.fail{color:var(--hata)}.sonuc.skip{color:var(--sil)}
textarea{width:100%;min-height:70px;border:1px solid var(--cizgi);border-radius:10px;padding:10px;font:inherit;background:#fff}
</style></head><body><main id="app"></main>
<script>
const TOKEN=${JSON.stringify(token)}, SHOP=${JSON.stringify(shop)}, MODEL=${JSON.stringify(model)};
const $=(h)=>{const d=document.createElement('div');d.innerHTML=h;return d};
const app=document.getElementById('app');
const R={};   // sonuçlar: anahtar -> {t, r: ok|fail|skip, n}
const ua=navigator.userAgent, ios=/iPhone|iPad|iPod/.test(ua)||(navigator.platform==='MacIntel'&&navigator.maxTouchPoints>1);
function cihaz(){if(ios){const v=(ua.match(/OS (\\d+)[_.](\\d+)/)||[]);return 'iPhone'+(v[1]?' (iOS '+v[1]+'.'+v[2]+')':'')}
 const m=ua.match(/Android ([\\d.]+);\\s*([^;)]+)/);return m?(m[2].trim()+' (Android '+m[1]+')'):'Bilinmeyen cihaz'}
function kaydet(k,t,r,n){R[k]={t,r,n:n||''}}
let STEPS=[], i=0;
function goster(){const s=STEPS[i];window.scrollTo(0,0);app.innerHTML='';document.querySelectorAll('.tam,.ust').forEach(e=>e.remove());s.run()}
function sonraki(){durdur();i++;goster()}
let akis=null;function durdur(){if(akis){akis.getTracks().forEach(t=>t.stop());akis=null}}
function baslik(t,a){return '<div class="adim">'+(i)+' / '+(STEPS.length-2)+'</div><div class="bar"><i style="width:'+Math.round(100*i/(STEPS.length-2))+'%"></i></div><h2>'+t+'</h2><p class="not">'+a+'</p>'}
function karar(k,t,soru){const d=$('<div class="kart"><p>'+soru+'</p><button class="iyi">Evet, çalışıyor</button><button class="kotu">Hayır</button><button class="ikinci">Atla</button></div>');
 const b=d.querySelectorAll('button');b[0].onclick=()=>{kaydet(k,t,'ok');sonraki()};b[1].onclick=()=>{kaydet(k,t,'fail');sonraki()};b[2].onclick=()=>{kaydet(k,t,'skip');sonraki()};return d}

// ---- Adımlar ----
STEPS.push({run(){app.append($('<h1>Cihaz testi</h1><p class="not"><b>'+esc(SHOP)+'</b>'+(MODEL?' · '+esc(MODEL):'')+'</p><div class="kart"><p>Bu sayfa telefonun ekranını, sesini, kamerasını ve sensörlerini sırayla dener. Her adımda ne yapacağınız yazar; sonunda sonuçlar mağazaya gönderilir.</p><p class="not">Telefonun sessiz modunu kapatın ve sesi açın. Kamera ve mikrofon için izin sorulursa <b>İzin ver</b> deyin. Hiçbir şey kaydedilmez; yalnızca sonuçlar (çalışıyor / çalışmıyor) gönderilir.</p><p class="not">Cihaz: '+esc(cihaz())+'</p><button id="b">Teste başla</button></div>'));document.getElementById('b').onclick=sonraki}});

// Dokunmatik: ekranı kare kare tarama. Hızlı kaydırmada aradaki kareler de sayılır;
// düğme parmağın olmadığı yarıya geçer (altında kalan kareler de boyanabilsin).
STEPS.push({run(){
 app.append($(baslik('Dokunmatik','Parmağınızı ekranda gezdirip bütün kareleri yeşile boyayın. Bitince otomatik geçer. Kenardaki karelere tek tek dokunabilirsiniz.')+'<button id="b">Başla</button> <button class="ikinci" id="a">Atla</button>'));
 document.getElementById('a').onclick=()=>{kaydet('dokunmatik','Dokunmatik','skip');sonraki()};
 document.getElementById('b').onclick=()=>{
  const c=document.createElement('canvas');c.className='tam';document.body.append(c);
  const g=c.getContext('2d'),dolu=new Set(),son={};let W,H,cw,ch,bitti=false,altta=false;
  const cols=6,rows=Math.max(10,Math.round(cols*innerHeight/innerWidth));
  function boyut(){const dpr=devicePixelRatio||1;W=innerWidth;H=innerHeight;cw=W/cols;ch=H/rows;c.width=Math.round(W*dpr);c.height=Math.round(H*dpr);c.style.width=W+'px';c.style.height=H+'px';g.setTransform(dpr,0,0,dpr,0,0);ciz()}
  function ciz(){g.fillStyle='#fff';g.fillRect(0,0,W,H);for(let y=0;y<rows;y++)for(let x=0;x<cols;x++){g.fillStyle=dolu.has(y*cols+x)?'#43A047':'#ECEFF1';g.fillRect(x*cw+1,y*ch+1,cw-2,ch-2)}
   if(ust)ust.querySelector('#y').textContent='%'+Math.floor(100*dolu.size/(cols*rows))}
  const ust=$('<div class="ust"><span id="y" style="background:#263238;color:#fff;border-radius:10px;padding:9px 10px;font-weight:700;font-size:14px">%0</span><button class="kotu" id="k">Bazı yerler çalışmıyor</button></div>').firstElementChild;ust.className='ust';document.body.append(ust);
  function yer(){ust.style.top=altta?'auto':'';ust.style.bottom=altta?'calc(8px + env(safe-area-inset-bottom))':''}
  function bitir(r,n){if(bitti)return;bitti=true;removeEventListener('resize',boyut);kaydet('dokunmatik','Dokunmatik',r,n);c.remove();ust.remove();sonraki()}
  ust.querySelector('#k').onclick=()=>{const y=Math.round(100*dolu.size/(cols*rows));if(confirm('Ekranın %'+y+' kadarı boyandı. Dokunmatik testi "sorunlu" olarak bitirilsin mi?'))bitir('fail','Ekranın %'+y+' kadarı dokunmaya cevap verdi')};
  function isaretle(px,py){const x=Math.floor(px/cw),y=Math.floor(py/ch);if(x>=0&&x<cols&&y>=0&&y<rows)dolu.add(y*cols+x)}
  function dok(e){e.preventDefault();
   for(const t of e.changedTouches){const x=t.clientX,y=t.clientY,o=son[t.identifier];
    if(o){const d=Math.hypot(x-o[0],y-o[1]),n=Math.ceil(d/(Math.min(cw,ch)/3));for(let i=1;i<=n;i++)isaretle(o[0]+(x-o[0])*i/n,o[1]+(y-o[1])*i/n)}
    isaretle(x,y);son[t.identifier]=[x,y];
    // Düğme parmağın bulunduğu yarıdaysa öbür yarıya geç
    const a=y<H/2;if(a!==altta){altta=a;yer()}}
   ciz();if(dolu.size===cols*rows)bitir('ok')}
  function kalk(e){for(const t of e.changedTouches)delete son[t.identifier]}
  c.addEventListener('touchstart',dok,{passive:false});c.addEventListener('touchmove',dok,{passive:false});
  c.addEventListener('touchend',kalk);c.addEventListener('touchcancel',kalk);
  addEventListener('resize',boyut);boyut();
 }}});

// Çoklu dokunma
STEPS.push({run(){
 const d=$(baslik('Çoklu dokunma','Aşağıdaki kutuya aynı anda 3 parmağınızla dokunun.')+'<div class="kart" id="z" style="height:220px;display:flex;align-items:center;justify-content:center;font-size:44px;font-weight:800;touch-action:none">0</div><button class="kotu" id="k">Olmuyor</button> <button class="ikinci" id="a">Atla</button>');app.append(d);
 const z=document.getElementById('z');let en=0;
 const f=(e)=>{e.preventDefault();const n=e.touches.length;en=Math.max(en,n);z.textContent=n;if(en>=3){kaydet('coklu','Çoklu dokunma','ok','En çok '+en+' parmak');setTimeout(sonraki,300)}};
 z.addEventListener('touchstart',f,{passive:false});z.addEventListener('touchmove',f,{passive:false});z.addEventListener('touchend',f,{passive:false});
 document.getElementById('k').onclick=()=>{kaydet('coklu','Çoklu dokunma','fail','En çok '+en+' parmak algılandı');sonraki()};
 document.getElementById('a').onclick=()=>{kaydet('coklu','Çoklu dokunma','skip');sonraki()};
}});

// Ekran renkleri
STEPS.push({run(){
 app.append($(baslik('Ekran renkleri','Ekran sırayla tek renk olacak. Her renkte ölü piksel, leke, çizgi ya da gölge var mı bakın; sonraki renk için ekrana dokunun.')+'<button id="b">Başla</button> <button class="ikinci" id="a">Atla</button>'));
 document.getElementById('a').onclick=()=>{kaydet('renk','Ekran (ölü piksel, leke)','skip');sonraki()};
 document.getElementById('b').onclick=()=>{
  const renk=['#FF0000','#00FF00','#0000FF','#FFFFFF','#000000','#808080','linear-gradient(90deg,#000,#fff)','linear-gradient(90deg,#f00,#ff0,#0f0,#0ff,#00f,#f0f)','repeating-conic-gradient(#000 0 25%,#fff 0 50%) 0 0/4px 4px'];let k=0;
  const d=document.createElement('div');d.className='tam';d.style.background=renk[0];document.body.append(d);
  d.onclick=()=>{k++;if(k<renk.length){d.style.background=renk[k]}else{d.remove();app.innerHTML='';app.append($(baslik('Ekran renkleri','')));
   app.append(karar('renk','Ekran (ölü piksel, leke)','Renklerde ölü piksel, leke, çizgi ya da gölge <b>yok</b> muydu?'))}};
 }}});

// Hoparlör
STEPS.push({run(){
 app.append($(baslik('Hoparlör','Düğmeye basınca 2 saniyelik bir ses çalacak. Sessiz mod kapalı, ses açık olmalı.')+'<button id="b">Sesi çal</button>'));
 document.getElementById('b').onclick=()=>{try{const A=new (window.AudioContext||window.webkitAudioContext)();const o=A.createOscillator(),g=A.createGain();o.connect(g);g.connect(A.destination);
  o.frequency.setValueAtTime(440,A.currentTime);o.frequency.linearRampToValueAtTime(1200,A.currentTime+1.8);g.gain.setValueAtTime(.6,A.currentTime);g.gain.linearRampToValueAtTime(0,A.currentTime+2);o.start();o.stop(A.currentTime+2)}catch(e){}
  if(!document.getElementById('kr'))app.append(Object.assign(karar('hoparlor','Hoparlör','Sesi net duydunuz mu? (Cızırtı yoksa "Evet")'),{id:'kr'}))};
}});

// Üst ve alt hoparlör (stereo): sol ve sağ kanal ayrı çalınır
STEPS.push({run(){
 app.append($(baslik('Üst ve alt hoparlör','Telefonu yatay tutun. Sol ve sağ düğmeyle ses ayrı ayrı çalar; çoğu telefonda biri üst (ahize), biri alt hoparlörden gelir.')+'<button id="l">◀ Sol</button> <button id="r">Sağ ▶</button> <button class="ikinci" id="a">Atla</button>'));
 const bas=new Set();
 function cal(pan){try{const A=new (window.AudioContext||window.webkitAudioContext)();const o=A.createOscillator(),g=A.createGain();o.frequency.value=pan<0?520:780;g.gain.setValueAtTime(.6,A.currentTime);g.gain.linearRampToValueAtTime(0,A.currentTime+1.2);
  if(A.createStereoPanner){const p=A.createStereoPanner();p.pan.value=pan;o.connect(g);g.connect(p);p.connect(A.destination)}
  else{const m=A.createChannelMerger(2);o.connect(g);g.connect(m,0,pan<0?0:1);m.connect(A.destination)}
  o.start();o.stop(A.currentTime+1.2)}catch(e){}
  bas.add(pan);if(bas.size===2&&!document.getElementById('kr'))app.append(Object.assign(karar('stereo','Üst/alt hoparlör (stereo)','İki taraftan da ses geldi mi?'),{id:'kr'}))}
 document.getElementById('l').onclick=()=>cal(-1);document.getElementById('r').onclick=()=>cal(1);
 document.getElementById('a').onclick=()=>{kaydet('stereo','Üst/alt hoparlör (stereo)','skip');sonraki()};
}});

// Mikrofon: 3 sn kayıt, seviye ölçümü, geri dinletme
STEPS.push({run(){
 app.append($(baslik('Mikrofon','Düğmeye basıp 3 saniye konuşun; sonra kayıt size dinletilecek.')+'<div class="kart"><div class="seviye"><i id="sv"></i></div><p class="not" id="d">Hazır</p><button id="b">Kaydı başlat</button> <button class="ikinci" id="a">Atla</button></div>'));
 document.getElementById('a').onclick=()=>{kaydet('mikrofon','Mikrofon','skip');sonraki()};
 document.getElementById('b').onclick=async(ev)=>{const d=document.getElementById('d');ev.target.disabled=true;
  try{akis=await navigator.mediaDevices.getUserMedia({audio:true})}catch(e){kaydet('mikrofon','Mikrofon','fail','Mikrofon açılamadı: '+e.name);d.textContent='Mikrofon açılamadı ('+e.name+').';app.append(karar('mikrofon','Mikrofon','Mikrofon izni verilmediyse tekrar deneyebilirsiniz. Devam edilsin mi?'));return}
  const A=new (window.AudioContext||window.webkitAudioContext)(),src=A.createMediaStreamSource(akis),an=A.createAnalyser();an.fftSize=1024;src.connect(an);const buf=new Uint8Array(an.fftSize);let tepe=0;
  let parca=[],rec=null;try{rec=new MediaRecorder(akis);rec.ondataavailable=e=>parca.push(e.data);rec.start()}catch(e){}
  d.textContent='Konuşun…';const bas=Date.now();
  (function olc(){an.getByteTimeDomainData(buf);let m=0;for(const v of buf)m=Math.max(m,Math.abs(v-128));tepe=Math.max(tepe,m);document.getElementById('sv').style.width=Math.min(100,m*1.6)+'%';
   if(Date.now()-bas<3000)requestAnimationFrame(olc);else bitti()})();
  function bitti(){const sessiz=tepe<6;
   let soruldu=false;const sor=()=>{if(soruldu)return;soruldu=true;d.textContent=sessiz?'Neredeyse hiç ses algılanmadı.':'Ses algılandı.';
    app.append(karar('mikrofon','Mikrofon',(parca.length?'Kaydı duydunuz mu, sesiniz net miydi?':'Ses seviyesi çubuğu hareket etti mi?')+(sessiz?' <b>(ses algılanmadı)</b>':'')))};
   if(rec&&rec.state!=='inactive'){rec.onstop=()=>{durdur();if(parca.length){const au=new Audio(URL.createObjectURL(new Blob(parca)));au.play().catch(()=>{});d.textContent='Kayıt çalıyor…';au.onended=sor;setTimeout(sor,3500)}else sor()};rec.stop()}else{durdur();sor()}}
 };
}});

// Kameralar
for(const [k,t,yon] of [['onkamera','Ön kamera','user'],['arkakamera','Arka kamera','environment']])
 STEPS.push({run(){
  app.append($(baslik(t,'Kamera açılınca görüntünün net olduğuna, leke ya da çizgi olmadığına bakın.')+'<div class="kart"><video id="v" playsinline autoplay muted></video><p class="not" id="d"></p></div>'));
  navigator.mediaDevices.getUserMedia({video:{facingMode:{exact:yon}}}).catch(()=>navigator.mediaDevices.getUserMedia({video:{facingMode:yon}})).then(s=>{akis=s;document.getElementById('v').srcObject=s;
   app.append(karar(k,t,'Görüntü net ve temiz mi? (Arka kamerada odaklanmayı da deneyin)'))}).catch(e=>{document.getElementById('d').textContent='Kamera açılamadı ('+e.name+').';
   kaydet(k,t,'fail','Kamera açılamadı: '+e.name);app.append(karar(k,t,'Kamera izni verilmediyse sayfayı yenileyip izin verebilirsiniz. Kamera çalışıyor mu?'))});
 }});

// Diğer kameralar (geniş açı, telefoto, makro): izin verildikten sonra bütün kameralar listelenir
STEPS.push({run(){
 if(!navigator.mediaDevices||!navigator.mediaDevices.enumerateDevices){sonraki();return}
 navigator.mediaDevices.enumerateDevices().then(l=>{const k=l.filter(d=>d.kind==='videoinput');
  if(k.length<3||!k[0].label){sonraki();return}
  app.append($(baslik('Diğer kameralar',k.length+' kamera bulundu. Her birine dokunup görüntüye bakın (geniş açı, telefoto, makro).')+'<div class="kart"><video id="v" playsinline autoplay muted></video><div id="ks"></div><p class="not" id="d"></p></div>'));
  const ks=document.getElementById('ks'),v=document.getElementById('v'),bak=new Set();
  k.forEach((c,n)=>{const b=document.createElement('button');b.className='ikinci';b.textContent=c.label||('Kamera '+(n+1));
   b.onclick=()=>{durdur();navigator.mediaDevices.getUserMedia({video:{deviceId:{exact:c.deviceId}}}).then(s=>{akis=s;v.srcObject=s;bak.add(n);b.className='';document.getElementById('d').textContent=bak.size+' / '+k.length+' kamera açıldı'})
    .catch(e=>{document.getElementById('d').textContent=(c.label||'Kamera')+' açılamadı ('+e.name+')'})};ks.append(b)});
  app.append(karar('kameralar','Diğer kameralar','Açtığınız bütün kameralarda görüntü net ve temiz miydi?'));
 }).catch(()=>sonraki());
}});

// El feneri: Android tarayıcısı arka flaşı yakabiliyor; iPhone'da yakamıyor (elle kontrole kalır)
STEPS.push({run(){
 app.append($(baslik('El feneri (flaş)','Düğmeye basınca arka flaş yanmalı.')+'<div class="kart"><p class="not" id="d"></p><button id="b">Feneri yak</button> <button class="ikinci" id="a">Atla</button></div>'));
 document.getElementById('a').onclick=()=>{kaydet('fener','El feneri','skip');sonraki()};
 document.getElementById('b').onclick=async(ev)=>{const d=document.getElementById('d');ev.target.disabled=true;
  try{akis=await navigator.mediaDevices.getUserMedia({video:{facingMode:{exact:'environment'}}}).catch(()=>navigator.mediaDevices.getUserMedia({video:{facingMode:'environment'}}));
   const tr=akis.getVideoTracks()[0],c=tr.getCapabilities?tr.getCapabilities():{};
   if(!c.torch)throw new Error('yok');
   await tr.applyConstraints({advanced:[{torch:true}]});d.textContent='Fener açıldı.';
   app.append(karar('fener','El feneri','Arka flaş yandı mı?'));
  }catch(e){durdur();kaydet('fener','El feneri','skip','Tarayıcı feneri yakamadı; elle kontrolde işaretleyin');
   d.textContent='Bu telefonda tarayıcı feneri yakamıyor. Feneri Denetim Merkezi / bildirim panelinden açıp sonda elle işaretleyin.';
   const b=document.createElement('button');b.textContent='Devam';b.onclick=sonraki;app.append(b)}
 };
}});

// Hareket sensörleri
STEPS.push({run(){
 app.append($(baslik('Hareket sensörleri','Düğmeye basın ve telefonu birkaç saniye sallayıp çevirin.')+'<div class="kart"><p class="not" id="d">Bekleniyor</p><button id="b">Başla</button> <button class="kotu" id="k">Olmuyor</button> <button class="ikinci" id="a">Atla</button></div>'));
 document.getElementById('a').onclick=()=>{kaydet('sensor','Hareket sensörleri','skip');sonraki()};
 document.getElementById('k').onclick=()=>{kaydet('sensor','Hareket sensörleri','fail','Hareket algılanmadı');sonraki()};
 document.getElementById('b').onclick=async()=>{const d=document.getElementById('d');
  try{if(typeof DeviceMotionEvent!=='undefined'&&DeviceMotionEvent.requestPermission){const r=await DeviceMotionEvent.requestPermission();if(r!=='granted'){d.textContent='İzin verilmedi.';return}}}catch(e){}
  let ivme=0,don=0,bitti=false;const f=(e)=>{const a=e.accelerationIncludingGravity||{},r=e.rotationRate||{};ivme=Math.max(ivme,Math.abs(a.x||0)+Math.abs(a.y||0)+Math.abs(a.z||0));don=Math.max(don,Math.abs(r.alpha||0)+Math.abs(r.beta||0)+Math.abs(r.gamma||0));
   d.textContent='İvme: '+ivme.toFixed(0)+' · Dönüş: '+don.toFixed(0);if(!bitti&&ivme>15&&don>60){bitti=true;removeEventListener('devicemotion',f);kaydet('sensor','Hareket sensörleri','ok');setTimeout(sonraki,400)}};
  addEventListener('devicemotion',f);d.textContent='Telefonu sallayın…';
 };
}});

// Pusula (manyetik sensör)
STEPS.push({run(){
 app.append($(baslik('Pusula','Düğmeye basın, telefonu düz tutup kendi çevrenizde yavaşça bir tur dönün.')+'<div class="kart"><p style="font-size:40px;font-weight:800;margin:6px 0" id="y">–</p><p class="not" id="d">Bekleniyor</p><button id="b">Başla</button> <button class="kotu" id="k">Olmuyor</button> <button class="ikinci" id="a">Atla</button></div>'));
 let f=null;const kapat=()=>{if(f){removeEventListener('deviceorientationabsolute',f);removeEventListener('deviceorientation',f);f=null}};
 document.getElementById('a').onclick=()=>{kapat();kaydet('pusula','Pusula','skip');sonraki()};
 document.getElementById('k').onclick=()=>{kapat();kaydet('pusula','Pusula','fail','Yön değişimi algılanmadı');sonraki()};
 document.getElementById('b').onclick=async(ev)=>{ev.target.disabled=true;const d=document.getElementById('d');
  try{if(typeof DeviceOrientationEvent!=='undefined'&&DeviceOrientationEvent.requestPermission){const r=await DeviceOrientationEvent.requestPermission();if(r!=='granted'){d.textContent='İzin verilmedi.';return}}}catch(e){}
  const dilim=new Set();let geldi=false,bitti=false;
  f=(e)=>{let h=e.webkitCompassHeading;if(h==null&&e.absolute&&e.alpha!=null)h=360-e.alpha;if(h==null)return;geldi=true;
   document.getElementById('y').textContent=Math.round(h)+'°';dilim.add(Math.floor(h/30)%12);d.textContent='Taranan yön: '+dilim.size+' / 12';
   if(!bitti&&dilim.size>=9){bitti=true;kapat();kaydet('pusula','Pusula','ok');setTimeout(sonraki,400)}};
  addEventListener('deviceorientationabsolute',f);addEventListener('deviceorientation',f);
  setTimeout(()=>{if(!geldi)d.textContent='Pusula verisi gelmedi. Telefonda pusula yoksa ya da tarayıcı vermiyorsa Atla düğmesine basın.'},5000);
 };
}});

// Konum (GPS): yalnızca doğruluk kaydedilir, konum gönderilmez
STEPS.push({run(){
 app.append($(baslik('Konum (GPS)','Konum izni istenecek. Konumunuz kaydedilmez ve gönderilmez; yalnızca bulunup bulunmadığı ve doğruluğu not edilir. Açık havada daha iyi sonuç verir.')+'<div class="kart"><p class="not" id="d"></p><button id="b">Konumu bul</button> <button class="ikinci" id="a">Atla</button></div>'));
 document.getElementById('a').onclick=()=>{kaydet('konum','Konum (GPS)','skip');sonraki()};
 document.getElementById('b').onclick=(ev)=>{const d=document.getElementById('d');ev.target.disabled=true;d.textContent='Konum aranıyor (en fazla 30 saniye)…';
  if(!navigator.geolocation){kaydet('konum','Konum (GPS)','skip','Tarayıcı konum vermiyor');sonraki();return}
  navigator.geolocation.getCurrentPosition(p=>{const m=Math.round(p.coords.accuracy);kaydet('konum','Konum (GPS)','ok','Doğruluk ±'+m+' m'+(m>500?' (zayıf; kapalı alanda olabilir)':''));d.textContent='Konum bulundu (±'+m+' m).';setTimeout(sonraki,900)},
   e=>{if(e.code===1){kaydet('konum','Konum (GPS)','skip','Konum izni verilmedi');d.textContent='Konum izni verilmedi.'}else{kaydet('konum','Konum (GPS)','fail',e.code===3?'Konum bulunamadı (zaman aşımı)':'Konum alınamadı');d.textContent='Konum bulunamadı.'}
    const b=document.createElement('button');b.textContent='Devam';b.onclick=sonraki;app.append(b)},
   {enableHighAccuracy:true,timeout:30000,maximumAge:0});
 };
}});

// NFC (yalnızca Android Chrome'da tarayıcıdan denenebilir)
STEPS.push({run(){
 if(!('NDEFReader' in window)){sonraki();return}
 app.append($(baslik('NFC','Düğmeye basın, sonra bir NFC kartını (banka kartı, toplu taşıma kartı) telefonun arkasına yaklaştırın. NFC ayarlardan açık olmalı.')+'<div class="kart"><p class="not" id="d"></p><button id="b">Kartı okut</button> <button class="kotu" id="k">Okumuyor</button> <button class="ikinci" id="a">Atla</button></div>'));
 let iptal=null;const bitir=(r,n)=>{try{iptal&&iptal.abort()}catch(e){}kaydet('nfc','NFC',r,n);sonraki()};
 document.getElementById('a').onclick=()=>bitir('skip');document.getElementById('k').onclick=()=>bitir('fail','Kart algılanmadı');
 document.getElementById('b').onclick=async(ev)=>{const d=document.getElementById('d');ev.target.disabled=true;
  try{iptal=new AbortController();const r=new NDEFReader();await r.scan({signal:iptal.signal});d.textContent='Kartı yaklaştırın…';
   let tamam=false;const ok=(n)=>{if(tamam)return;tamam=true;d.textContent='Kart algılandı ✓';setTimeout(()=>bitir('ok',n),500)};
   r.onreading=()=>ok('Kart okundu');r.onreadingerror=()=>ok('Kart algılandı');
  }catch(e){d.textContent='NFC başlatılamadı ('+e.name+'). NFC kapalı olabilir.';ev.target.disabled=false}
 };
}});

// Bağlantı ve ekran: kendiliğinden ölçülür
STEPS.push({run(){
 app.append($(baslik('Bağlantı ve ekran','Birkaç saniye içinde kendiliğinden ölçülür.')+'<div class="kart" id="l"><p class="not">Ölçülüyor…</p></div>'));
 const l=document.getElementById('l'),sat=[];
 const yaz=()=>{l.innerHTML=sat.map(x=>'<div class="satir"><span>'+x[0]+'</span><span class="sonuc '+x[2]+'">'+x[1]+'</span></div>').join('')};
 (async()=>{
  // Ekran yenileme hızı
  const hz=await new Promise(r=>{let n=0,b=0;const f=(t)=>{if(!b)b=t;n++;if(t-b<1000)requestAnimationFrame(f);else r(Math.round(n*1000/(t-b)))};requestAnimationFrame(f)});
  const yuvar=[60,90,120,144].reduce((a,c)=>Math.abs(c-hz)<Math.abs(a-hz)?c:a,60);
  const dpr=devicePixelRatio||1,cozum=Math.round(screen.width*dpr)+'×'+Math.round(screen.height*dpr);
  kaydet('yenileme','Ekran yenileme hızı','ok','~'+yuvar+' Hz · '+cozum+' piksel');sat.push(['Ekran','~'+yuvar+' Hz · '+cozum,'ok']);yaz();
  const don=[];if(navigator.hardwareConcurrency)don.push(navigator.hardwareConcurrency+' çekirdek');if(navigator.deviceMemory)don.push('≥'+navigator.deviceMemory+' GB RAM');
  if(don.length){kaydet('donanim','Donanım bilgisi','ok',don.join(' · '));sat.push(['Donanım',don.join(' · '),'ok']);yaz()}
  // İnternet
  const c=navigator.connection||{};
  try{const t0=performance.now();const r=await fetch(location.href,{cache:'no-store'});await r.text();const ms=Math.round(performance.now()-t0);
   const tur=c.type==='wifi'?'Wi-Fi':c.type==='cellular'?'mobil veri':(c.effectiveType||'');
   kaydet('internet','İnternet bağlantısı','ok','Yanıt '+ms+' ms'+(tur?' · '+tur:''));sat.push(['İnternet',ms+' ms'+(tur?' · '+tur:''),'ok'])
  }catch(e){kaydet('internet','İnternet bağlantısı','fail','Sunucuya ulaşılamadı');sat.push(['İnternet','ulaşılamadı','fail'])}
  if(c.type==='wifi'){kaydet('wifi','Wi-Fi','ok','Wi-Fi ile bağlı');sat.push(['Wi-Fi','bağlı','ok'])}
  yaz();
  // Bluetooth (Android Chrome): donanım var ve açıksa
  try{if(navigator.bluetooth&&navigator.bluetooth.getAvailability&&await navigator.bluetooth.getAvailability()){kaydet('bluetooth','Bluetooth','ok','Bluetooth açık');sat.push(['Bluetooth','açık','ok']);yaz()}}catch(e){}
  const b=document.createElement('button');b.textContent='Devam';b.onclick=sonraki;app.append(b);
 })();
}});

// Titreşim (yalnızca destekleyen tarayıcı)
STEPS.push({run(){
 if(!navigator.vibrate){kaydet('titresim','Titreşim','skip','Bu tarayıcıda denenemiyor; elle kontrolde işaretleyin');sonraki();return}
 app.append($(baslik('Titreşim','Düğmeye basınca telefon titreşecek.')+'<button id="b">Titret</button>'));
 document.getElementById('b').onclick=()=>{navigator.vibrate([400,150,400]);if(!document.getElementById('kr'))app.append(Object.assign(karar('titresim','Titreşim','Titreşimi hissettiniz mi?'),{id:'kr'}))};
}});

// Pil ve şarj girişi (yalnızca destekleyen tarayıcı)
STEPS.push({run(){
 if(!navigator.getBattery){kaydet('sarj','Şarj girişi','skip','Bu tarayıcıda denenemiyor; elle kontrolde işaretleyin');sonraki();return}
 navigator.getBattery().then(b=>{
  app.append($(baslik('Pil ve şarj girişi','Pil: %'+Math.round(b.level*100)+(b.charging?' · şarj oluyor':'')+'. Şarj kablosunu takın ya da çıkarın; değişiklik algılanınca geçer.')+'<div class="kart"><p class="not" id="d">Bekleniyor…</p><button class="kotu" id="k">Şarj olmuyor</button> <button class="ikinci" id="a">Atla</button></div>'));
  const not=()=>'Pil %'+Math.round(b.level*100);
  b.onchargingchange=()=>{document.getElementById('d').textContent=b.charging?'Şarj algılandı ✓':'Kablo çıkarıldı ✓';kaydet('sarj','Şarj girişi','ok',not());b.onchargingchange=null;setTimeout(sonraki,600)};
  document.getElementById('k').onclick=()=>{b.onchargingchange=null;kaydet('sarj','Şarj girişi','fail',not());sonraki()};
  document.getElementById('a').onclick=()=>{b.onchargingchange=null;kaydet('sarj','Şarj girişi','skip',not());sonraki()};
 }).catch(()=>{kaydet('sarj','Şarj girişi','skip');sonraki()});
}});

// Elle kontrol edilenler
STEPS.push({run(){
 const tum=[['tuslar','Ses tuşları'],['guc','Güç tuşu'],['sessiz',ios?'Sessiz mod düğmesi / Eylem tuşu':'Bildirim / sessiz tuşu'],['biyometrik',ios?'Face ID / Touch ID':'Parmak izi / yüz tanıma'],['yakinlik','Yakınlık sensörü (aramada ekran kararıyor)'],['isik','Otomatik parlaklık (ışık sensörü)'],['ahize','Ahize (arama sesi)'],['arama','Arama yapma ve alma'],['fener','El feneri'],['sebeke','Şebeke / SIM'],['wifi','Wi-Fi'],['bluetooth','Bluetooth'],['nfc',ios?'NFC / Apple Pay':'NFC'],['kablosuz','Kablosuz şarj'],['kulaklik','Kulaklık (kablolu / Bluetooth)'],['titresim','Titreşim'],['sarj','Şarj girişi']];
 // Sayfada denenip geçen ya da kalan maddeler tekrar sorulmaz; atlananlar ve denenemeyenler sorulur
 const ancakAtlandiysa=['titresim','sarj'];   // bunlar sayfada denenemediyse sorulur
 const liste=tum.filter(([k])=>!(R[k]&&R[k].r!=='skip')&&(!ancakAtlandiysa.includes(k)||R[k]));
 const d=$(baslik('Elle kontrol','Bunları tarayıcı deneyemiyor; telefonda kontrol edip işaretleyin. Bakmadıklarınızı boş bırakın.')+'<div class="kart" id="l"></div><div class="kart"><p class="not">Not (isteğe bağlı)</p><textarea id="n" maxlength="500" placeholder="Örn. arka cam çatlak"></textarea></div><button id="g">Sonuçları gönder</button>');app.append(d);
 const l=document.getElementById('l');
 for(const [k,t] of liste){const s=$('<div class="satir"><span>'+t+'</span><span class="secim"><button class="iyi">Geçti</button><button class="kotu">Kaldı</button></span></div>').firstElementChild;
  const [ok,no]=s.querySelectorAll('button');ok.onclick=()=>{kaydet(k,t,'ok');ok.classList.add('sec');no.classList.remove('sec')};no.onclick=()=>{kaydet(k,t,'fail');no.classList.add('sec');ok.classList.remove('sec')};
  if(R[k])delete R[k];l.append(s)}
 document.getElementById('g').onclick=gonder;
}});

// Gönder
async function gonder(){
 const not=(document.getElementById('n')||{}).value||'';const g=document.getElementById('g');g.disabled=true;g.textContent='Gönderiliyor…';
 const items=Object.entries(R).map(([k,v])=>({k,t:v.t,r:v.r,n:v.n}));
 try{const r=await fetch('/t/'+TOKEN+'/sonuc',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({items,note:not,device:cihaz(),ua})});
  const j=await r.json();if(!r.ok)throw new Error(j.error||'Gönderilemedi');
  const ok=items.filter(x=>x.r==='ok').length,no=items.filter(x=>x.r==='fail');
  app.innerHTML='';app.append($('<h1>Test tamamlandı ✓</h1><div class="kart"><p><b>'+ok+'</b> madde geçti'+(no.length?', <b style="color:var(--hata)">'+no.length+'</b> madde kaldı':'')+'.</p>'+(no.length?'<p class="not">Kalanlar: '+no.map(x=>esc(x.t)).join(', ')+'</p>':'')+'<p class="not">Sonuçlar '+esc(SHOP)+' mağazasına gönderildi. Bu sayfayı kapatabilirsiniz.</p></div>'));
 }catch(e){g.disabled=false;g.textContent='Tekrar gönder';alert('Gönderilemedi: '+e.message+'. İnternet bağlantısını kontrol edip tekrar deneyin.')}
}
function esc(s){return String(s??'').replace(/[&<>"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]))}
STEPS.push({run(){}});
goster();
</script></body></html>`, { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store", "Referrer-Policy": "no-referrer", "X-Robots-Tag": "noindex" } });
}

/** Süresi dolmuş ya da olmayan bağlantı */
export function testGone() {
  return new Response(`<!doctype html><html lang="tr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Cihaz testi</title>
<style>body{font-family:system-ui,-apple-system,sans-serif;background:#F3EBDD;color:#2b211b;margin:0;padding:24px}h1{color:#7A4A2A}</style></head>
<body><h1>Bu test bağlantısının süresi doldu</h1><p>Mağazadan yeni bir QR kod isteyin.</p></body></html>`, { status: 404, headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" } });
}
