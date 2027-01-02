#!/usr/bin/env python3
"""Builds the web page, one self-contained file per language: text.json + style.css + page.js -> docs/. Run it after any change here."""
import json, pathlib, re

HERE = pathlib.Path(__file__).parent
DOCS = HERE.parent / 'docs'
SITE = 'https://benoit-prentout.github.io/remote-for-nad-c338/'
REPO = 'https://github.com/benoit-prentout/remote-for-nad-c338'
VERSION = re.search(r'^appVersion=(.+)$', (HERE.parent / 'gradle.properties').read_text(), re.M).group(1)
FILES = [['android', '.apk'], ['windows', '-windows.msi'], ['mac', '-mac-arm64.dmg'], ['linux', '-linux.deb', '-linux.tar.gz']]  # in the order of "systems" in text.json
TEXT = json.loads((HERE / 'text.json').read_text())
CSS = re.sub(r'\n', '', (HERE / 'style.css').read_text())
JS = (HERE / 'page.js').read_text().strip()
# Right after the button, so that the visitor never sees it change. An iPad says it is a Mac, but has a touch screen.
SYSTEM = '''(b=>{const u=navigator.userAgent,t=JSON.parse(b.dataset.for),n=/iPhone|iPad/.test(u)||/Mac/.test(u)&&navigator.maxTouchPoints>1?4:/Android|CrOS/.test(u)?0:/Windows/.test(u)?1:/Mac/.test(u)?2:/Linux/.test(u)?3:0
b.textContent=t[n][0];b.href=t[n][1]})(document.getElementById('get'))'''

tag = lambda c: 'zh-Hans' if c == 'zh' else c
path = lambda c: '' if c == 'en' else c + '/'
items = lambda v: '<ul>' + ''.join(f'<li>{i}</li>' for i in v) + '</ul>'


def page(c, t):
    up = '' if c == 'en' else '../'
    home = lambda o: (up + path(o)) or './'
    a = lambda url, text: f'<a href="{url}">{text}</a>'
    end = '。' if c == 'zh' else '.'
    app = {
        '@context': 'https://schema.org', '@type': 'SoftwareApplication', 'name': 'Remote for NAD C 338', 'alternateName': ['Remote for NAD amps', 'NAD Open Remote'],
        'description': t['description'], 'url': SITE + path(c), 'image': SITE + 'banner.jpg', 'applicationCategory': 'MultimediaApplication', 'operatingSystem': 'Android 8+, Windows 10+, macOS 13+, Linux', 'softwareVersion': VERSION,
        'downloadUrl': REPO + '/releases/latest', 'sameAs': REPO, 'license': 'https://www.gnu.org/licenses/gpl-3.0.html', 'isAccessibleForFree': True,
        'offers': {'@type': 'Offer', 'price': '0', 'priceCurrency': 'EUR'},
    }
    links = ''.join(f'<a href="{home(o)}" lang="{tag(o)}" hreflang="{tag(o)}"{" aria-current=page" if o == c else ""}>{x["name"]}</a>' for o, x in TEXT.items())
    shot = lambda f, w, h, x: f'<img src="{up}screenshots/{f}.webp" width="{w}" height="{h}" decoding="async" alt="{x}">'
    shots = shot('one-button-per-source', 560, 1206, t['screens'][1]) + f'<figure>{shot("computer", 1200, 695, t["screens"][0])}</figure>' + shot('menu', 560, 1206, t['screens'][2])
    file = lambda f: f'{REPO}/releases/download/v{VERSION}/Remote-for-NAD-C-338-{VERSION}{f}'
    ext = lambda f: '.' + re.sub(r'^-[a-z0-9-]+\.', '', f).lstrip('.')
    rows, button = '', []
    for (name, need, steps), (id, *files) in zip(t['systems'], FILES):
        # One file: the big button downloads it and the page moves to its instructions. Mac and Linux: something to check or to choose first.
        button.append([t['get'].format(name), file(files[0]) if id in ('android', 'windows') else '#' + id])
        rows += (f'<div class="row" id="{id}"><h3>{name}</h3><p>{need}' + (f' <span>{t["untested"]}</span>' if id in ('mac', 'linux') else '') + '</p>'
                 + '<p class="files">' + ''.join(f'<a class="dl" href="{file(f)}" aria-label="{t["get"].format(name)} ({ext(f)})">↓ {ext(f)}</a>' for f in files) + '</p>'
                 + (f'<details><summary>{t["steps"]}</summary><p>{steps}</p></details>' if steps else '') + '</div>')
    button.append([t['download_title'], '#download'])
    data = json.dumps(button, ensure_ascii=False).replace("'", '&#39;')
    features = ''.join(f'<div><h3>{n}</h3><p>{x}</p></div>' for n, x in t['features'])
    links_end = ''.join(a(REPO + p, x[0].upper() + x[1:]) for p, x in zip(['', '/blob/main/PROTOCOL.md', '/issues'], t['source_links']))
    body = f'''<header class="bar"><img src="{up}icon.svg" width="36" height="36" alt=""><b>Remote for NAD C 338</b><nav><a href="#download">{t['nav'][0]}</a><a href="#help">{t['nav'][1]}</a><a href="{REPO}">GitHub</a></nav><details class="lang"><summary>{t['name']}</summary><div>{links}</div></details></header>
<main>
<div class="top"><h1>{t['headline']}</h1><p>{t['intro']}</p><p class="cta"><a class="go" id="get" data-for='{data}' href="{button[0][1]}">{button[0][0]}</a><a href="#download">{t['other']}</a></p></div>
<script>{SYSTEM}</script>
<div class="shots">{shots}</div>
<section class="four" aria-label="{t['features_title']}">{features}</section>
<section id="download"><h2>{t['download_title']}</h2>{rows}<p class="dim">{t['note']} {t['app_languages']} {t['no_ios']}</p></section>
<section id="help"><h2>{t['nav'][1]}</h2><details class="row"><summary>{t['lost_title']}</summary>{items(t['lost'])}</details><details class="row"><summary>{t['amp_title']}</summary><p>{t['amp']} {a(REPO + '/issues/new?template=amp-report.yml', t['amp_link'])}{end}</p></details></section>
<footer><p class="star">{t['star_title']} <a class="dl" href="{REPO}">★ {t['star_button']}</a></p><p class="links">{links_end}</p><p>{t['license']} {t['legal']}</p></footer>
</main>'''
    body = re.sub(r'\b(NAD )?C 3([23])8', lambda m: m.group().replace(' ', '&nbsp;'), body)
    alternates = ''.join(f'<link rel="alternate" hreflang="{tag(o)}" href="{SITE + path(o)}">\n' for o in TEXT)
    return f'''<!DOCTYPE html>
<html lang="{tag(c)}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{t['title']}</title>
<meta name="description" content="{t['description']}">
<meta name="theme-color" content="#2e2f33">
<link rel="canonical" href="{SITE + path(c)}">
{alternates}<link rel="alternate" hreflang="x-default" href="{SITE}">
<link rel="icon" href="{up}icon.svg">
<meta property="og:type" content="website">
<meta property="og:title" content="{t['title']}">
<meta property="og:description" content="{t['description']}">
<meta property="og:url" content="{SITE + path(c)}">
<meta property="og:image" content="{SITE}banner.jpg">
<meta name="twitter:card" content="summary_large_image">
<style>{CSS}</style>
<script type="application/ld+json">{json.dumps(app, ensure_ascii=False)}</script>
</head>
<body>
{body}
<script>{JS}</script>
</body>
</html>
'''


for c, t in TEXT.items():
    (DOCS / path(c)).mkdir(exist_ok=True)
    (DOCS / path(c) / 'index.html').write_text(page(c, t))
(DOCS / 'sitemap.xml').write_text('<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
                                 + ''.join(f'<url><loc>{SITE + path(c)}</loc></url>\n' for c in TEXT) + '</urlset>\n')
