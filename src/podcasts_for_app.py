"""assets/podcasts.json: the episodes of the podcasts the owner chose (src/podcasts.json), from their public RSS feeds:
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
for s in src['shows']:
    ch = ET.fromstring(get(s['feed'])).find('channel')
    parts = [{'name': p[0], 'episodes': []} for p in s['parts']]
    for it in ch.findall('item'):
        t = (it.findtext('title') or '').strip()
        if not all(m in t for m in s['match']): continue
        enc = it.find('enclosure')
        if enc is None or not enc.get('url'): continue
        which = None
        for i, p in enumerate(s['parts']):
            if re.search(p[1], t): which = i
        if which is None: continue
        when = email.utils.parsedate_to_datetime(it.findtext('pubDate')).timestamp() if it.findtext('pubDate') else 0
        dur = it.findtext('{http://www.itunes.com/dtds/podcast-1.0.dtd}duration') or ''
        url = enc.get('url')
        # Anchor's link redirects to the file on CloudFront (https%3A… inside it): the file's own link, the screen's
        # player then has no redirect to follow and can stream it (it fell back to downloading 50 MB first)
        m = re.search(r'/podcast/play/\d+/(https%3A.+)$', url)
        if m: url = urllib.parse.unquote(m.group(1))
        parts[which]['episodes'].append({'id': (it.findtext('guid') or url)[-40:], 'title': t, 'url': url, 'at': int(when), 'dur': dur})
    for p in parts:
        p['episodes'].sort(key=lambda e: e['at'])
        print(s['name'], p['name'], len(p['episodes']), file=sys.stderr)
        if not p['episodes']: raise SystemExit('no episodes in ' + p['name'])
    out['shows'].append({'name': s['name'], 'by': s['by'], 'source': s['source'], 'parts': parts})
json.dump(out, open('android/app/src/main/assets/podcasts.json', 'w'), ensure_ascii=False, separators=(',', ':'))
