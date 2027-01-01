from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    g = p.chromium.launch().new_page(); done = []; buf = []
    g.on('console', lambda m: (buf.append(m.text), done.append(1) if 'PROBE exit' in m.text else None)); g.on('pageerror', lambda e: print('ERR', e))
    g.goto('http://localhost:8090/index.html')
    for _ in range(90):
        if done: break
        g.wait_for_timeout(1000)
    print('\n'.join('OUT ' + x for x in ''.join(b if b.endswith('\n') else b + '\n' for b in buf).split('\n')))
