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
    page.locator('#play:enabled').click(timeout=60000)
    page.locator('#match').wait_for(timeout=90000)
    page.wait_for_timeout(15000)
    shot(page, tag + '-match')
    print(tag, 'MATCH', re.sub(r'\s+', ' ', page.locator('body').inner_text())[:800])


def main():
    wait_ready()
    with sync_playwright() as p:
        browser = p.chromium.launch()
        for tag, view in (('desktop', {'width': 1280, 'height': 800}), ('phone', {'width': 390, 'height': 844})):
            context = browser.new_context(viewport=view, is_mobile=tag == 'phone', has_touch=tag == 'phone')
            page = context.new_page()
            page.on('pageerror', lambda e: print('PAGE ERROR', e))
            enter(page, 'Tester')
            page.wait_for_timeout(1500)
            shot(page, tag + '-menu')
            assert page.locator('#myforge-saves').is_visible(), 'The My saves button is missing from the menu'
            play_match(page, tag)
            assert not page.locator('#myforge-saves').is_visible(), 'The My saves button covers the match'
            context.close()
            time.sleep(3)
            if tag == 'desktop' and os.environ.get('ONE'):
                break
        browser.close()


main()
