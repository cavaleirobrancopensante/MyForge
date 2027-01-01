// Passes the page's requests for pictures, sounds and text to Forge, which runs in that page
const ASKED = new Set(['img', 'avatar', 'sleeve', 'sleeveart', 'mana', 'ability', 'skinicon', 'coin', 'sound', 'music', 'text', 'logs']);
const BASE = new URL('./', self.location).pathname;
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
self.addEventListener('fetch', e => {
  const url = new URL(e.request.url);
  const name = url.origin === location.origin && url.pathname.startsWith(BASE) ? url.pathname.slice(BASE.length) : '';
  if (ASKED.has(name)) e.respondWith(ask(e.clientId, '/' + name + url.search));
});
async function ask(client, uri) {
  const page = await self.clients.get(client);
  if (!page) return new Response(null, { status: 503 });
  return new Promise(done => {
    const { port1, port2 } = new MessageChannel();
    const late = setTimeout(() => done(new Response(null, { status: 504 })), 60000);
    port1.onmessage = ({ data }) => {
      clearTimeout(late);
      done(new Response(data.status === 200 ? data.body : null, { status: data.status, headers: { 'content-type': data.type } }));
    };
    page.postMessage({ uri }, [port2]);
  });
}
