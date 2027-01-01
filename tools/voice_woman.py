"""Speaks every phrase with a Supertonic 3 voice. Usage: voice_woman.py <model folder> <voice> [limit]
Plain text without vowels: the model reads that best. "I" in the past tense keeps its mark, or it could be read as "she". Words in first_vowel.json keep their first vowel:
without it the model guesses a wrong one ("khabz" for khubz)."""
import sys,json,re,time,pathlib
from concurrent.futures import ProcessPoolExecutor
ROOT=pathlib.Path(__file__).resolve().parent; OUT=ROOT.parent/'src/main/resources/assets/ustadh'
FIRST=json.load(open(ROOT/'first_vowel.json',encoding='utf8'))
def mark(w):
    for a in('','ال'):
        if w.startswith(a) and w[len(a):] in FIRST: n=len(a)+1; return w[:n]+FIRST[w[len(a):]]+w[n:]
    return w
def written(t):
    w=t.split(' '); first=w[0]
    w=[re.sub('[\u064b-\u0652]','',x) for x in w]
    if first.endswith('\u0652\u062a\u064f'): w[0]+='\u064f'
    return ' '.join('مُتُ' if x=='مت' else mark(x) for x in w)
SPEED={'wn':.9,'ws':.62}
def work(a):
    import numpy as np,soundfile as sf
    sys.path.insert(0,str(ROOT)); from super import Super
    model,voice,chunk=a; v=Super(model,2); bad=[]
    for pid,t in chunk:
        for d,speed in SPEED.items():
            f=OUT/'sounds'/d/(pid+'.ogg')
            if f.exists(): continue
            x=v.say(written(t)+'.',voice,speed); on=np.flatnonzero(abs(x)>.012*abs(x).max()); r=v.rate
            x=x[max(0,on[0]-r//20):on[-1]+r//7]; f.parent.mkdir(parents=True,exist_ok=True); tmp=f.with_suffix('.tmp')
            sf.write(tmp,x*(.85/abs(x).max()),r,format='OGG',subtype='VORBIS'); tmp.replace(f)
            if not .5<len(x)/r<9: bad.append((pid,d,round(len(x)/r,2)))
    return bad
if __name__=='__main__':
    ps=list(json.load(open(ROOT/'vowelled.json',encoding='utf8')).items())
    if len(sys.argv)>3: ps=ps[::max(1,len(ps)//int(sys.argv[3]))]
    t=time.time(); N=6
    with ProcessPoolExecutor(N) as ex: bad=sum(ex.map(work,[(sys.argv[1],sys.argv[2],ps[i::N]) for i in range(N)]),[])
    print(len(ps),'phrases in',round(time.time()-t),'s; suspicious:',bad)
