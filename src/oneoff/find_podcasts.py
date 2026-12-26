"""One-off: Arabic podcasts in Apple's public directory, by many words. Prints name | author | episodes | newest | genre | feed."""
import json,time,urllib.parse,urllib.request
T="""السيرة النبوية;شمائل النبي;صحابة;سير أعلام النبلاء;سير الصحابة;سير العلماء;أعلام المسلمين;تاريخ إسلامي;التاريخ الإسلامي;البداية والنهاية;قصص الأنبياء;قصص القرآن;أدب عربي;الأدب العربي;شعر عربي;شعر فصيح;المعلقات;المتنبي;قصص العرب;نوادر العرب;أخبار العرب;البيان والتبيين;لغة عربية;اللغة العربية;نحو;بلاغة;لطائف لغوية;فقه;الفقه الميسر;فقه العبادات;فقه المعاملات;فتاوى;نور على الدرب;زاد المستقنع;عمدة الأحكام;بلوغ المرام;رياض الصالحين;الأربعون النووية;صحيح البخاري;صحيح مسلم;شرح الحديث;حديث نبوي;جوامع الكلم;تفسير القرآن;تفسير السعدي;تفسير ابن كثير;تدبر القرآن;أسماء الله الحسنى;عقيدة;كتاب التوحيد;ابن باز;ابن عثيمين;صالح الفوزان;عبدالرزاق البدر;سعد الخثلان;صالح العصيمي;عثمان الخميس;سعد الشثري;صالح المغامسي;خالد السبت;سليمان الرحيلي;محمد المختار الشنقيطي;عبدالكريم الخضير;علي الطنطاوي;ابن القيم;ابن تيمية;كتاب مسموع;كتب مسموعة تراث;كتب صوتية إسلامية;قراءة كتاب;صيد الخاطر;مدارج السالكين;زاد المعاد;الداء والدواء;تراث;مجالس العلم;دروس علمية;محاضرات إسلامية;خطب الحرم;خطبة الجمعة;تزكية;رقائق;آداب إسلامية;تربية الأبناء;الأسرة المسلمة;طلب العلم;تراجم;رحلات ابن بطوطة;الأندلس;غزوات;الخلفاء الراشدون;عمر بن عبدالعزيز;أمهات المؤمنين;نساء صالحات;قصص التابعين;أثر;بودكاست بدون موسيقى;بدون موسيقى;إذاعة القرآن الكريم;الدرر السنية;إسلام ويب;طريق الإسلام;منصت;تاريخ السعودية;سواليف تاريخ;حكايات تاريخية;أمثال العرب;كليلة ودمنة;الجاحظ;مقامات الحريري;فوائد;أذكار""".split(';')
seen={}
for t in T:
    for c in ('SA',):
        if c!='SA' and len(t)<0: continue
        u='https://itunes.apple.com/search?'+urllib.parse.urlencode(dict(term=t,media='podcast',entity='podcast',country=c,limit=40 if c=='SA' else 15,lang='ar_sa'))
        for k in range(4):
            try: r=json.load(urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'podcast-search/1.0'}),timeout=20))['results']; break
            except Exception as e: r=[]; time.sleep(15)
        for x in r:
            i=x['collectionId']
            if i in seen: seen[i][1].add(t); continue
            seen[i]=[x,{t}]
        time.sleep(3)
        if c=='SA' : pass
L=[]
for x,h in seen.values():
    n=x.get('collectionName','')
    if not x.get('feedUrl') or x.get('trackCount',0)<8 or not any('\u0600'<=ch<='\u06ff' for ch in n+x.get('artistName','')): continue
    L.append((len(h),x))
L.sort(key=lambda q:-q[0])
for h,x in L: print('P|',h,'|',x['collectionId'],'|',x['collectionName'][:70],'|',x['artistName'][:50],'|',x['trackCount'],'|',x.get('releaseDate','')[:10],'|',x.get('primaryGenreName'),'|',x['feedUrl'],flush=True)
print('total',len(seen),len(L))
