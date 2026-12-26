"""One-off: is each candidate's feed alive, what does it hold, and is there music in samples of its sound (YAMNet)?"""
import json,re,urllib.parse,subprocess,sys,urllib.request,xml.etree.ElementTree as ET
import numpy as np, tensorflow as tf, tensorflow_hub as hub, csv
from concurrent.futures import ThreadPoolExecutor
k,n=int(sys.argv[1]),int(sys.argv[2]); L=json.load(open('src/oneoff/candidates.json'))[k::n]
Y=hub.load('https://tfhub.dev/google/yamnet/1'); C=[r['display_name'] for r in csv.DictReader(open(Y.class_map_path().numpy().decode()))]
M=C.index('Music'); SP=C.index('Speech'); I='{http://www.itunes.com/dtds/podcast-1.0.dtd}'; UA='Mozilla/5.0 UrCar'
def pcm(src,a,d,neg=False):
    c=['ffmpeg','-v','error','-user_agent',UA] if src.startswith('http') else ['ffmpeg','-v','error']
    c+=(['-ss',str(a)] if a else [])+['-i',src,'-t',str(d),'-ac','1','-ar','16000','-f','f32le','-']
    try: return np.frombuffer(subprocess.run(c,capture_output=True,timeout=40).stdout,np.float32)
    except Exception: return np.zeros(0,np.float32)
def score(w):
    if len(w)<16000*3: return None
    s=Y(w)[0].numpy(); top=[C[i] for i in s.mean(0).argsort()[::-1][:4]]
    return round(float((s[:,M]>.3).mean()),2), round(float(s[:,M].max()),2), top
def length(u):
    try: return float(subprocess.run(['ffprobe','-v','error','-user_agent',UA,'-show_entries','format=duration','-of','csv=p=0',u],capture_output=True,timeout=25,text=True).stdout)
    except Exception: return 0
if k==0:   # the detector itself: a synthetic tune must be called music
    t=np.arange(16000*12)/16000; f=np.array([262,330,392,523])[(t*3).astype(int)%4]
    print('CONTROL tune',score((.3*np.sin(2*np.pi*f*t)*np.exp(-3*((t*3)%1))).astype(np.float32)))
for i,name,feed,many,*only in L:
    try:
        if feed.startswith('itunes:'): feed=json.load(urllib.request.urlopen('https://itunes.apple.com/lookup?id='+feed[7:],timeout=60))['results'][0]['feedUrl']; print('feed',feed)
        if feed.startswith('archive:'):
            it=feed[8:]; F=json.load(urllib.request.urlopen('https://archive.org/metadata/'+it,timeout=60))['files']; ch=ET.Element('channel')
            for f in sorted(x['name'] for x in F if x['name'].endswith('.mp3')):
                e=ET.SubElement(ch,'item'); ET.SubElement(e,'title').text=f; ET.SubElement(e,'enclosure',url='https://archive.org/download/'+it+'/'+urllib.parse.quote(f))
        else: ch=ET.fromstring(urllib.request.urlopen(urllib.request.Request(feed,headers={'User-Agent':UA}),timeout=60).read()).find('channel')
        E=[(x.findtext('title') or '',x.find('enclosure').get('url'),x.findtext(I+'duration') or '',(x.findtext('pubDate') or '')[:16]) for x in ch.findall('item') if x.find('enclosure') is not None]
        if only: E=[x for x in E if re.search(only[0],x[0])]
        ds=re.sub(r'<[^>]+>|\s+',' ',ch.findtext('description') or '')[:420]
        print('\n##',i,name,'|',len(E),'episodes\n   about:',ds)
        if not E: continue
        for j in range(min(len(E),40)) if only else sorted({0,1,2,len(E)//2,len(E)//2+1,len(E)-2,len(E)-1}):
            if 0<=j<len(E): print('   -',E[j][0][:90],'|',E[j][2],'|',E[j][3])
        pick=sorted({(len(E)-1)*q//(many-1) for q in range(many)})
        def one(j):
            u=E[j][1]; D=length(u); return j,D,[pcm(u,0,60),pcm(u,D/2,40) if D>150 else np.zeros(0),pcm(u,max(0,D-45),45) if D>150 else np.zeros(0)]
        with ThreadPoolExecutor(6) as X: R=list(X.map(one,pick))
        for j,D,P in R: print('   ♪',j,'%d min'%(D/60),[score(np.asarray(p,np.float32)) for p in P],E[j][1].split('/')[2],E[j][1][:5])
    except Exception as e: print('\n##',i,name,'FAILED',repr(e)[:160])
    sys.stdout.flush()
