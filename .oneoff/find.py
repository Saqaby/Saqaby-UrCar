import json,re,time,urllib.parse,urllib.request,xml.etree.ElementTree as ET
get=lambda u:urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'Mozilla/5.0'}),timeout=50).read()
for i in ET.fromstring(get('https://anchor.fm/s/28051c0c/podcast/rss')).find('channel').findall('item'):
    t=i.findtext('title') or ''; d=i.findtext('description') or ''
    if re.search('نواف|السالم|قصة (آدم|نوح|إبراهيم|موسى|يوسف|هود|صالح)|الأنبياء',t) or 'نواف السالم' in d: print('M|',t[:120],'|',(i.findtext('pubDate') or '')[5:16])
seen=set()
for q in ['نواف السالم','الشيخ نواف السالم','قصص الأنبياء نواف السالم','نواف السالم قصص الأنبياء','قصص الأنبياء']:
    for ent in ('podcast','podcastEpisode'):
        try: r=json.loads(get('https://itunes.apple.com/search?'+urllib.parse.urlencode(dict(term=q,media='podcast',entity=ent,country='SA',limit=100))))['results']
        except Exception as e: print('X|',q,ent,e); continue
        for x in r:
            n=' | '.join(str(x.get(k,'')) for k in ('trackName','collectionName','artistName')); k=(ent,x.get('trackId'))
            if k in seen: continue
            seen.add(k)
            if 'نواف' in n or 'السالم' in n or 'نواف السالم' in str(x.get('description','')) or (ent=='podcast' and 'الأنبياء' in n): print('A|',ent,x.get('collectionId'),n[:150],'|',x.get('trackCount'),x.get('releaseDate','')[:10],x.get('feedUrl'))
        time.sleep(2)
for q in ['نواف السالم','قصص الأنبياء السالم']:
    try:
        for x in json.loads(get('https://archive.org/advancedsearch.php?'+urllib.parse.urlencode({'q':'(title:(%s) OR creator:(%s)) AND mediatype:(audio OR movies)'%(q,q),'rows':40,'output':'json'})+'&fl[]=identifier&fl[]=title&fl[]=creator'))['response']['docs']: print('R|',x)
    except Exception as e: print('X|archive',e)
