// Runs Forge in a background worker of the page. PageMain.java is the other end of these functions.
importScripts('https://cjrtnc.leaningtech.com/5.0/loader.js');
const queue = [];
let waiting = null;
onmessage = e => { const text = JSON.stringify(e.data); if (waiting) { waiting(text); waiting = null; } else queue.push(text); };
const natives = {
  async Java_forge_web_PageMain_next() { return queue.length ? queue.shift() : new Promise(r => { waiting = r; }); },
  async Java_forge_web_PageMain_send(lib, message) { postMessage(message === null ? { kind: 'close' } : { kind: 'text', text: message }); },
  async Java_forge_web_PageMain_reply(lib, id, status, type, body) { postMessage({ kind: 'reply', id, status, type, body: new Uint8Array(body).slice() }); },
  async Java_forge_web_PageMain_progress(lib, step, count) { postMessage({ kind: 'progress', step, count }); },
};
(async () => {
  const q = new URLSearchParams(location.search), base = q.get('base');
  await cheerpjInit({ version: 17, status: 'none', natives, javaProperties: ['java.awt.headless=true', 'file.encoding=UTF-8', 'forge.assets=/files/forge/'] });
  postMessage({ kind: 'progress', step: 'java', count: 0 });
  const code = await cheerpjRunMain('forge.web.PageMain', `/app${base}forge-web.jar`, `/app${base}data.zip`, '/files/forge', q.get('data'));
  postMessage({ kind: 'dead', text: `Forge stopped (${code})` });
})().catch(e => postMessage({ kind: 'dead', text: String(e) }));
