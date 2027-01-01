"""Makes the folder of files that GitHub Pages serves. Usage: build.py <jar> <output folder>. Run it in the repository's top folder."""
import hashlib, os, re, shutil, sys, zipfile
jar, out = sys.argv[1], sys.argv[2]
RES = 'forge-gui/res'
here = os.path.dirname(os.path.abspath(__file__))
# Adventure is another app's, quest mode has no pages in a browser, and the music is large
LEFT_OUT = ('adventure/', 'music/', 'quest/world/', 'quest/duels/', 'quest/challenges/', 'tutorial/', 'cardsfolder/')
os.makedirs(out, exist_ok=True)
FIXED = (1980, 1, 1, 0, 0, 0)


def add(z, name, data, kind):
    z.writestr(zipfile.ZipInfo(name, FIXED), data, kind)


def files(top):
    for d, dirs, names in os.walk(top):
        dirs.sort()
        for n in sorted(names):
            full = os.path.join(d, n)
            yield full, os.path.relpath(full, top).replace(os.sep, '/')


SERVICE = 'META-INF/services/org.tinylog.provider.LoggingProvider'
with zipfile.ZipFile(jar) as old, zipfile.ZipFile(os.path.join(out, 'new.jar'), 'w') as new:
    for e in old.infolist():
        # The page's own files are served beside the jar
        if not e.filename.startswith('web/js/') and e.filename != SERVICE:
            new.writestr(e, old.read(e), e.compress_type)
    new.writestr(SERVICE, 'forge.web.PageLoggingProvider\n')



def named(file, start, end):
    """Gives a file a name that changes with its contents, so a browser never mixes an old copy with a new one."""
    digest = hashlib.sha256(open(file, 'rb').read()).hexdigest()[:16]
    os.rename(file, os.path.join(out, f'{start}-{digest}{end}'))
    return digest


jar_name = f"forge-{named(os.path.join(out, 'new.jar'), 'forge', '.jar')}.jar"
cards = os.path.join(out, 'cards.tmp')
with zipfile.ZipFile(cards, 'w') as z:
    for full, name in files(f'{RES}/cardsfolder'):
        if name.endswith('.txt'):
            add(z, name, open(full, 'rb').read(), zipfile.ZIP_DEFLATED)
count = 2
with zipfile.ZipFile(os.path.join(out, 'data.zip'), 'w') as z:
    for full, name in files(RES):
        language = name.startswith('languages/') and not name.startswith('languages/en-US')
        if name.startswith(LEFT_OUT) or name.endswith('.xcf') or language:
            continue
        add(z, 'res/' + name, open(full, 'rb').read(), zipfile.ZIP_DEFLATED)
        count += 1
    add(z, 'res/cardsfolder/cardsfolder.zip', open(cards, 'rb').read(), zipfile.ZIP_STORED)
    add(z, 'LICENSE.txt', open('LICENSE', 'rb').read(), zipfile.ZIP_DEFLATED)
os.remove(cards)
version = named(os.path.join(out, 'data.zip'), 'data', '.zip')
with zipfile.ZipFile(jar) as z:
    for n in z.namelist():
        if n.startswith('web/') and not n.endswith('/') and n != 'web/index.html':
            to = os.path.join(out, n[4:])
            os.makedirs(os.path.dirname(to), exist_ok=True)
            open(to, 'wb').write(z.read(n))
    page = z.read('web/index.html').decode()
page = page.replace('<base href="/">', '<base href="./">').replace(' crossorigin="use-credentials"', '')
page, n = re.subn(r'<script type="module" src="js/app\.js"></script>\n', f'<script>window.MYFORGE = {{ data: "{version}", jar: "{jar_name}", files: {count} }};</script>\n<script type="module" src="boot.js?v={jar_name}"></script>\n', page)
page, m = re.subn(r'<link rel="preload" href="/text"[^>]*>\n', '', page)
assert n == 1 and m == 1, 'index.html has changed'
page = page.replace('<title>Forge</title>', '<title>MyForge</title>').replace('</body>', open(os.path.join(here, 'extra.html')).read() + '</body>')
open(os.path.join(out, 'index.html'), 'w').write(page)
for n in ('boot.js', 'engine.js', 'sw.js'):
    shutil.copy(os.path.join(here, n), out)
open(os.path.join(out, '.nojekyll'), 'w').close()
size = sum(os.path.getsize(f) for f, _ in files(out))
print(f'{count} game files, data {version}, site {size >> 20} MB')
