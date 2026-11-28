// Sunucuyu bilgisayarda çalıştırır (veritabanı bellekte). Android testleri bunu kullanır.
// Kullanım: node --no-warnings worker/api/dev-server.mjs [port]
import http from "node:http";
import worker from "./api-worker.js";
import { fakeD1 } from "./fake-d1.mjs";

// Mailler gönderilmez, bellekte tutulur; testler son kodu /__kod?email=...&purpose=... ile okur (yalnızca bu yerel sunucuda)
const mails = [];
const env = { DB: fakeD1(), sendMail: async (m) => { mails.push(m); } };
const port = Number(process.argv[2] || 8787);
http.createServer(async (req, res) => {
  if (req.url.startsWith("/__kod")) {
    const q = new URL(req.url, "http://x").searchParams;
    const m = [...mails].reverse().find((x) => x.to === q.get("email") && (!q.get("purpose") || x.purpose === q.get("purpose")));
    res.writeHead(m ? 200 : 404, { "Content-Type": "text/plain" }); return res.end(m ? m.code : "");
  }
  if (req.url.startsWith("/__bekleme")) {   // tekrar gönderme beklemesini atla
    env.DB.db.prepare("UPDATE codes SET sent_at = sent_at - 120000").run(); res.writeHead(200); return res.end("ok");
  }
  const chunks = []; for await (const c of req) chunks.push(c);
  const body = chunks.length ? Buffer.concat(chunks) : undefined;
  const r = await worker.fetch(new Request(`http://127.0.0.1:${port}${req.url}`, {
    method: req.method, headers: req.headers, body: ["GET", "HEAD"].includes(req.method) ? undefined : body,
  }), env);
  res.writeHead(r.status, Object.fromEntries(r.headers));
  res.end(Buffer.from(await r.arrayBuffer()));
}).listen(port, "127.0.0.1", () => console.log("hazır " + port));
