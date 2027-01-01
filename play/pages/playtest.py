"""Plays the one-link version, where Forge runs inside the page. Run it against play/pages/serve.mjs."""
import os, re, sys, time
os.environ.setdefault('MYFORGE_URL', 'http://localhost:8090/MyForge/')
src = open('play/playtest.py').read().replace('\nmain()\n', '\n')
exec(src)
T0 = time.time()


def note(*a):
    print(f'[{time.time() - T0:6.1f}]', *a, flush=True)


def watch(page):
    def said(m):
        text = m.text
        if not re.search('not assigned to any set|Upcoming set', text):
            note('LOG', text[:700])
    page.on('console', said)
    page.on('pageerror', lambda e: note('PAGE ERROR', str(e)[:500]))
    page.on('requestfailed', lambda r: note('FAILED', r.url[:150], r.failure))


def start(page):
    t = time.time()
    page.goto(URL)
    end = time.time() + 300
    while time.time() < end:
        if page.evaluate("document.documentElement.dataset.myforge === 'ready'"):
            note('STARTED in', round(time.time() - t, 1))
            return
        if 'could not start' in page.locator('#starting h1').inner_text():
            break
        page.wait_for_timeout(500)
    shot(page, 'pages-stuck')
    note('STUCK', page.locator('#starting').inner_text())
    sys.exit(1)


with sync_playwright() as p:
    browser = p.chromium.launch()
    context = browser.new_context(viewport={'width': 1280, 'height': 800}, accept_downloads=True)
    page = context.new_page()
    watch(page)
    page.goto(URL); page.wait_for_timeout(1500); shot(page, 'pages-starting')
    start(page)
    page.locator('#player-name').wait_for(timeout=60000)
    page.fill('#player-name', 'Tester')
    page.locator('form.start-card button[type=submit]').click()
    page.locator('[data-mode=play]').wait_for(timeout=60000)
    page.wait_for_timeout(2000)
    shot(page, 'pages-menu')
    page.set_default_timeout(90000)
    to_tavern(page)
    page.wait_for_timeout(9000)
    shot(page, 'pages-tavern')
    note('TAVERN', text_of(page, '.tavern-page')[:400])
    gold = [text_of(page, '.tv-table h3')]
    page.get_by_role('button', name='Back').first.click()
    page.wait_for_timeout(2500)
    page.evaluate("document.querySelector('#myforge-saves').open = true")
    with page.expect_download(timeout=60000) as got:
        page.locator('#myforge-saves .copy').click()
    got.value.save_as('saves.zip')
    note('BACKUP', os.path.getsize('saves.zip'))
    start(page)
    page.locator('[data-mode=play]').wait_for(timeout=60000)
    to_tavern(page)
    assert text_of(page, '.tv-table h3') == gold[0], 'The tavern was not saved'
    note('SAVES KEPT')
    page.get_by_role('button', name='Back').first.click()
    page.wait_for_timeout(2500)
    start(page)
    t = time.time()
    play_match(page, 'pages')
    page.wait_for_timeout(5000)
    for turn in range(6):
        for name in ('.ok:enabled', '.end:enabled'):
            b = page.locator('#prompt ' + name)
            if b.count():
                b.first.click(); page.wait_for_timeout(5000)
    shot(page, 'pages-later')
    note('MATCH after', round(time.time() - t), text_of(page)[:900])
    note('PICTURES', page.evaluate("[...document.images].filter(i => i.src.includes('img?')).map(i => i.naturalWidth).join()")[:200])
    assert page.locator('#match').is_visible()
    print('PAGES OK')
