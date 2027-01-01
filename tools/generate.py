"""Builds phrases.json + the id map from words.txt / events.txt. Usage: generate.py <minecraft client jar>"""
import unicodedata, sys, json, zipfile, fnmatch, re, pathlib
ROOT=pathlib.Path(__file__).resolve().parent; OUT=ROOT.parent/'src/main/resources/assets/ustadh'
FATHA,DAMMA,KASRA,SUKUN,SHADDA='\u064e','\u064f','\u0650','\u0652','\u0651'
TF,TD,TK='\u064b','\u064c','\u064d'
SUN=set('تثدذرزسشصضطظلن')
LAT=dict(zip('بتثجحخدذرزسشصضطظعغفقكلمنهوي',"b t th j ḥ kh d dh r z s sh ṣ ḍ ṭ ẓ ʿ gh f q k l m n h w y".split()))
LAT.update({c:'ʾ' for c in 'ءأإؤئ'})

DIPTOTE={'بَطَاطِس'}
def fix(s): return re.sub('(['+FATHA+DAMMA+KASRA+TF+TD+TK+'])'+SHADDA,SHADDA+r'\1',s)
def al(w):
    w=w.replace(TF+'ى',FATHA+'ى').replace(TF+'ا',FATHA+'ا')
    return 'ال'+w[0]+SHADDA+w[1:] if w[0] in SUN else 'ال'+SUKUN+w
def noun(spec,definite,case=DAMMA):
    spec=fix(spec); groups=[g.split('+') for g in spec.split(' ')]; out=[]; n=len(groups)
    for gi,g in enumerate(groups):
        for i,w in enumerate(g):
            last=gi==n-1 and i==len(g)-1; construct=i<len(g)-1
            if definite and not construct: w=al(w)
            if not last:
                c=KASRA if i>0 else case
                if w[-1] in 'اى': c=''
                elif not construct and not definite and w not in DIPTOTE: c={DAMMA:TD,KASRA:TK,FATHA:TF}[c]
                if w.endswith(SHADDA) or c: w+=c
            out.append(w)
    return ' '.join(out)

MARKS=FATHA+DAMMA+KASRA+SUKUN+SHADDA+TF+TD+TK
IPA=dict(zip('بتثجحخدذرزسشصضطظعغفقكلمنهويءأإؤئ','b t θ dʒ ħ χ d ð r z s ʃ s̪ dˤ t̪ ðˤ ʕ ɣ f q k l m n h w j ʔ ʔ ʔ ʔ ʔ'.split()))
VOW={FATHA:('a',''),DAMMA:('u',''),KASRA:('i',''),TF:('a','ن'),TD:('u','ن'),TK:('i','ن')}
def parse(w):
    """word -> (article consonant or '', [sounds]); consonants are Arabic letters, vowels are a/i/u or aa/ii/uu"""
    art=''; out=[]; i=0; prev=''
    if w.startswith('ال'):
        w=w[2:].lstrip(SUKUN); j=1
        while j<len(w) and w[j] in MARKS: j+=1
        if w[0] in SUN and SHADDA in w[1:j]: art=w[0]; w=w[0]+w[1:j].replace(SHADDA,'')+w[j:]
        else: art='ل'
    while i<len(w):
        c=w[i]; m=''; i+=1
        while i<len(w) and w[i] in MARKS: m+=w[i]; i+=1
        if c=='آ': out+=['ء','aa']; prev=''; continue
        if c in 'اى':
            if TF in m or prev==TF or prev==FATHA: 
                while out[-1]=='ن' and prev==TF: out.pop()
                if out[-1]=='a': out[-1]='aa'
            prev='L'; continue
        if c=='و' and not m and prev==DAMMA: out[-1]='uu'; prev='L'; continue
        if c=='ي' and not m and prev==KASRA: out[-1]='ii'; prev='L'; continue
        if c=='ة':
            if not m:
                if prev=='L': out.append('ه')
                continue
            c='ت'
        out+=[c]*(2 if SHADDA in m else 1)
        v=next((x for x in m if x in VOW),'')
        if v: out.append(VOW[v][0]); out+=list(VOW[v][1])
        prev=v or c
        if v in(TD,TK): prev='n'
    if out[-3:]==['i','ي','ي']: out[-3:]=['ii']
    return art,out
SPECIAL={'هَذَا':['ه','aa','ذ','aa'],'هَذِهِ':['ه','aa','ذ','i','ه','i']}
V='a i u aa ii uu'.split()
def translit(text):
    words=[]; lat={'aa':'ā','ii':'ī','uu':'ū','a':'a','i':'i','u':'u'}
    for w in text.split(' '):
        art,s=('',SPECIAL[w]) if w in SPECIAL else parse(w)
        o=''.join(lat.get(x) or LAT[x] for x in (s[1:] if LAT.get(s[0])=='ʾ' else s))
        if art: o=('' if words and words[-1][-1] in 'aiuāīū' else 'a')+LAT[art]+'-'+o
        words.append(o)
    return ' '.join(words)
def ipa(text):
    words=[]
    for w in text.split(' '):
        art,s=('',SPECIAL[w]) if w in SPECIAL else parse(w)
        vs=[i for i,x in enumerate(s) if x in V]; heavy=lambda k:len(s[vs[k]])==2 or (vs[k+1] if k+1<len(vs) else len(s)+1)-vs[k]>2
        n=len(vs); tail=len(s)-1-vs[-1]
        if n==1 or tail>=2 or (tail==1 and len(s[vs[-1]])==2): k=n-1
        elif n==2 or heavy(n-2): k=n-2
        else: k=n-3
        o=''
        for i,x in enumerate(s):
            if x in V: o+=('ˈ' if i==vs[k] else '')+x[0]+('ː' if len(x)==2 else '')
            elif x in 'وي' and i and s[i-1]=='a' and (i+1==len(s) or s[i+1] not in V+[x]): o+={'و':'u','ي':'i'}[x]
            else: o+=IPA[x]
        if art:
            if words and words[-1].rstrip('ː')[-1] in 'aiu': words[-1]=words[-1].rstrip('ː')+IPA[art]
            else: words.append('ʔa'+IPA[art])
        words.append(o)
    return ' '.join(words)

ASSETS=pathlib.Path(sys.argv[1]).parents[2]/'assets' if len(sys.argv)>1 else None
VERBS={'dig':('أَحْفِرُ','I am digging'),'mine':('أُكَسِّرُ','I am breaking'),'chop':('أَقْطَعُ','I am chopping'),
'pick':('أَقْطِفُ','I am picking'),'place':('أَضَعُ','I am placing'),'plant':('أَزْرَعُ','I am planting'),
'pickup':('أَخَذْتُ','I picked up'),'hold':('أَحْمِلُ','I am holding'),'drop':('رَمَيْتُ','I dropped'),
'use':('أَسْتَخْدِمُ','I am using'),'open':('أَفْتَحُ','I am opening'),'craft':('أَصْنَعُ','I am making'),
'eat':('آكُلُ','I am eating'),'drink':('أَشْرَبُ','I am drinking'),'wear':('أَلْبَسُ','I am wearing'),
'attack':('أُهَاجِمُ','I am attacking'),'kill':('قَتَلْتُ','I killed')}
CRAFT=set('planks stairs slab fence ladder torch lantern candle carpet bookshelf tnt sign banner button lever pressure_plate bricks flower_pot wall glass bread cookie cake pumpkin_pie soup golden_apple iron_ingot gold_ingot copper_ingot steak cooked_mutton cooked_porkchop cooked_chicken cooked_fish baked_potato'.split())
EXTRA={k:v.split() for k,v in {'lapis':'mine place','quartz':'mine place','amethyst':'mine place','redstone':'mine place','bone':'place','cake':'place','honey':'mine place',
'melon':'pick place','potato':'pick plant','carrot':'pick plant','beetroot':'pick','berries':'pick plant'}.items()}
def strip(s): return re.sub('[\u064b-\u0652]','',s)
def plain(en): return re.sub('^(a|an) ','',en)

LETTERS='ا alif أَلِف,ب ba بَاء,ت ta تَاء,ث tha ثَاء,ج jim جِيم,ح hha حَاء,خ kha خَاء,د dal دَال,ذ dhal ذَال,ر ra رَاء,ز zay زَاي,س sin سِين,ش shin شِين,ص sad صَاد,ض dad ضَاد,ط tta طَاء,ظ zza ظَاء,ع ayn عَيْن,غ ghayn غَيْن,ف fa فَاء,ق qaf قَاف,ك kaf كَاف,ل lam لَام,م mim مِيم,ن nun نُون,ه ha هَاء,و waw وَاو,ي ya يَاء'
ISOLATED={unicodedata.normalize('NFKC',chr(c)):c for c in range(0xFE8D,0xFEF2) if '<isolated>' in unicodedata.decomposition(chr(c))}
def drawings(phrases,hexes):
    """Pictures of the one-word nouns, joined the way the game draws them"""
    import unicodedata
    forms={}
    for c in range(0xFE80,0xFEFD):
        d=unicodedata.decomposition(chr(c)).split()
        if d: forms[(''.join(chr(int(x,16)) for x in d[1:]),d[0][1:-1])]=chr(c)
    def glyph(c):
        b=hexes[ord(c)]; w=len(b)//4; rows=[bin(int(b[i:i+w//4],16))[2:].zfill(w) for i in range(0,len(b),w//4)]
        xs=[i for i in range(w) if any(r[i]=='1' for r in rows)]; return [r[xs[0]:xs[-1]+1] for r in rows]
    out=[]
    for pid,p in phrases.items():
        word=p['ar'].split(' ',1)[1] if ' ' in p['ar'] else ''
        if not pid.startswith('this.') or ' ' in word or not 2<=len(word)<=6: continue
        parts=[]; i=0
        while i<len(word):
            n=2 if word[i]=='ل' and word[i+1:i+2] in tuple('اأإآ') else 1; parts.append(word[i:i+n]); i+=n
        ends='اأإآٱدذرزوؤةىء'; rows=['']*16; before=False
        for k,c in enumerate(parts):
            after=k+1<len(parts) and c[-1] not in ends and parts[k+1]!='ء'; joined=before and c!='ء'
            form={(0,0):'isolated',(0,1):'initial',(1,0):'final',(1,1):'medial'}[(int(joined),int(after))]
            g=glyph(forms[(c,form)]); gap='' if joined or k==0 else '0'
            rows=[g[y]+gap+rows[y] for y in range(16)]; before=after
        ys=[y for y in range(16) if '1' in rows[y]]
        out.append({'id':pid,'ch':word,'name':p['tr'].split(' ',1)[1],'rows':[r.replace('1','#').replace('0','.') for r in rows[ys[0]:ys[-1]+1]]})
    return out
def main(jar):
    speech={}; vowelled={}
    z=zipfile.ZipFile(jar); lang=json.loads(z.read('assets/minecraft/lang/en_us.json'))
    models={re.sub('.*/|\\.json','',n) for n in z.namelist() if n.startswith('assets/minecraft/models/item/')}
    ids={k.split('.')[2] for k in lang if re.match(r'(block|item)\.minecraft\.[^.]+$',k)}|models
    ents={k.split('.')[2] for k in lang if re.match(r'entity\.minecraft\.[^.]+$',k)}
    entries=[]; verbs=None
    for line in (ROOT/'words.txt').read_text('utf8').splitlines():
        if not line or line[0]=='#': continue
        m=re.match(r'\[(\w+)\] (.*)',line)
        if m: sec=m[1]; verbs=m[2].split(); continue
        f=line.split('|')+['']; entries.append((sec,verbs,f[0],f[1],f[2],f[3].split(','),f[4]))
    mats={'wooden':('خَشَبِيّ','wooden'),'stone':('حَجَرِيّ','stone'),'iron':('حَدِيدِيّ','iron'),'golden':('ذَهَبِيّ','golden'),'diamond':('مَاسِيّ','diamond'),'leather':('جِلْدِيّ','leather'),'':None}
    gear={'sword':('سَيْف','a','sword'),'pickaxe':('مِعْوَل','a','pickaxe'),'axe':('فَأْس','an','axe'),'shovel':('مِجْرَفَة','a','shovel'),'hoe':('مِعْزَقَة','a','hoe'),
          'helmet':('خُوذَة','a','helmet'),'chestplate':('دِرْع','a','chestplate'),'leggings':('سِرْوَال','','trousers'),'boots':('حِذَاء','','shoes')}
    for gk,(ar,art,en) in gear.items():
        armour=gk in('helmet','chestplate','leggings','boots'); fem=ar.endswith('ة') or gk=='axe'
        for mk,mv in mats.items():
            if (mk=='leather' and not armour) or (mk in('wooden','stone') and armour): continue
            full=ar+((' '+mv[0]+(FATHA+'ة' if fem else '')) if mv else '')
            e=(mv[1]+' ' if mv else '')+en
            if art: e=('an ' if e[0] in 'aeiou' else 'a ')+e
            k=f'{mk}_{gk}' if mk else gk
            pats=[k] if mk else ['netherite_'+gk]+(['chainmail_'+gk] if armour else [])+(['turtle_helmet'] if gk=='helmet' else [])+(['mace'] if gk=='sword' else [])
            entries.append(('gear',['pickup','hold','drop','craft']+(['wear'] if armour else []),k,full,e,pats,('f' if fem else '')+('p' if not art else '')))
    phrases={}; imap={}; emap={}; globs=[]
    def add(i,ar,en,icon,verb):
        ar=fix(ar)
        assert i not in phrases,i
        vowelled[i]=ar
        phrases[i]={'ipa':ipa(ar),'ar':strip(ar),'tr':translit(ar),'en':en,'icon':icon,'verb':verb}
    for sec,vs,key,spec,en,pats,fl in entries:
        mob=sec=='mob'; pool=ents if mob else ids; tgt=emap if mob else imap
        for p in pats:
            if '*' in p: globs.append((p,key)); continue
            if p not in pool: print('UNKNOWN ID',key,p); continue
            if p in tgt: print('DUPLICATE',p,tgt[p],key)
            tgt[p]=key
        cand=[pats[0]+'_spawn_egg',pats[0]] if mob else [key,pats[0]]+[p for p in pats[:1] if '*' not in p]+[pats[0].replace('*',x) for x in('oak','red','white','stone','skeleton','tube','brown','music')]
        cand+=[p for p in pats if '*' not in p]; cand+=sorted(x for p in pats for x in models if fnmatch.fnmatch(x,p))
        cand+={'player':['player_head']}.get(key,[])
        icon=next((c for c in cand if c in models and c not in('wheat_crop',)),None)
        if not icon: print('NO ICON',key); icon='paper'
        fem='f' in fl or spec.split(' ')[0].split('+')[0].endswith('ة')
        bare=plain(en)
        add(f'this.{key}',('هَذِهِ ' if fem else 'هَذَا ')+noun(spec,False),('These are ' if 'p' in fl else 'This is ')+en,icon,'this')
        if sec!='mob': add(f'name.{key}',noun(spec,False).replace(TD,''),bare[0].upper()+bare[1:],icon,'name')  # said when you switch to the item
        for v in list(vs)+EXTRA.get(key,[])+(['craft'] if key in CRAFT and 'craft' not in vs else []):
            if v=='hold': continue  # the name is said instead
            add(f'{v}.{key}',VERBS[v][0]+' '+noun(spec,True,FATHA),VERBS[v][1]+' the '+bare,icon,v)
    for p,key in globs:
        for x in sorted(ids):
            if fnmatch.fnmatch(x,p): imap.setdefault(x,key)
    for line in (ROOT/'events.txt').read_text('utf8').splitlines():
        if line and line[0]!='#':
            i,ar,en,icon=line.split('|'); assert icon in models,icon
            add('event.'+i,ar,en,icon,'event')
    hexes={}; idx=json.load(open(ASSETS/'indexes'/(json.load(open(jar.replace('.jar','.json'),encoding='utf8'))['assetIndex']['id']+'.json')))['objects']
    h=idx['minecraft/font/unifont.zip']['hash']
    uz=zipfile.ZipFile(ASSETS/'objects'/h[:2]/h)
    for n in uz.namelist():
        if n.endswith('.hex'):
            for line in uz.read(n).decode().splitlines():
                a,b=line.split(':'); hexes[int(a,16)]=b
    letters=[]
    for line in LETTERS.split(','):
        ch,key,name=line.split(); b=hexes[ISOLATED[ch]]; w=len(b)//4; rows=[bin(int(b[i:i+w//4],16))[2:].zfill(w).replace('1','#').replace('0','.') for i in range(0,len(b),w//4)]
        rows=rows[next(i for i,r in enumerate(rows) if '#' in r):len(rows)-next(i for i,r in enumerate(rows[::-1]) if '#' in r)]
        x0=min(r.index('#') for r in rows if '#' in r); x1=max(r.rindex('#') for r in rows if '#' in r)
        add('letter.'+key,'حَرْفُ '+al(name),'The letter '+translit(name),'feather','letter'); letters.append({'id':'letter.'+key,'ch':ch,'name':translit(name),'rows':[r[x0:x1+1] for r in rows]})
    json.dump(letters,open(OUT/'letters.json','w',encoding='utf8'),ensure_ascii=False,indent=0)
    json.dump(drawings(phrases,hexes),open(OUT/'words.json','w',encoding='utf8'),ensure_ascii=False,indent=0)
    for k,p in phrases.items(): speech[k]=p.pop('ipa')
    json.dump(vowelled,open(ROOT/'vowelled.json','w',encoding='utf8'),ensure_ascii=False,indent=0)
    json.dump(speech,open(ROOT/'speech.json','w',encoding='utf8'),ensure_ascii=False,indent=0)
    json.dump({'phrases':phrases,'items':imap,'entities':emap},open(OUT/'phrases.json','w',encoding='utf8'),ensure_ascii=False,indent=0)
    json.dump({f'{s}/{i}':{'sounds':[{'name':f'ustadh:{s}/{i}','stream':False}]} for s in('wn','ws') for i in phrases},open(OUT/'sounds.json','w'),indent=0)
    un=sorted(x for x in {k.split('.')[2] for k in lang if re.match(r'(block|item)\.minecraft\.[^.]+$',k)} if x not in imap and not re.search('spawn_egg|pottery|template|banner_pattern|command|infested',x))
    print(len(phrases),'phrases',len(entries),'nouns; unmapped',len(un),' '.join(un)); print('mobs unmapped',sorted(ents-set(emap)))
if __name__=='__main__': main(sys.argv[1])
