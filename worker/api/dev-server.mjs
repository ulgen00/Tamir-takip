// Sunucuyu bilgisayarda çalıştırır (veritabanı bellekte). Android testleri bunu kullanır.
// Kullanım: node --no-warnings worker/api/dev-server.mjs [port]
import http from "node:http";
import worker from "./api-worker.js";
import { fakeD1 } from "./fake-d1.mjs";

// Mailler gönderilmez, bellekte tutulur; testler son kodu /__kod?email=...&purpose=... ile okur (yalnızca bu yerel sunucuda)
const mails = [];
const env = { DB: fakeD1(), sendMail: async (m) => { mails.push(m); } };
const port = Number(process.argv[2] || 8787);
let slow = 0;
http.createServer(async (req, res) => {
  if (req.url.startsWith("/__kod")) {
    const q = new URL(req.url, "http://x").searchParams;
    const m = [...mails].reverse().find((x) => x.to === q.get("email") && (!q.get("purpose") || x.purpose === q.get("purpose")));
    res.writeHead(m ? 200 : 404, { "Content-Type": "text/plain" }); return res.end(m ? m.code : "");
  }
  if (req.url.startsWith("/__bekleme")) {   // tekrar gönderme beklemesini atla
    env.DB.db.prepare("UPDATE codes SET sent_at = sent_at - 120000").run(); res.writeHead(200); return res.end("ok");
  }
  if (req.url.startsWith("/__son-test")) {   // son açılan cihaz testi oturumunun kodu (QR'daki)
    const r = env.DB.db.prepare("SELECT token FROM tests ORDER BY created DESC LIMIT 1").get();
    res.writeHead(r ? 200 : 404, { "Content-Type": "text/plain" }); return res.end(r ? r.token : "");
  }
  if (req.url.startsWith("/__yavas")) {   // yavaş internet taklidi: her cevap bu kadar ms gecikir (0 = kapalı)
    slow = Number(new URL(req.url, "http://x").searchParams.get("ms")) || 0; res.writeHead(200); return res.end("ok");
  }
  if (slow) await new Promise((ok) => setTimeout(ok, slow));
  const chunks = []; for await (const c of req) chunks.push(c);
  const body = chunks.length ? Buffer.concat(chunks) : undefined;
  const r = await worker.fetch(new Request(`http://127.0.0.1:${port}${req.url}`, {
    method: req.method, headers: req.headers, body: ["GET", "HEAD"].includes(req.method) ? undefined : body,
  }), env);
  res.writeHead(r.status, Object.fromEntries(r.headers));
  res.end(Buffer.from(await r.arrayBuffer()));
}).listen(port, "127.0.0.1", () => console.log("hazır " + port));
