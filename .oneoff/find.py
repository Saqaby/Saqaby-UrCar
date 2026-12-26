import json,re,urllib.request,urllib.parse,xml.etree.ElementTree as ET
from concurrent.futures import ThreadPoolExecutor
def get(u,h={}): return urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'Mozilla/5.0',**h}),timeout=40).read()
def feed(u,only=''):
    try:
        ch=ET.fromstring(get(u)).find('channel'); I=ch.findall('item'); print('F|',u,ch.findtext('title'),len(I))
        for i in I:
            t=i.findtext('title') or ''; e=i.find('enclosure')
            if re.search(only,t): print('  E|',t[:110],'|',i.findtext('{http://www.itunes.com/dtds/podcast-1.0.dtd}duration'),'|',(i.findtext('pubDate') or '')[5:16],'|',e.get('url') if e is not None else None)
    except Exception as x: print('X|',u,x)
try:
    h=get('https://soundcloud.com/user-287184637').decode('utf8','replace'); m=re.search(r'soundcloud://users:(\d+)',h); n=re.search(r'"track_count":(\d+)',h); print('SC',m and m[1],n and n[1])
    if m: feed('https://feeds.soundcloud.com/users/soundcloud:users:%s/sounds.rss'%m[1])
except Exception as x: print('X|sc',x)
feed('https://bofawzi.wordpress.com/feed/')
for k in range(1,9):
    try:
        ch=ET.fromstring(get('https://bofawzi.wordpress.com/?feed=rss2&s='+urllib.parse.quote('نواف السالم')+'&paged=%d'%k)).find('channel')
        for i in ch.findall('item'):
            t=i.findtext('title') or ''; b=i.findtext('{http://purl.org/rss/1.0/modules/content/}encoded') or ''
            if 'نبي' in t+b or 'قص' in t: print('B|',t[:100],i.findtext('link'),len(set(re.findall(r'https?://[^"\'<> ]+\.mp3',b))),sorted(set(re.findall(r'https?://[^"\'<> ]+\.mp3',b)))[:60])
    except Exception as x: print('X|bo',k,x); break
IDS=set('forsanelhaq.com_41 Nawaf_Salem-1_uP_bY_mUSLEm Nawaf_Salem-2_uP_bY_mUSLEm Nawaf_Salem-3_uP_bY_mUSLEm Nawaf_Salem-4_uP_bY_mUSLEm Nawaf_Salem-5_uP_bY_mUSLEm Nawaf_Salem-7_uP_bY_mUSLEm Nawaf_Salem-8_uP_bY_mUSLEm 20240430_20240430_1720 20240222_20240222_1914 20231226_20231226_1140'.split())
for q in ['قصص الأنبياء نواف السالم','قصص الانبياء نواف السالم','الأنبياء السالم','nawaf salem anbiya','nawaf alsalem']:
    try:
        for x in json.loads(get('https://archive.org/advancedsearch.php?'+urllib.parse.urlencode({'q':q+' AND mediatype:(audio OR movies)','rows':30,'output':'json'})+'&fl[]=identifier&fl[]=title'))['response']['docs']: IDS.add(x['identifier']) if re.search('نواف|awaf',str(x)) else 0
    except Exception as x: print('X|as',q,x)
def item(i):
    try: d=json.loads(get('https://archive.org/metadata/'+i))
    except Exception as x: return 'X| '+i+' '+str(x)
    F=[f for f in d.get('files',[]) if f['name'].lower().endswith(('.mp3','.m4a','.mp4')) and f.get('source')=='original']
    N=[f for f in F if re.search('نبي|نبياء|آدم|ادم|نوح|موسى|موسي|عيسى|يوسف|يونس|هود|ابراهيم|إبراهيم|سليمان|داود|أيوب|ايوب|anbi|adam|noo?h|mos|yos|yunus',f['name']+str(f.get('title','')),re.I)]
    return 'R| %s | %s | files %d, prophets %d\n'%(i,str(d.get('metadata',{}).get('title'))[:70],len(F),len(N))+'\n'.join('    %s | %s | %s'%(f['name'][:90],str(f.get('title',''))[:60],f.get('length')) for f in (N or F[:5])[:60])
for r in ThreadPoolExecutor(8).map(item,sorted(IDS)): print(r)
