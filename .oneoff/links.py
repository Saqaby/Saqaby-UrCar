import json,urllib.request
from concurrent.futures import ThreadPoolExecutor
d=json.load(open('android/app/src/main/assets/podcasts.json'))
def t(a):
    n,u=a
    try:
        r=urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'Mozilla/5.0 UrCar','Range':'bytes=0-999'}),timeout=40); return n,r.status,r.headers.get('Content-Type'),r.headers.get('Content-Range'),r.url[:90],u[:70]
    except Exception as e: return n,'BAD',str(e),u[:140]
Q=[]
for s in d['shows']:
    E=[e['url'] for p in s['parts'] for e in p['episodes']]; Q+=[(s['name'],E[i*(len(E)-1)//5]) for i in range(6)]
for r in ThreadPoolExecutor(16).map(t,Q): print('LINK',*r)
