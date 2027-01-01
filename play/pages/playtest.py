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
        if len(text.strip()) > 3 and not re.search('not assigned to any set|Upcoming set', text):
            note('LOG', text[:700])
    page.on('console', said)
    page.on('crash', lambda _: note('CRASHED'))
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


def play_turns(page, turns):
    """Plays a land when there is one, discards when asked to, and otherwise passes, and checks that the match goes on."""
    seen = set()
    tried = 0
    end = time.time() + 420
    while len(seen) < turns and time.time() < end and not page.locator('#game-over').is_visible():
        now = text_of(page)
        seen |= set(re.findall(r'Turn \d+', now))
        try:
            # One card a turn, because a spell that cannot be paid for would be picked up and put back for ever
            if 'to discard' in now or len(seen) != tried:
                tried = len(seen)
                card = page.locator('#hand .card').first
                if card.count():
                    card.click(timeout=1500)
                    page.wait_for_timeout(600)
            ok = page.locator('#prompt .ok:enabled, .first-answers .ok:enabled').first
            no = page.locator('#prompt .cancel:enabled').first
            if ok.count():
                ok.click(timeout=1500)
            elif no.count():
                no.click(timeout=1500)  # a spell was started that cannot be paid for
            else:
                page.keyboard.press('Space')
        except Exception:
            pass
        page.wait_for_timeout(1500)
    shot(page, 'pages-later')
    note('TURNS', len(seen), text_of(page)[:200], '...', text_of(page)[-500:])
    pictures = page.evaluate("[...document.images].filter(i => i.src.includes('img?') && i.naturalWidth).length")
    note('PICTURES', pictures)
    assert len(seen) >= turns or page.locator('#game-over').is_visible(), 'The match does not go on'
    assert pictures, 'No card has its picture'


def signed_in(page):
    page.locator('#player-name, [data-mode=play]').first.wait_for(timeout=60000)
    page.wait_for_timeout(1500)
    if page.locator('#player-name').is_visible():
        note('NAME KEPT', repr(page.locator('#player-name').input_value()))
        page.fill('#player-name', 'Tester')
        page.locator('form.start-card button[type=submit]').click()
    page.locator('[data-mode=play]').wait_for(timeout=60000)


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
    signed_in(page)
    to_tavern(page)
    assert text_of(page, '.tv-table h3') == gold[0], 'The tavern was not saved'
    note('SAVES KEPT')
    page.get_by_text('Start', exact=True).first.click()
    page.wait_for_timeout(2500)
    t = time.time()
    play_match(page, 'pages')
    play_turns(page, 8)
    assert page.locator('#match').is_visible()
    print('PAGES OK')
