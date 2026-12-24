// A tiny addon with one film to play, so the player can be tried without anyone's real addons.
const http = require("http"), fs = require("fs"), file = __dirname + "/player-test.mp4";
http.createServer((q, a) => {
  const send = (it) => { a.writeHead(200, { "Content-Type": "application/json", "Access-Control-Allow-Origin": "*" }); a.end(JSON.stringify(it)); };
  console.log(q.method, q.url, q.headers.range || "");
  if (q.url === "/manifest.json") return send({ id: "test.player", version: "1.0.0", name: "Player test", description: "One clip", resources: ["stream"], types: ["movie", "series"], idPrefixes: ["tt"], catalogs: [] });
  if (q.url.startsWith("/stream/")) return send({ streams: [{ name: "Test 720p", title: "clip", url: "http://127.0.0.1:7011/clip.mp4" }] });
  if (q.url !== "/clip.mp4") { a.writeHead(404); return a.end(); }
  const size = fs.statSync(file).size, m = /bytes=(\d*)-(\d*)/.exec(q.headers.range || "");
  const from = m && m[1] ? +m[1] : 0, to = m && m[2] ? Math.min(+m[2], size - 1) : size - 1;
  a.writeHead(m ? 206 : 200, { "Content-Type": "video/mp4", "Accept-Ranges": "bytes", "Content-Length": to - from + 1, ...(m ? { "Content-Range": `bytes ${from}-${to}/${size}` } : {}) });
  q.method === "HEAD" ? a.end() : fs.createReadStream(file, { start: from, end: to }).pipe(a);
}).listen(7011, "127.0.0.1");
