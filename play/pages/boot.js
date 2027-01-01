// Starts Forge in the page, shows how far it is, and then loads the game's own script
const BASE = new URL('.', import.meta.url).pathname;
const site = window.MYFORGE;
const cover = document.getElementById('starting');
const say = (title, line, part) => {
  cover.querySelector('h1').textContent = title;
  cover.querySelector('p').textContent = line;
  cover.querySelector('i').style.width = `${Math.round(part * 100)}%`;
};
const fail = text => { say('The game could not start', `${text} Reload the page to try again.`, 1); cover.hidden = false; console.error('MYFORGE', text); };
const first = !localStorage.getItem('myforge.played');

let engine;
const asked = new Map();
let ids = 0;
const ask = (message, done) => { const id = ++ids; asked.set(id, done); engine.postMessage({ ...message, id }); };
const ready = new Promise(resolve => {
  const steps = {
    java: () => say('Starting MyForge', first ? 'Getting the game. This is only done once.' : 'Opening the game.', 0.1),
    data: n => say('Starting MyForge', n ? 'Putting the game on this device. This is only done once.' : 'Opening the game.', 0.1 + 0.5 * Math.min(1, n / site.files)),
    cards: () => say('Starting MyForge', 'Reading every card. This takes about half a minute.', 0.65),
    ready: resolve,
  };
  window.startEngine = () => {
    engine = new Worker(`${BASE}engine.js?v=${site.jar}&jar=${site.jar}&base=${encodeURIComponent(BASE)}&data=${site.data}`);
    engine.onerror = e => fail(e.message || 'The game engine did not load.');
    engine.onmessage = ({ data }) => {
      if (data.kind === 'progress') steps[data.step]?.(data.count);
      else if (data.kind === 'reply') { asked.get(data.id)?.(data); asked.delete(data.id); }
      else if (data.kind === 'dead') fail(data.text);
      else socket?.receive(data);
    };
  };
});

/** Stands in for the WebSocket that the page has to a server (net.ts). */
let socket = null;
window.ForgeSocket = class ForgeSocket {
  static CONNECTING = 0; static OPEN = 1; static CLOSED = 3;
  readyState = 0;
  constructor() {
    socket = this;
    queueMicrotask(() => { this.readyState = 1; engine.postMessage({ kind: 'open' }); this.onopen?.({}); });
  }
  receive({ kind, text }) {
    if (kind === 'text') this.onmessage?.({ data: text });
    else { this.readyState = 3; this.onclose?.({ code: 4000 }); }
  }
  send(text) { engine.postMessage({ kind: 'text', text }); }
  close() { this.readyState = 3; }
};

/** Two open tabs would write over each other's saves, so the second one waits for the first to close. */
async function onlyOne() {
  if (!navigator.locks) return;
  await new Promise(go => {
    navigator.locks.request('myforge', { ifAvailable: true }, lock => {
      if (lock) { go(); return new Promise(() => {}); }
      say('MyForge is open in another tab', 'Close that tab, and the game starts here.', 0);
      navigator.locks.request('myforge', () => { go(); return new Promise(() => {}); });
    });
  });
}

async function helper() {
  if (!navigator.serviceWorker) throw new Error('This browser, or a private window, cannot run the game.');
  navigator.serviceWorker.addEventListener('message', ({ data, ports }) => {
    ask({ kind: 'get', uri: data.uri }, r => ports[0].postMessage({ status: r.status, type: r.type, body: r.body }));
  });
  await navigator.serviceWorker.register(`${BASE}sw.js`);
  await navigator.serviceWorker.ready;
  if (!navigator.serviceWorker.controller) {
    await new Promise(r => navigator.serviceWorker.addEventListener('controllerchange', r, { once: true }));
  }
}

function saves() {
  const box = document.getElementById('myforge-saves');
  const note = box.querySelector('p');
  box.hidden = false;
  box.querySelector('.copy').onclick = () => {
    note.textContent = 'Making the copy...';
    ask({ kind: 'backup' }, r => {
      if (r.status !== 200) { note.textContent = 'The copy could not be made.'; return; }
      const a = document.createElement('a');
      a.href = URL.createObjectURL(new Blob([r.body], { type: r.type }));
      a.download = `myforge-saves-${new Date().toISOString().slice(0, 10)}.zip`;
      a.click();
      note.textContent = 'Saved to your downloads.';
    });
  };
  const file = box.querySelector('input');
  file.onchange = async () => {
    const chosen = file.files[0];
    file.value = '';
    if (!chosen || !confirm('Put this copy in place of the saves in this browser?')) return;
    note.textContent = 'Putting the copy in place...';
    const url = await new Promise(r => { const f = new FileReader(); f.onload = () => r(f.result); f.readAsDataURL(chosen); });
    ask({ kind: 'restore', data: url.slice(url.indexOf(',') + 1) }, r => {
      if (r.status === 200) location.reload(); else note.textContent = 'That file is not a copy of MyForge saves.';
    });
  };
}

try {
  say('Starting MyForge', first ? 'The first start downloads the game, about 100 MB. Wi-Fi is best.' : 'Opening the game.', 0.03);
  await onlyOne();
  navigator.storage?.persist?.();
  await helper();
  window.startEngine();
  await ready;
  await import(`${BASE}js/app.js?v=${site.jar}`);
  localStorage.setItem('myforge.played', '1');
  cover.hidden = true;
  saves();
  document.documentElement.dataset.myforge = 'ready';
} catch (e) { fail(e.message); }
