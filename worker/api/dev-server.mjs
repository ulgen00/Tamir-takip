// Sunucuyu bilgisayarda çalıştırır (veritabanı bellekte). Android testleri bunu kullanır.
// Kullanım: node --no-warnings worker/api/dev-server.mjs [port]
import http from "node:http";
import worker from "./api-worker.js";
import { fakeD1 } from "./fake-d1.mjs";

const env = { DB: fakeD1() };
const port = Number(process.argv[2] || 8787);
http.createServer(async (req, res) => {
  const chunks = []; for await (const c of req) chunks.push(c);
  const body = chunks.length ? Buffer.concat(chunks) : undefined;
  const r = await worker.fetch(new Request(`http://127.0.0.1:${port}${req.url}`, {
    method: req.method, headers: req.headers, body: ["GET", "HEAD"].includes(req.method) ? undefined : body,
  }), env);
  res.writeHead(r.status, Object.fromEntries(r.headers));
  res.end(Buffer.from(await r.arrayBuffer()));
}).listen(port, "127.0.0.1", () => console.log("hazır " + port));
