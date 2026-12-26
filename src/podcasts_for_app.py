"""assets/podcasts.json: the episodes of the podcasts the owner chose (src/podcasts.json), from their public RSS feeds,
or from an archive.org item (its «download» links; the screen streams them from the file's own server):
each part's episodes in the order they were published, with the feed's own audio links (played from there; nothing of
the sound is copied). A part is told by its title: the last pattern of «parts» that matches wins (so «3 في المدينة»
goes to the third part, not the second)."""
import json, re, sys, urllib.request, urllib.parse, email.utils
import xml.etree.ElementTree as ET

def get(url):
    req = urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0 UrCar'})
    return urllib.request.urlopen(req, timeout=120).read()

src = json.load(open('src/podcasts.json'))
out = {'shows': []}
def archive(s):
    """An archive.org item of numbered episodes («001_.mp3», titled «001_ مولد الرسول …»): in parts of «per»."""
    d = json.loads(get('https://archive.org/metadata/' + s['archive']))
    fs = sorted((f for f in d['files'] if f['name'].lower().endswith('.mp3') and f.get('source') == 'original'), key=lambda f: f['name'])
    eps = []
    if 'files' in s:   # some of the item's files, chosen by the number their names begin with, in this order and by these titles
        for i, (k, title) in enumerate(s['files']):
            f = [f for f in fs if re.match(k + r'\D', f['name'])]
            if len(f) != 1: raise SystemExit('%d files begin with %s in %s' % (len(f), k, s['archive']))
            f = f[0]; sec = int(float(f.get('length') or 0))
            eps.append({'id': '%s-%s' % (s['id'], k), 'n': i + 1, 'title': title, 'url': 'https://archive.org/download/%s/%s' % (s['archive'], urllib.parse.quote(f['name'])),
                        'at': i + 1, 'dur': '%d:%02d' % (sec // 60, sec % 60) if sec else ''})
        fs = []
    for f in fs:
        m = re.match(r'(\d+)', f['name'])
        if not m: continue
        n = int(m.group(1))
        t = re.sub(r'^\d+[_\s.-]*', '', f.get('title') or '').strip() or 'الحلقة %d' % n
        m = re.match(r'ح(\d+)(?:-(\d+))?\s*(.*)$', t)   # «ح119-142 كتاب الطهارة»: the book first, then its hadiths' numbers
        if m: t = '، '.join(x for x in (re.sub(r' \+ ?', ' و', m.group(3)), 'الأحاديث %s–%s' % m.group(1, 2) if m.group(2) else '' if m.group(3) else 'الحديث ' + m.group(1)) if x)
        sec = int(float(f.get('length') or 0))
        eps.append({'id': '%s-%03d' % (s['id'], n), 'n': n, 'title': t, 'url': 'https://archive.org/download/%s/%s' % (s['archive'], urllib.parse.quote(f['name'])),
                    'at': n, 'dur': '%d:%02d' % (sec // 60, sec % 60) if sec else ''})
    if len(eps) < 10: raise SystemExit('too few episodes in ' + s['archive'])
    ar = lambda x: str(x).translate(str.maketrans('0123456789', '٠١٢٣٤٥٦٧٨٩'))
    per = s.get('per', 100)
    parts = [{'name': ar(eps[i]['n']) + '–' + ar(eps[min(i + per, len(eps)) - 1]['n']), 'episodes': eps[i:i + per]} for i in range(0, len(eps), per)]
    print(s['name'], len(eps), 'episodes', file=sys.stderr)
    return {'name': s['name'], 'by': s['by'], 'source': s['source'], 'parts': parts}

feeds = {}
def items(url):
    """A feed's episodes, the first first (feeds give the newest first; one whose dates are all the same is in order already)."""
    if url not in feeds:
        its = ET.fromstring(get(url)).find('channel').findall('item')
        at = [email.utils.parsedate_to_datetime(i.findtext('pubDate')).timestamp() for i in its if i.findtext('pubDate')]
        feeds[url] = its[::-1] if at and at[0] > at[-1] else its
    return feeds[url]
def clean(s, t):
    """The show's name and its teacher out of the episode's title (they stand above it), with the marks left between."""
    for c in s['clean']: t = re.sub(c, ' ', t)
    t = re.sub(r'\s+', ' ', t.replace('|', ' ')).strip(' -–:،')
    t = re.sub(r'^\(([^()]*)\)$', r'\1', t)
    return 'الحلقة ' + t if re.fullmatch(r'\d+', t) else t

for s in src['shows']:
    if 'archive' in s: out['shows'].append(archive(s)); continue
    parts = [{'name': p[0], 'episodes': []} for p in s.get('parts', [['', '']])]
    for it in items(s['feed']):
        t = (it.findtext('title') or '').strip()
        if not all(m in t for m in s['match']): continue
        enc = it.find('enclosure')
        if enc is None or not enc.get('url'): continue
        which = None
        for i, p in enumerate(s.get('parts', [['', '']])):
            if re.search(p[1], t): which = i
        if which is None: continue
        when = email.utils.parsedate_to_datetime(it.findtext('pubDate')).timestamp() if it.findtext('pubDate') else 0
        dur = it.findtext('{http://www.itunes.com/dtds/podcast-1.0.dtd}duration') or ''
        url = enc.get('url')
        url = re.sub('^http:', 'https:', url)   # Android refuses a link without TLS (both servers have it)
        # Anchor's link redirects to the file on CloudFront (https%3A… inside it): the file's own link, the screen's
        # player then has no redirect to follow and can stream it (it fell back to downloading 50 MB first)
        m = re.search(r'/podcast/play/\d+/(https%3A.+)$', url)
        if m: url = urllib.parse.unquote(m.group(1))
        # Simplecast's link goes through two trackers (pscrb.fm, podderapp) before its own server: that server's link
        m = re.search(r'/(injector\.simplecastaudio\.com/[^?]+?\.mp3)', url)
        if m: url = 'https://' + m.group(1)
        e = {'id': (it.findtext('guid') or url)[-40:], 'title': t, 'url': url, 'at': int(when), 'dur': dur}
        if s.get('numbered'):   # the feed's own episode numbers (from 0): the order, and «n» from 1; the title kept whole
            e['n'] = int(it.findtext('{http://www.itunes.com/dtds/podcast-1.0.dtd}episode')) + 1; e['at'] = e['n']
        if s.get('order'):   # published in another order than its own: by the number in the title, or in the file's name
            m = re.search(r'\d+', t if s['order'] == 'title' else url.split('?')[0].rsplit('/', 1)[1])
            if not m: raise SystemExit('no number: ' + t + ' ' + url)
            e['at'] = int(m.group())
        if 'clean' in s: e['title'] = clean(s, t) or t
        parts[which]['episodes'].append(e)
    if 'parts' not in s:   # one list, in parts of «per», named by their numbers
        eps = sorted(parts[0]['episodes'], key=lambda e: e['at'])
        if 'clean' in s:
            for i, e in enumerate(eps): e['n'] = i + 1   # goes on counting over the parts, and keeps the title whole
        per = s.get('per', 100)
        ar = lambda x: str(x).translate(str.maketrans('0123456789', '٠١٢٣٤٥٦٧٨٩'))
        parts = [{'name': ar(eps[i].get('n', i + 1)) + '–' + ar(eps[min(i + per, len(eps)) - 1].get('n', min(i + per, len(eps)))), 'episodes': eps[i:i + per]} for i in range(0, len(eps), per)]
    for p in parts:
        p['episodes'].sort(key=lambda e: e['at'])
        if 'clean' in s and 'parts' in s:
            for i, e in enumerate(p['episodes']): e['n'] = i + 1
        print(s['name'], p['name'], len(p['episodes']), file=sys.stderr)
        if not p['episodes']: raise SystemExit('no episodes in ' + p['name'])
    out['shows'].append({'name': s['name'], 'by': s['by'], 'source': s['source'], 'parts': parts})
ids = [e['id'] for s in out['shows'] for p in s['parts'] for e in p['episodes']]
if len(ids) != len(set(ids)): raise SystemExit('the same id twice: ' + str({i for i in ids if ids.count(i) > 1})[:400])
json.dump(out, open('android/app/src/main/assets/podcasts.json', 'w'), ensure_ascii=False, separators=(',', ':'))
