"""Plays the browser version as a person would: names a player, opens a match against the AI, keeps a hand,
then checks that saves come back after a restart and a restore. Run it against a started play/server.mjs."""
import base64, json, os, re, sys, time, urllib.request
from playwright.sync_api import sync_playwright

URL = os.environ.get('MYFORGE_URL', 'http://localhost:8080/')
SHOTS = os.environ.get('SHOTS_IN_LOG')


def shot(page, name):
    data = page.screenshot(type='jpeg', quality=45)
    open(f'shot-{name}.jpg', 'wb').write(data)
    if SHOTS:
        text = base64.b64encode(data).decode()
        for i in range(0, len(text), 4000):
            print(f'@@{name}@@{text[i:i + 4000]}')


def wait_ready(seconds=180):
    end = time.time() + seconds
    while time.time() < end:
        try:
            if urllib.request.urlopen(URL + 'myforge/ready', timeout=5).status == 200:
                return
        except OSError:
            pass
        time.sleep(1)
    sys.exit('The game did not start')


def enter(page, name):
    page.goto(URL)
    page.locator('#player-name, [data-mode=play]').first.wait_for(timeout=30000)
    if page.locator('[data-mode=play]').is_visible():
        return
    page.locator('#player-name').wait_for(timeout=30000)
    page.fill('#player-name', name)
    page.locator('form.start-card button[type=submit]').click()
    page.locator('[data-mode=play]').wait_for(timeout=30000)


def play_match(page, tag):
    page.locator('[data-mode=play]').click()
    page.locator('[data-kind=constructed]').wait_for()
    page.wait_for_timeout(1500)
    shot(page, tag + '-modes')
    page.locator('[data-kind=constructed]').click()
    page.locator('#play').wait_for(timeout=60000)
    page.wait_for_timeout(3000)
    shot(page, tag + '-lobby')
    print(tag, 'LOBBY', re.sub(r'\s+', ' ', page.locator('#lobby').inner_text())[:600])
    while page.locator('.random-row').count():
        page.locator('.random-row').first.click()
        page.wait_for_timeout(2500)
    ready = page.locator('.ready-toggle.unset:enabled')
    if ready.count():
        ready.first.click()
    page.locator('#play:enabled').click(timeout=60000)
    page.locator('#match').wait_for(timeout=90000)
    keep = page.locator('.first-answers .ok:enabled')
    for _ in range(4):  # who goes first, when we are asked, then keeping the hand
        try:
            keep.first.click(timeout=15000)
            page.wait_for_timeout(3000)
        except Exception:
            break
    page.wait_for_timeout(8000)
    shot(page, tag + '-match')
    print(tag, 'MATCH', re.sub(r'\s+', ' ', page.locator('body').inner_text())[:800])


def text_of(page, where='body'):
    return re.sub(r'\s+', ' ', page.locator(where).first.inner_text())


def board():
    return json.load(open(os.path.join(os.environ['MYFORGE_DATA'], 'saves', 'tavern', 'tavern.json')))


def seed_tavern():
    """A board with a draft and a sealed event, so both are always played. The third table is left for the game to fill."""
    folder = os.path.join(os.environ['MYFORGE_DATA'], 'saves', 'tavern')
    os.makedirs(folder, exist_ok=True)
    seats = [{'offer': {'format': f, 'block': b, 'combo': c}, 'stage': 'OPEN', 'wins': 0} for f, b, c in
             [('BOOSTER_DRAFT', 'Bloomburrow', 'BLB'), ('SEALED', 'Foundations', 'FDN')]]
    with open(os.path.join(folder, 'tavern.json'), 'w') as f:
        json.dump({'gold': 400, 'entered': 0, 'won': 0, 'matchWins': 0, 'seats': seats}, f)


def to_tavern(page):
    page.locator('[data-mode=play]').click()
    page.get_by_role('button', name=re.compile('^Tavern')).first.click()
    page.locator('.tv-table').first.wait_for(timeout=60000)


def tavern(page):
    """Joins both events, drafts one and loses its first match, then collects its prize."""
    page.set_default_timeout(60000)
    enter(page, 'Tester')
    to_tavern(page)
    page.wait_for_timeout(4000)
    shot(page, 'tavern')
    print('TAVERN', text_of(page, '.tavern-page'))
    page.locator('[data-table="1"] .tv-do .primary').click()
    page.locator('#editor').wait_for(state='visible')
    page.wait_for_timeout(3000)
    shot(page, 'tavern-sealed')
    page.get_by_role('button', name='Done', exact=True).first.click()
    page.wait_for_timeout(2000)
    shot(page, 'tavern-pool')
    page.locator('.to-tavern').click()
    page.locator('[data-table="1"].joined').wait_for()
    assert board()['gold'] == 150, board()

    page.locator('[data-table="0"] .tv-do .primary').click()
    page.locator('.draft-slot .tile').first.wait_for(timeout=90000)
    page.wait_for_timeout(2500)
    shot(page, 'tavern-draft')
    for pick in range(60):
        if page.locator('#editor').is_visible():
            break
        try:
            page.locator('.draft-slot .tile').first.click(timeout=6000)
            page.locator('.draft-slot .confirm').first.click(timeout=6000)
        except Exception:
            pass  # the pack was being dealt, or the draft has ended
        page.wait_for_timeout(700)
    print('TAVERN PICKS', pick)
    page.locator('#editor').wait_for(state='visible')
    page.wait_for_timeout(2000)
    page.get_by_role('button', name='Done', exact=True).first.click()
    page.get_by_role('button', name='Start the tournament').click()
    page.locator('.tourney .ty-mine .primary').wait_for()
    page.wait_for_timeout(1500)
    shot(page, 'tavern-bracket')
    page.locator('.tourney .ty-mine .primary').click()
    page.locator('#match').wait_for(timeout=90000)
    page.wait_for_timeout(8000)
    page.locator('#match .tools .more').click()
    page.locator('.card-menu-item.concede').click()
    page.locator('.concede-ask .danger, .concede-ask button:has-text("Concede")').first.click()
    page.wait_for_timeout(9000)
    shot(page, 'tavern-lost')
    print('TAVERN LOST', text_of(page)[-500:])
    for _ in range(4):
        if page.locator('.to-tavern').is_visible():
            break
        page.get_by_role('button', name=re.compile('tournament|continue', re.I)).last.click()
        page.wait_for_timeout(5000)
    page.wait_for_timeout(3000)
    shot(page, 'tavern-out')
    page.locator('.to-tavern').click()
    page.locator('[data-table="0"].done').wait_for()
    page.wait_for_timeout(1500)
    shot(page, 'tavern-done')
    page.set_viewport_size({'width': 390, 'height': 844})
    page.wait_for_timeout(1500)
    shot(page, 'tavern-phone')
    page.set_viewport_size({'width': 1280, 'height': 800})
    page.locator('[data-table="0"] .tv-do .primary').click()
    page.locator('[data-table="0"].open').wait_for()
    now = board()
    assert now['gold'] == 50 and now['entered'] == 2 and now['seats'][1]['stage'] == 'JOINED', now
    page.locator('[data-table="1"] .tv-do .primary').click()
    page.locator('#editor').wait_for(state='visible')  # its deck was never built
    page.goto(URL)
    page.locator('#editor').wait_for(state='visible')
    page.wait_for_timeout(2000)
    page.get_by_role('button', name='Done', exact=True).first.click()
    page.locator('.to-tavern').click()
    page.locator('[data-table="1"].joined').wait_for()  # a reload keeps the place
    print('TAVERN OK', text_of(page)[:300])


def switch_devices(browser, times):
    """The page opened last must keep the game, and the one it replaced must not take it back."""
    pages = [browser.new_context().new_page(), browser.new_context().new_page()]
    for i in range(times):
        now, before = pages[i % 2], pages[1 - i % 2]
        enter(now, 'Tester')
        now.wait_for_timeout(1500)
        assert now.locator('#banner').is_hidden(), f'The page left behind took the game back (switch {i})'
        assert i == 0 or before.locator('#banner').is_visible(), f'Two pages think that they are playing (switch {i})'
    for page in pages:
        page.context.close()
    print('SWITCH OK')


def main():
    seed_tavern()
    wait_ready()
    with sync_playwright() as p:
        browser = p.chromium.launch()
        pc = browser.new_context(viewport={'width': 1280, 'height': 800}).new_page()
        pc.on('pageerror', lambda e: sys.exit(f'PAGE ERROR {e}'))
        enter(pc, 'Tester')
        pc.wait_for_timeout(1500)
        shot(pc, 'desktop-menu')
        assert pc.locator('#myforge-saves').is_visible(), 'The My saves button is missing from the menu'
        play_match(pc, 'desktop')
        assert not pc.locator('#myforge-saves').is_visible(), 'The My saves button covers the match'

        # The same player moves to a phone in the middle of the match
        phone = browser.new_context(viewport={'width': 390, 'height': 844}, is_mobile=True, has_touch=True).new_page()
        phone.goto(URL)
        phone.locator('#match').wait_for(timeout=30000)
        phone.wait_for_timeout(8000)
        shot(phone, 'phone-match')
        print('phone MATCH', re.sub(r'\s+', ' ', phone.locator('body').inner_text())[:500])

        # The phone's page is still open here, and must not take the game back by itself
        saves(browser)
        phone.goto(URL)
        phone.locator('[data-mode=play]').wait_for(timeout=30000)
        phone.wait_for_timeout(2000)
        shot(phone, 'phone-menu')
        switch_devices(browser, 12)
        tavern(browser.new_context(viewport={'width': 1280, 'height': 800}).new_page())
        browser.close()


DECK = '[metadata]\nName=Saved by the play test\n[Main]\n24 Forest\n36 Grizzly Bears\n'


def saves(browser):
    """A deck must survive a restart of the server, and come back from a downloaded copy."""
    data = os.environ['MYFORGE_DATA']
    deck = os.path.join(data, 'saves', 'decks', 'constructed', 'Saved by the play test.dck')
    with open(deck, 'w') as f:
        f.write(DECK)
    page = browser.new_page()
    page.set_default_timeout(60000)
    page.on('dialog', lambda d: d.accept())
    page.goto(URL + 'myforge/saves')
    shot(page, 'saves')
    with page.expect_download() as got:
        page.get_by_text('Download my saves').click()
    copy = os.path.join(data, got.value.suggested_filename)
    got.value.save_as(copy)
    os.remove(deck)
    page.set_input_files('#file', copy)
    page.get_by_text('Done. Forge is starting again').wait_for(timeout=60000)
    assert os.path.exists(deck), 'The restore did not bring the deck back'
    wait_ready()
    bad = page.request.post(URL + 'myforge/restore', data=b'not a save', headers={'origin': URL.rstrip('/')})
    assert bad.status == 400 and os.path.exists(deck), 'A bad file must be refused and change nothing'
    assert page.request.post(URL + 'myforge/restore', data=b'x', headers={'origin': 'https://evil.example'}).status == 403
    wait_ready()
    enter(page, 'Tester')
    page.locator('[data-mode=editor]').click()
    page.get_by_text('Saved by the play test').first.wait_for(timeout=60000)
    page.wait_for_timeout(12000)
    assert page.locator('#banner').is_hidden(), 'A page left open elsewhere took the game'
    shot(page, 'restored')
    print('SAVES OK')


main()
