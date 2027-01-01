import http from 'node:http'; import fs from 'node:fs'; import path from 'node:path';
const root = process.argv[2];
http.createServer((q, r) => {
  let f = path.join(root, decodeURIComponent(q.url.split("?")[0])); if (f.endsWith("/")) f += "index.html";
  let s; try { s = fs.statSync(f); if (!s.isFile()) throw 0; } catch { r.writeHead(404); return r.end(); }
  const h = { 'accept-ranges': 'bytes', 'content-type': ({ html: 'text/html', js: 'text/javascript', css: 'text/css', svg: 'image/svg+xml', png: 'image/png' })[f.split('.').pop()] || 'application/octet-stream', 'last-modified': s.mtime.toUTCString() };
  const m = /bytes=(\d+)-(\d*)/.exec(q.headers.range || '');
  const a = m ? +m[1] : 0, b = m && m[2] ? Math.min(+m[2], s.size - 1) : s.size - 1;
  r.writeHead(m ? 206 : 200, { ...h, 'content-length': b - a + 1, ...(m && { 'content-range': `bytes ${a}-${b}/${s.size}` }) });
  q.method === 'HEAD' ? r.end() : fs.createReadStream(f, { start: a, end: b }).pipe(r);
}).listen(8090);
