import time, sys
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b = p.chromium.launch(args=['--js-flags=--max-old-space-size=8192'])
    c = b.new_context()
    for run in ['false', 'false', 'true']:
        g = c.new_page(); t = time.time(); done = []
        def say(m):
            x = m.text[:600]
            print(f'[{time.time()-t:6.1f}]', x, flush=True)
            if 'PROBE DONE' in x or 'PROBE FAILED' in x or 'PROBE exit' in x: done.append(1)
        g.on('console', say); g.on('pageerror', lambda e: print('PAGEERR', str(e)[:600], flush=True)); g.on('crash', lambda _: (print('CRASH'), done.append(1)))
        print('==== lazy', run, flush=True)
        g.goto(f'http://localhost:8090/probe.html?lazy={run}')
        while not done and time.time() - t < 420: g.wait_for_timeout(1000)
        if not done: print('TIMED OUT')
        try: print('BODY', g.inner_text('body', timeout=3000)[-1500:])
        except Exception as e: print(str(e)[:200])
        g.close()
