// The front door for playing MyForge in a browser (made for GitHub Codespaces).
// It starts Forge's web server, signs the browser in, shows a page while Forge loads,
// and adds a Saves page to download or restore everything the player owns.
// Forge itself is unchanged, so updates from Card-Forge keep merging cleanly.
import http from 'node:http';
import net from 'node:net';
import { createHash, randomUUID } from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { spawn, spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const DATA = process.env.MYFORGE_DATA || path.join(path.dirname(ROOT), 'myforge-data');
const JAR = process.env.MYFORGE_JAR || path.join(DATA, 'forge-web.jar');
const PORT = Number(process.env.PORT || 8080);
const FORGE_PORT = Number(process.env.FORGE_PORT || 36743);
const HEAP = process.env.MYFORGE_HEAP || '4096m';
const USER = path.join(DATA, 'saves');
const CACHE = path.join(DATA, 'cache');
const BACKUPS = path.join(DATA, 'backups');
const PREFS = path.join(USER, 'preferences', 'server.preferences');
const OWNER = 'myforge-owner';
const MAX_UPLOAD = 200 * 1024 * 1024;
const PUBLIC_HOST = process.env.CODESPACE_NAME
  ? `${process.env.CODESPACE_NAME}-${PORT}.${process.env.GITHUB_CODESPACES_PORT_FORWARDING_DOMAIN || 'app.github.dev'}` : null;

for (const dir of [USER, CACHE, BACKUPS]) fs.mkdirSync(dir, { recursive: true });
// Forge reads where to save from this file, which git ignores
fs.writeFileSync(path.join(ROOT, 'forge-gui', 'forge.profile.properties'), `userDir=${USER}/\ncacheDir=${CACHE}/\n`);

let forge = null;
let stopping = false;
let busy = false;
let sockets = 0;
const log = (...a) => console.log(new Date().toISOString().slice(11, 19), ...a);

function startForge() {
  const open = ['java.util', 'java.lang', 'java.lang.reflect', 'java.text', 'java.math', 'java.util.concurrent', 'java.net', 'java.nio',
    'jdk.internal.misc', 'sun.nio.ch'].flatMap(p => ['--add-opens', `java.base/${p}=ALL-UNNAMED`]);
  const out = fs.openSync(path.join(DATA, 'forge.log'), 'w');
  const child = spawn('java', [`-Xmx${HEAP}`, '-Dio.netty.tryReflectionSetAccessible=true', '-Dfile.encoding=UTF-8', '-Djava.awt.headless=true',
    `-Dforge.web.port=${FORGE_PORT}`, '-Dforge.web.keepOpen=true', '-Dforge.web.noBrowser=true', '-Dforge.web.noConsole=true',
    ...open, '-jar', JAR], { cwd: path.join(ROOT, 'forge-gui'), stdio: ['ignore', out, out] });
  fs.closeSync(out);
  forge = child;
  log('Forge is loading its cards...');
  child.on('error', e => log('Could not start Java:', e.message));
  child.on('exit', code => {
    if (forge === child) forge = null;
    if (!stopping && !busy) {
      log(`Forge stopped (code ${code}). Starting it again in 5 seconds. Details: ${DATA}/forge.log`);
      setTimeout(() => { if (!forge && !busy) startForge(); }, 5000);
    }
  });
}

function stopForge() {
  const child = forge;
  if (!child) return Promise.resolve();
  return new Promise(done => {
    const hard = setTimeout(() => child.kill('SIGKILL'), 15000);
    child.once('exit', () => { clearTimeout(hard); done(); });
    child.kill('SIGTERM');
  });
}

/** Forge keeps one join token in its preferences. It is only ever handed to Forge itself, never shown. */
function token() {
  try {
    return /^WEB_JOIN_TOKEN=(.+)$/m.exec(fs.readFileSync(PREFS, 'utf8'))?.[1].trim() || '';
  } catch { return ''; }
}

function isUp() {
  return new Promise(done => {
    const s = net.connect(FORGE_PORT, '127.0.0.1');
    s.once('connect', () => { s.destroy(); done(true); });
    s.once('error', () => done(false));
  });
}

/** Whether a request that can change something comes from our own page. Codespaces may rewrite the host, the origin or both. */
function ownPage(req) {
  let origin;
  try { origin = new URL(req.headers.origin).host; } catch { return false; }
  return [req.headers.host, req.headers['x-forwarded-host'], PUBLIC_HOST, `localhost:${PORT}`].includes(origin);
}

const device = req => /(?:^|;\s*)myforge_device=([\w-]+)/.exec(req.headers.cookie || '')?.[1];
/** The device playing now, and when each other device may take over from it. A device whose player just opened the page may at once. */
let playing = null;
const mayTakeOver = new Map();
/** A page that was just replaced waits this long, because a page that reconnects at once does so by itself, and not for its player. */
const REPLACED_MS = 3000;
const takesOver = id => { const from = mayTakeOver.get(id); mayTakeOver.delete(id); return from !== undefined && Date.now() >= from; };

/** Tells a page that another one is playing. It stops reconnecting until its player comes back to it (4000 in Forge's net.ts). */
function standAside(req, client) {
  const accept = createHash('sha1').update(`${req.headers['sec-websocket-key']}258EAFA5-E914-47DA-95CA-C5AB0DC85B11`).digest('base64');
  client.write(`HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: ${accept}\r\n\r\n`);
  client.end(Buffer.from([0x88, 0x02, 0x0f, 0xa0]));
}

function forgeHeaders(req) {
  const headers = { ...req.headers, host: `localhost:${FORGE_PORT}`, cookie: `forge_token=${token()}` };
  if (headers.origin) headers.origin = `http://localhost:${FORGE_PORT}`;
  // Forge gives a browser on its own machine extra rights. Nobody coming through here is one
  headers['x-forwarded-for'] ||= req.socket.remoteAddress || 'proxy';
  return headers;
}

const page = (title, body, head = '') => `<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1"><title>${title}</title>${head}<style>
:root{color-scheme:dark}body{margin:0;min-height:100vh;display:grid;place-items:center;background:#161b25;color:#e8ebf2;font:17px/1.5 system-ui,sans-serif}
main{width:min(30em,100%);box-sizing:border-box;padding:24px}h1{font-size:24px;margin:0 0 8px}p{color:#b4bccb;margin:8px 0 20px}
a,button{display:block;width:100%;box-sizing:border-box;margin:12px 0;padding:14px;border:1px solid #46506a;border-radius:8px;background:#232b3b;color:#fff;font:inherit;text-align:center;text-decoration:none;cursor:pointer}
.main{background:#2f5fc4;border-color:#2f5fc4}button:disabled{opacity:.5}a:focus-visible,button:focus-visible{outline:3px solid #9db9ff}
</style></head><body><main>${body}</main></body></html>`;

function html(res, status, text) {
  res.writeHead(status, { 'content-type': 'text/html; charset=utf-8', 'cache-control': 'no-store' });
  res.end(text);
}

const LOADING = page('Forge is loading', '<h1>Forge is loading</h1><p>It is reading every card. This takes about a minute, and the game opens by itself.</p>',
  '<meta http-equiv="refresh" content="4">');

const SAVES = page('Your saves', `<h1>Your saves</h1>
<p>Decks, campaign progress and settings are saved here as you play. Download a copy now and then, so you have them even if this Codespace is deleted.</p>
<a class="main" href="/myforge/saves.tgz" download>Download my saves</a>
<button id="pick">Restore from a file</button><input id="file" type="file" accept=".tgz,.gz,application/gzip" hidden>
<p id="note" role="status"></p><a href="/">Back to the game</a>
<script>
const pick=document.getElementById('pick'),file=document.getElementById('file'),note=document.getElementById('note');
pick.onclick=()=>file.click();
file.onchange=async()=>{const f=file.files[0];file.value='';if(!f||!confirm('Replace the saves here with '+f.name+'? Any match in progress ends.'))return;
pick.disabled=true;note.textContent='Restoring...';
try{const r=await fetch('/myforge/restore',{method:'POST',body:f});note.textContent=await r.text();if(r.ok)setTimeout(()=>location.href='/',2500);}
catch{note.textContent='The upload did not finish. Your saves were not changed.';}pick.disabled=false;};
</script>`);

/** A way to the Saves page from the game's menu. It hides during a match and in the deck editor, where it would cover cards. */
const BUTTON = `<a id="myforge-saves" href="/myforge/saves" hidden style="position:fixed;left:12px;bottom:12px;z-index:50;padding:10px 14px;border:1px solid #46506a;border-radius:8px;background:#232b3b;color:#fff;font:15px system-ui,sans-serif;text-decoration:none">My saves</a>
<script>(()=>{const a=document.getElementById('myforge-saves'),m=document.getElementById('menu');const f=()=>{a.hidden=!m||m.hidden};f();if(m)new MutationObserver(f).observe(m,{attributes:true,attributeFilter:['hidden']});})()</script>`;

const stamp = () => new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-');

function snapshot() {
  const file = path.join(BACKUPS, `saves-${stamp()}.tgz`);
  // A file can change while it is read, which tar reports as 1. The copy is still good
  const r = spawnSync('tar', ['-czf', file, '--exclude=./preferences/server.preferences', '--exclude=*.log', '--exclude=./networklogs', '-C', USER, '.']);
  if (r.status > 1) throw new Error(String(r.stderr));
  for (const old of fs.readdirSync(BACKUPS).sort().slice(0, -10)) fs.rmSync(path.join(BACKUPS, old));
  return file;
}

async function restore(req, res) {
  const reply = (status, text) => { res.writeHead(status, { 'content-type': 'text/plain; charset=utf-8', connection: 'close' }); res.end(text); };
  if (!ownPage(req)) return reply(403, 'This must be sent from the Saves page.');
  if (busy) return reply(409, 'A restore is already running.');
  busy = true;
  const upload = path.join(DATA, 'upload.tgz');
  const fresh = path.join(DATA, 'restoring');
  const before = path.join(DATA, 'before-restore');
  try {
    const out = fs.createWriteStream(upload);
    let size = 0;
    for await (const chunk of req) {
      size += chunk.length;
      if (size > MAX_UPLOAD) { out.destroy(); return reply(413, 'That file is too big to be a save.'); }
      if (!out.write(chunk)) await new Promise(r => out.once('drain', r));
    }
    await new Promise(r => out.end(r));
    fs.rmSync(fresh, { recursive: true, force: true });
    fs.mkdirSync(fresh);
    const list = spawnSync('tar', ['-tvzf', upload], { encoding: 'utf8', maxBuffer: 1 << 26 });
    // Only plain files and folders, so a file cannot point outside the save folder
    const lines = list.stdout.split('\n').filter(Boolean);
    const good = list.status === 0 && lines.every(l => l[0] === '-' || l[0] === 'd') && lines.some(l => /\s\.\/(preferences|decks|quest|conquest)\//.test(l));
    if (!good || spawnSync('tar', ['-xzf', upload, '--no-same-owner', '-C', fresh]).status !== 0) {
      return reply(400, 'That is not a MyForge save file. Your saves were not changed.');
    }
    await stopForge();
    snapshot();
    if (fs.existsSync(PREFS)) {
      fs.mkdirSync(path.join(fresh, 'preferences'), { recursive: true });
      fs.copyFileSync(PREFS, path.join(fresh, 'preferences', 'server.preferences'));
    }
    fs.rmSync(before, { recursive: true, force: true });
    fs.renameSync(USER, before);
    fs.renameSync(fresh, USER);
    log('Saves restored.');
    reply(200, 'Done. Forge is starting again with your saves.');
  } catch (e) {
    log('Restore failed:', e.message);
    if (!fs.existsSync(USER) && fs.existsSync(before)) fs.renameSync(before, USER);
    reply(500, 'The restore did not work. Your earlier saves are still here.');
  } finally {
    fs.rmSync(upload, { force: true });
    fs.rmSync(fresh, { recursive: true, force: true });
    busy = false;
    if (!forge && !stopping) startForge();
  }
}

const server = http.createServer(async (req, res) => {
  const where = req.url.split('?')[0];
  if (where === '/myforge/saves') return html(res, 200, SAVES);
  if (where === '/myforge/ready') { const up = !busy && await isUp() && token() !== ''; res.writeHead(up ? 200 : 503); return res.end(up ? 'ready' : 'loading'); }
  if (where === '/myforge/restore' && req.method === 'POST') return restore(req, res);
  if (where === '/myforge/saves.tgz') {
    try {
      const file = snapshot();
      res.writeHead(200, { 'content-type': 'application/gzip', 'content-length': fs.statSync(file).size, 'cache-control': 'no-store',
        'content-disposition': `attachment; filename="my${path.basename(file).replace(/^saves/, 'forge-saves')}"` });
      return fs.createReadStream(file).pipe(res);
    } catch (e) { log('Backup failed:', e.message); return html(res, 500, page('Saves', '<h1>The copy could not be made</h1><p>Your saves are safe. Try again in a moment.</p><a href="/myforge/saves">Back</a>')); }
  }
  const isPage = where === '/' || (req.headers.accept || '').includes('text/html');
  const headers = forgeHeaders(req);
  if (isPage) {
    const id = device(req) || randomUUID();
    mayTakeOver.set(id, 0);
    res.setHeader('set-cookie', `myforge_device=${id}; Path=/; HttpOnly; SameSite=Lax; Max-Age=34560000`);
  }
  if (isPage) { delete headers['accept-encoding']; delete headers['if-none-match']; }
  const up = http.request({ host: '127.0.0.1', port: FORGE_PORT, method: req.method, path: req.url, headers }, r => {
    const out = { ...r.headers };
    delete out['set-cookie'];
    if (isPage && r.statusCode === 403) { r.resume(); return html(res, 200, LOADING); }
    if (isPage && (out['content-type'] || '').startsWith('text/html')) {
      const parts = [];
      r.on('data', c => parts.push(c)).on('end', () => {
        const text = Buffer.concat(parts).toString('utf8').replace('</body>', () => `${BUTTON}</body>`);
        delete out.etag; delete out['transfer-encoding'];
        out['content-length'] = Buffer.byteLength(text);
        res.writeHead(r.statusCode, out);
        res.end(text);
      });
      return;
    }
    res.writeHead(r.statusCode, out);
    r.pipe(res);
  });
  up.on('error', () => {
    if (res.headersSent) return res.destroy();
    if (isPage) return html(res, 200, LOADING);
    res.writeHead(503); res.end();
  });
  req.pipe(up);
});

server.on('upgrade', (req, client, head) => {
  client.on('error', () => client.destroy());
  // Only our own page may open the game's socket. Desktop Forge's tunnel brings its own token, which Forge checks
  const game = req.url.split('?')[0] === '/ws';
  if (!game || !ownPage(req)) return client.end('HTTP/1.1 403 Forbidden\r\nConnection: close\r\n\r\n');
  const me = device(req) || 'unknown';
  if (playing && playing.me !== me) {
    // A page left open somewhere reconnects by itself after a restart. It must not take the game from the one in use
    if (!takesOver(me)) { mayTakeOver.set(me, 0); return standAside(req, client); }
    mayTakeOver.set(playing.me, Date.now() + REPLACED_MS);
  } else {
    mayTakeOver.delete(me);
  }
  const seat = { me };
  playing = seat;
  const up = net.connect(FORGE_PORT, '127.0.0.1', () => {
    const headers = Object.entries(forgeHeaders(req)).map(([k, v]) => `${k}: ${v}`).join('\r\n');
    // The link is private to one person, so every device of theirs is the same player. A match begun on a PC goes on
    // where it was on a phone, and the page left behind steps aside, as Forge does for a second tab
    up.write(`GET /ws?client=${OWNER} HTTP/1.1\r\n${headers}\r\n\r\n`);
    if (head.length) up.write(head);
    up.pipe(client);
    client.pipe(up);
  });
  sockets++;
  let counted = true;
  const end = () => { if (counted) { counted = false; sockets--; if (playing === seat) playing = null; } up.destroy(); };
  // Forge's last words say that another page is playing, and a page that misses them takes the game back. So they are sent before closing
  const finish = () => { end(); client.end(); setTimeout(() => client.destroy(), 2000).unref(); };
  up.on('error', finish).on('close', finish);
  client.on('close', end);
});

// While someone plays, the terminal gets a line now and then, so the Codespace does not look idle
setInterval(() => { if (sockets > 0) log('Playing. Keep this tab open.'); }, 120000).unref();

async function quit() {
  if (stopping) return;
  stopping = true;
  await stopForge();
  process.exit(0);
}
process.on('SIGTERM', quit);
process.on('SIGINT', quit);

server.listen(PORT, () => {
  log('Front door open.');
  startForge();
  const wait = setInterval(async () => {
    if (await isUp() && token()) {
      clearInterval(wait);
      log(`Ready to play: ${PUBLIC_HOST ? `https://${PUBLIC_HOST}/` : `http://localhost:${PORT}/`}`);
    }
  }, 1000);
});
