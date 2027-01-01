"""Plays the browser version as a person would: names a player, opens a match against the AI, keeps a hand,
then checks that saves come back after a restart and a restore. Run it against a started play/server.mjs."""
import base64, os, re, sys, time, urllib.request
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


def main():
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
