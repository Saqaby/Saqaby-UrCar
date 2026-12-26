"""One-off: every title of «مُنصِت» (its series), and a second search of Apple's directory."""
import json,re,time,sys,urllib.parse,urllib.request,xml.etree.ElementTree as ET
from collections import Counter
UA={'User-Agent':'Mozilla/5.0 UrCar'}; get=lambda u:urllib.request.urlopen(urllib.request.Request(u,headers=UA),timeout=60).read()
if sys.argv[1]=='titles':
    T=[(i.findtext('title') or '').strip() for i in ET.fromstring(get('https://anchor.fm/s/28051c0c/podcast/rss')).find('channel').findall('item')]
    k=lambda t:re.sub(r'[\d٠-٩()\[\]#.:-]+',' ',t); C=Counter(tuple(sorted(x.strip() for x in k(t).split('|') if x.strip())[:3]) for t in T)
    W=Counter(x.strip() for t in T for x in set(k(t).split('|')) if len(x.strip())>3)
    for w,n in W.most_common(260):
        if n>=4: print('T|',n,'|',re.sub(r'\s+',' ',w))
else:
    Q="قصص التاريخ الإسلامي;أشعار العرب;روائع الشعر العربي;قصائد فصيحة;ديوان العرب;شعراء العرب;قصص العلماء;قصص الصالحين;ألف قصة وقصة;صلاح الدين الأيوبي;خالد بن الوليد;تاريخ الخلفاء;صفة الصفوة;الرحيق المختوم;مواقف وعبر;أخلاق العرب;حكم وأمثال;قصص نبطية;سيرة عمر بن الخطاب;التابعين;سير وتراجم;رحلة عالم;تاريخ الدولة العباسية;تاريخ الدولة الأموية;نحو وصرف;أخطاء لغوية;الفصحى;كتاب العقد الفريد;أدب الدنيا والدين;الأدب المفرد;أحاديث نبوية قصيرة;قصص الحديث;القصص النبوي;فقه يومي;أحكام الصلاة;فقه السفر;تاريخ الجزيرة العربية;تاريخ الدولة السعودية;مكة المكرمة تاريخ;المدينة المنورة;الحضارة الإسلامية;علماء المسلمين;الإمام أحمد بن حنبل;الأئمة الأربعة;قراءة صوتية كتاب إسلامي;دارة الملك عبدالعزيز;رحلة الحج;غريب القرآن;أسباب النزول;الطفل المسلم".split(';'); seen=set()
    for q in Q:
        try: r=json.loads(get('https://itunes.apple.com/search?'+urllib.parse.urlencode(dict(term=q,media='podcast',entity='podcast',country='SA',limit=30))))['results']
        except Exception as e: print('fail',q,e); time.sleep(20); continue
        for x in r:
            i=x['collectionId']; nm=x.get('collectionName','')+' | '+x.get('artistName','')
            if i in seen or x.get('trackCount',0)<10 or not x.get('feedUrl') or not re.search('[\u0600-\u06ff]',nm) or re.search('العلم النافع|راتب|Tafsir',nm): continue
            seen.add(i); print('S|',i,'|',nm[:90],'|',x['trackCount'],'|',x.get('releaseDate','')[:7],'|',x['feedUrl'],flush=True)
        time.sleep(3)
