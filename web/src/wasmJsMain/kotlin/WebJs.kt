// Tarayıcıya köprüler (JavaScript). Dosyalar index.html'in açılışta IndexedDB'den yüklediği globalThis.cihazioFs
// haritasında durur (değer: her karakteri bir bayt olan metin); yazılanlar arka planda yine IndexedDB'ye kaydedilir.
@file:Suppress("unused")
package com.cepatolyesi.app

// ---- Dosyalar ----
fun jsFsGet(p: String): String? = js("{ const v = globalThis.cihazioFs.get(p); return v === undefined ? null : v; }")
fun jsFsPut(p: String, v: String) { js("{ globalThis.cihazioFs.set(p, v); globalThis.cihazioKaydet(p, v); }") }
fun jsFsDel(p: String) { js("{ globalThis.cihazioFs.delete(p); globalThis.cihazioKaydet(p, null); }") }
fun jsFsKeys(): String = js("Array.from(globalThis.cihazioFs.keys()).join('\\n')")

// ---- HTTP (eşzamanlı: uygulama kodu Android'deki gibi bekleyerek çağırır) ----
/** Sonuç: "durum\n" + gövde; bağlantı yoksa "0\n" + hata */
fun jsHttp(method: String, url: String, headers: String, body: String?): String = js("""{
  try {
    const x = new XMLHttpRequest();
    x.open(method, url, false);
    for (const line of headers.split('\n')) { const i = line.indexOf(':'); if (i > 0) x.setRequestHeader(line.slice(0, i), line.slice(i + 1)); }
    x.send(body);
    return x.status + '\n' + x.responseText;
  } catch (e) { return '0\n' + e; }
}""")

// ---- Genel ----
fun jsOpen(url: String) { js("window.open(url, '_blank', 'noopener')") }
fun jsUserAgent(): String = js("navigator.userAgent")
fun jsRandomByte(): Int = js("crypto.getRandomValues(new Uint8Array(1))[0]")
fun jsClipboardText(): String? = js("globalThis.cihazioPano ?? null")
fun jsNowMs(): Double = js("Date.now()")
fun jsProperty(k: String): String? = js("{ const o = globalThis.cihazioOzellik; return o && typeof o[k] === 'string' ? o[k] : null; }")

// ---- Dosya indirme / yazdırma ----
/** Bayt metnini dosya olarak indirir */
fun jsDownload(name: String, mime: String, data: String) { js("""{
  const b = new Uint8Array(data.length); for (let i = 0; i < data.length; i++) b[i] = data.charCodeAt(i);
  const u = URL.createObjectURL(new Blob([b], { type: mime }));
  const a = document.createElement('a'); a.href = u; a.download = name; document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(u), 60000);
}""") }
/** PDF'i yeni sekmede açar (tarayıcının yazdırma düğmesiyle yazdırılır); açılamazsa indirir */
fun jsOpenPdf(name: String, data: String) { js("""{
  const b = new Uint8Array(data.length); for (let i = 0; i < data.length; i++) b[i] = data.charCodeAt(i);
  const u = URL.createObjectURL(new Blob([b], { type: 'application/pdf' }));
  const w = window.open(u, '_blank');
  if (!w) { const a = document.createElement('a'); a.href = u; a.download = name; document.body.appendChild(a); a.click(); a.remove(); }
}""") }

/** Dosya seçme penceresi; seçilen her dosya için cb(ad, bayt metni), sonunda cb(null, null) */
fun jsPickFiles(accept: String, multiple: Boolean, capture: Boolean, cb: (String?, String?) -> Unit) { js("""{
  const i = document.createElement('input'); i.type = 'file'; i.accept = accept; i.multiple = multiple;
  if (capture) i.setAttribute('capture', 'environment');
  i.style.display = 'none'; document.body.appendChild(i);
  let done = false;
  const finish = () => { if (!done) { done = true; cb(null, null); i.remove(); } };
  i.onchange = async () => {
    for (const f of Array.from(i.files || [])) {
      const b = new Uint8Array(await f.arrayBuffer()); let s = '';
      for (let k = 0; k < b.length; k += 8192) s += String.fromCharCode.apply(null, b.subarray(k, k + 8192));
      cb(f.name, s);
    }
    finish();
  };
  i.addEventListener('cancel', finish);
  i.click();
}""") }

/** Fotoğrafı küçültüp JPEG yapar (en uzun kenar max); cb(bayt metni ya da null) */
fun jsShrinkImage(data: String, max: Int, cb: (String?) -> Unit) { js("""{
  const b = new Uint8Array(data.length); for (let i = 0; i < data.length; i++) b[i] = data.charCodeAt(i);
  createImageBitmap(new Blob([b])).then(img => {
    const k = Math.min(1, max / Math.max(img.width, img.height));
    const c = document.createElement('canvas'); c.width = Math.round(img.width * k); c.height = Math.round(img.height * k);
    c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
    c.toBlob(async bl => {
      if (!bl) { cb(null); return; }
      const o = new Uint8Array(await bl.arrayBuffer()); let s = '';
      for (let k2 = 0; k2 < o.length; k2 += 8192) s += String.fromCharCode.apply(null, o.subarray(k2, k2 + 8192));
      cb(s);
    }, 'image/jpeg', 0.85);
  }).catch(() => cb(null));
}""") }

/** Bayt dizisi ↔ her karakteri bir bayt olan metin (JavaScript'e geçirmek için) */
fun ByteArray.toLatin1(): String { val sb = StringBuilder(size); for (b in this) sb.append((b.toInt() and 0xFF).toChar()); return sb.toString() }
fun String.fromLatin1(): ByteArray = ByteArray(length) { this[it].code.toByte() }

// ---- Kamerayla barkod (tarayıcının BarcodeDetector'ı; Chrome/Edge/Android'de var, Safari/Firefox'ta yok) ----
fun jsHasBarcode(): Boolean = js("('BarcodeDetector' in globalThis)")
/** Tam ekran kamera katmanı açar; okunan barkodlar cb("kod1\nkod2"), kapanınca cb(null). doneLabel boş değilse "Bitti" düğmesi */
fun jsScanOpen(hint: String, doneLabel: String, cb: (String?) -> Unit) { js("globalThis.cihazioTara.open(hint, doneLabel, cb)") }
fun jsScanHint(text: String) { js("globalThis.cihazioTara.hint(text)") }
fun jsScanStatus(text: String) { js("globalThis.cihazioTara.status(text)") }
fun jsScanClose() { js("globalThis.cihazioTara.close()") }
/** Fotoğraftaki barkodlar: cb("kod1\nkod2") ya da okunamazsa cb(null) */
fun jsScanImage(data: String, cb: (String?) -> Unit) { js("globalThis.cihazioTara.image(data, cb)") }

// ---- Rehber (yalnızca Android'deki Chrome'da: Contact Picker) ----
fun jsHasContacts(): Boolean = js("('contacts' in navigator && 'ContactsManager' in globalThis)")
fun jsPickContact(cb: (String?, String?) -> Unit) { js("""{
  navigator.contacts.select(['name', 'tel'], { multiple: false })
    .then(l => { const c = l && l[0]; if (c) cb((c.name && c.name[0]) || '', (c.tel && c.tel[0]) || ''); else cb(null, null); })
    .catch(() => cb(null, null));
}""") }
