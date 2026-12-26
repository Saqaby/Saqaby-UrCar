"""One-off: is each candidate's feed alive, what does it hold, and is there music in samples of its sound (YAMNet)?"""
import json,re,subprocess,sys,urllib.request,xml.etree.ElementTree as ET
import numpy as np, tensorflow as tf, tensorflow_hub as hub, csv
from concurrent.futures import ThreadPoolExecutor
k,n=int(sys.argv[1]),int(sys.argv[2])
Y=hub.load('https://tfhub.dev/google/yamnet/1'); C=[r['display_name'] for r in csv.DictReader(open(Y.class_map_path().numpy().decode()))]
M=C.index('Music'); SP=C.index('Speech'); I='{http://www.itunes.com/dtds/podcast-1.0.dtd}'; UA='Mozilla/5.0 UrCar'
def pcm(src,a,d,neg=False):
    c=['ffmpeg','-v','error','-user_agent',UA] if src.startswith('http') else ['ffmpeg','-v','error']
    c+=(['-ss',str(a)] if a else [])+['-i',src,'-t',str(d),'-ac','1','-ar','16000','-f','f32le','-']
    try: return np.frombuffer(subprocess.run(c,capture_output=True,timeout=70).stdout,np.float32)
    except Exception: return np.zeros(0,np.float32)
def score(w):
    if len(w)<16000*3: return None
    s=Y(w)[0].numpy(); top=[C[i] for i in s.mean(0).argsort()[::-1][:4]]
    return round(float((s[:,M]>.3).mean()),2), round(float(s[:,M].max()),2), top
def length(u):
    try: return float(subprocess.run(['ffprobe','-v','error','-user_agent',UA,'-show_entries','format=duration','-of','csv=p=0',u],capture_output=True,timeout=50,text=True).stdout)
    except Exception: return 0
if k==0:   # the detector itself: a synthetic tune must be called music
    t=np.arange(16000*12)/16000; f=np.array([262,330,392,523])[(t*3).astype(int)%4]
    print('CONTROL tune',score((.3*np.sin(2*np.pi*f*t)*np.exp(-3*((t*3)%1))).astype(np.float32)))

import urllib.parse
IT='20240222_20240222_1914'
NUM='004 006 008 010 011 012 014 015 016 018 019 021 036 038 041 023 025 028 031 048 034 075 047 045 043 044 046 017 027 029 037 039 078'.split()
fs=[f for f in json.loads(urllib.request.urlopen('https://archive.org/metadata/'+IT,timeout=60).read())['files'] if f.get('source')=='original']
if k==0:
    for f in fs: print('N|',f['name'][:130],'|',f.get('length'),'|',f.get('size'))
W=[f for x in NUM for f in fs if f['name'].startswith(x) and f['name'].endswith('.mp3')][k::n]
def one(f):
    u='https://archive.org/download/%s/%s'%(IT,urllib.parse.quote(f['name'])); D=float(f.get('length') or 0)
    try: r=urllib.request.urlopen(urllib.request.Request(u,headers={'Range':'bytes=0-999','User-Agent':UA}),timeout=50); st='%d %s'%(r.status,r.headers.get('Content-Type'))
    except Exception as e: st=repr(e)[:80]
    return f,D,st,[pcm(u,0,60),pcm(u,D/2,40),pcm(u,max(0,D-45),45)]
with ThreadPoolExecutor(5) as X:
    for f,D,st,P in X.map(one,W): print('T|',f['name'][:75],'|',round(D/60),'min |',st,'|',[score(np.asarray(p,np.float32)) for p in P])
