"""Draws the teacher, a woman with long hair and glasses (original character), as vector art and renders it with Edge.
Frames: idle, talking, happy, angry; 256 x 256 each."""
import pathlib, subprocess, sys, tempfile
from PIL import Image, ImageChops, ImageFilter
A=pathlib.Path(__file__).resolve().parent.parent/'src/main/resources/assets/ustadh'
LINE='#24131c'
DEFS='''<defs>
<linearGradient id="hair" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#5a3a3c"/><stop offset=".5" stop-color="#3a2429"/><stop offset="1" stop-color="#2a181f"/></linearGradient>
<linearGradient id="back" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#2c1a20"/><stop offset="1" stop-color="#402830"/></linearGradient>
<linearGradient id="skin" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffeadb"/><stop offset="1" stop-color="#ffdcc8"/></linearGradient>
<linearGradient id="eye" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#3c1a14"/><stop offset=".5" stop-color="#8a4a30"/><stop offset="1" stop-color="#e0a070"/></linearGradient>
<linearGradient id="coat" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#1f7fa6"/><stop offset="1" stop-color="#14567a"/></linearGradient>
<radialGradient id="blush"><stop offset="0" stop-color="#ff8f9c" stop-opacity=".75"/><stop offset="1" stop-color="#ff8f9c" stop-opacity="0"/></radialGradient>
<clipPath id="face"><path d="M172 186 C170 254 182 296 226 330 C244 343 268 343 286 330 C330 296 342 254 340 186 C336 116 176 116 172 186Z"/></clipPath>
</defs>'''
def both(s): return s+f'<g transform="translate(512 0) scale(-1 1)">{s}</g>'
def frame(m):
    L=f'stroke="{LINE}" stroke-width="5" stroke-linejoin="round" stroke-linecap="round"'
    H=L.replace(LINE,"#35212a"); C=L.replace(LINE,"#0e4260")
    back=f'<path d="M256 62 C130 62 118 180 124 262 C128 340 96 400 92 470 C120 462 132 474 146 492 C190 470 322 470 366 492 C380 474 392 462 420 470 C416 400 384 340 388 262 C394 180 382 62 256 62Z" fill="url(#back)" {H}/>'
    body=f'''<path d="M224 320 L224 380 L288 380 L288 320Z" fill="#f4c3ac" {L}/><path d="M224 338 C242 356 270 356 288 338 L288 358 C270 370 242 370 224 358Z" fill="#d99684" opacity=".75"/>
<path d="M214 372 C172 392 128 402 106 440 C96 464 92 492 90 520 L422 520 C420 492 416 464 406 440 C384 402 340 392 298 372Z" fill="url(#coat)" {C}/>
<path d="M214 350 C206 366 204 388 210 404 C236 424 276 424 302 404 C308 388 306 366 298 350 C292 366 276 380 260 388 L252 388 C236 380 220 366 214 350Z" fill="#2a8fb8" {L}/>
<path d="M248 388 L248 484 C254 490 262 490 268 484 L266 388Z" fill="#1b6f96" {L}/>
<g fill="#f4f8ff" stroke="{LINE}" stroke-width="2.5"><circle cx="257" cy="404" r="5"/><circle cx="258" cy="432" r="5"/><circle cx="258" cy="460" r="5"/></g>
<path d="M150 420 C160 446 158 480 150 516 M362 420 C352 446 354 480 362 516 M206 424 C196 436 188 444 176 450 M306 424 C316 436 324 444 336 450" fill="none" stroke="#0e4260" stroke-width="4" stroke-linecap="round"/><path d="M122 444 C130 424 150 412 172 404" fill="none" stroke="#5cb8da" stroke-width="5" stroke-linecap="round" opacity=".7"/>'''
    face=f'''<path d="M172 186 C170 254 182 296 226 330 C244 343 268 343 286 330 C330 296 342 254 340 186 C336 116 176 116 172 186Z" fill="url(#skin)" {L}/>
<ellipse cx="196" cy="272" rx="25" ry="14" fill="url(#blush)"/><ellipse cx="316" cy="272" rx="25" ry="14" fill="url(#blush)"/>'''
    if m=='happy': eye=f'<path d="M184 244 C194 218 226 218 236 244" fill="none" stroke="{LINE}" stroke-width="8" stroke-linecap="round"/><path d="M184 244 L176 238 M189 234 L180 226" {L}/>'
    else:
        lid=14 if m=='angry' else 0
        eye=f'''<path d="M182 {226+lid//3} C186 204 228 200 238 226 C240 250 230 264 212 264 C194 264 184 250 182 226Z" fill="#fff"/>
<ellipse cx="213" cy="236" rx="18.500" ry="25" fill="url(#eye)"/><ellipse cx="213" cy="233" rx="8" ry="13" fill="#3c0a24"/><circle cx="206" cy="224" r="6.500" fill="#fff"/><circle cx="220" cy="249" r="4" fill="#fff" opacity=".9"/>
<path d="M176 {222+lid//2} C186 {200+lid//3} 226 {194+lid} 241 {222+lid//2} C226 {206+lid} 196 {206+lid//2} 176 {222+lid//2}Z" fill="{LINE}" stroke="{LINE}" stroke-width="4" stroke-linejoin="round"/><path d="M180 218 L170 210 M186 211 L177 201" {L}/><path d="M196 264 C206 268 220 268 230 262" fill="none" stroke="{LINE}" stroke-width="3" stroke-linecap="round"/>'''
    # the shine stays on the same side in both eyes
    if m!='happy': eye=f'<g transform="translate(0 50) scale(1 .79)">{eye}</g>'
    face+=eye+f'<g transform="translate(512 0) scale(-1 1)">{eye}</g>'
    brow={'idle':'M180 194 C196 182 218 182 236 192','talk':'M180 189 C196 177 218 177 236 187','happy':'M180 190 C196 177 218 177 236 187','angry':'M180 188 C200 188 220 196 238 208'}[m]
    face+=both(f'<path d="{brow}" fill="none" stroke="#3a2024" stroke-width="5.500" stroke-linecap="round"/>')
    face+='<path d="M255 272 L259 277" stroke="#d08f80" stroke-width="4" stroke-linecap="round"/>'
    lip='#c8303c'
    face+={'idle':f'<path d="M232 302 C242 298 250 295 256 298 C263 294 272 296 284 297 C274 312 246 316 232 302Z" fill="{lip}" stroke="#7a1420" stroke-width="2.5" stroke-linejoin="round"/><path d="M232 302 C246 305 268 304 284 297" fill="none" stroke="#7a1420" stroke-width="3" stroke-linecap="round"/><path d="M252 309 C258 310 264 309 268 307" stroke="#f08a8a" stroke-width="3" stroke-linecap="round" fill="none"/>',
     'talk':f'<path d="M236 298 C246 292 252 292 256 294 C261 292 268 292 278 297 C276 314 266 320 256 320 C246 320 238 314 236 298Z" fill="#6a1626" stroke="{lip}" stroke-width="6" stroke-linejoin="round"/><path d="M244 299 C252 301 262 301 270 299 L268 303 C262 305 250 305 246 303Z" fill="#fff"/>',
     'happy':f'<path d="M228 294 C244 298 268 298 284 294 C282 314 268 322 256 322 C244 322 230 314 228 294Z" fill="#6a1626" stroke="{lip}" stroke-width="6" stroke-linejoin="round"/><path d="M235 299 C248 302 264 302 277 299 L274 305 C264 308 248 308 238 305Z" fill="#fff"/>',
     'angry':f'<path d="M234 308 C244 298 250 297 256 299 C262 297 268 298 278 308 C266 313 246 313 234 308Z" fill="{lip}" stroke="#7a1420" stroke-width="2.5" stroke-linejoin="round"/><path d="M234 308 C248 303 264 303 278 308" fill="none" stroke="#7a1420" stroke-width="3" stroke-linecap="round"/>'}[m]
    glasses=both('<circle cx="210" cy="242" r="37" fill="#f4f8ff" fill-opacity=".16" stroke="#8c7a78" stroke-width="4.5"/><path d="M186 232 C190 222 196 217 204 214" stroke="#fff" stroke-width="4" stroke-linecap="round" opacity=".8"/>')+'<path d="M246 236 C251 230 261 230 266 236" fill="none" stroke="#8c7a78" stroke-width="4.5"/>'
    lock=f'''<path d="M262 64 C196 54 138 96 132 190 C126 270 136 350 112 440 C136 430 156 404 164 370 C172 330 166 292 170 250 C174 214 190 190 212 162 C232 138 250 112 262 64Z" fill="url(#hair)" {H}/>
<path d="M170 250 C178 300 176 350 190 392 C196 350 186 300 184 226Z" fill="url(#hair)" {H}/>
<path d="M240 84 C214 120 172 150 158 214 C150 270 158 330 142 396 M206 84 C170 112 150 150 148 200" fill="none" stroke="#6e4a4a" stroke-width="3.5" stroke-linecap="round" opacity=".8"/>
<path d="M160 142 C172 116 194 98 220 90 C208 108 190 128 166 156 L168 142 L158 154Z" fill="#c9a49c" opacity=".75"/>
<path d="M146 296 L146 312" stroke="#e8c878" stroke-width="4" stroke-linecap="round"/><path d="M146 310 C138 326 139 340 146 344 C153 340 154 326 146 310Z" fill="#fff2c8" {L}/>'''
    hair=f'<g transform="translate(512 0) scale(-1 1)">{lock}</g>'+lock
    mark='<g stroke="#e0304e" stroke-width="8" fill="none" stroke-linecap="round"><path d="M410 72 C414 88 408 98 392 100 M428 72 C424 88 430 98 446 100 M410 132 C414 116 408 108 392 108 M428 132 C424 116 430 108 446 108"/></g>' if m=='angry' else ''
    return back+body+face+glasses+hair,mark
def render(edge,pictures):
    svg=f'<svg xmlns="http://www.w3.org/2000/svg" width="2048" height="512" viewBox="0 0 2048 512">{DEFS}'+''.join(f'<svg x="{i*512}" width="512" height="512" viewBox="0 0 512 512">{p}</svg>' for i,p in enumerate(pictures))+'</svg>'
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as t:
        t=pathlib.Path(t); (t/'a.html').write_text('<body style="margin:0;background:transparent">'+svg,'utf8')
        subprocess.run([edge,'--headless','--disable-gpu','--no-first-run',f'--user-data-dir={t/"p"}','--hide-scrollbars','--default-background-color=00000000','--window-size=2048,512',f'--screenshot={t/"a.png"}',(t/'a.html').as_uri()],check=True,capture_output=True,timeout=60)
        big=Image.open(t/'a.png').convert('RGBA'); big.load()
    return big
def main(edge,out):
    frames=[frame(m) for m in('idle','talk','happy','angry')]
    big=render(edge,[a for a,_ in frames])
    # take the outline off the outside: a little less of her all round, with a soft edge
    a=big.getchannel('A').filter(ImageFilter.MinFilter(13)).filter(ImageFilter.GaussianBlur(1)); big.putalpha(ImageChops.darker(a,big.getchannel('A')))
    big.alpha_composite(render(edge,[b for _,b in frames]))
    out.mkdir(exist_ok=True)
    big.crop((512,0,1024,512)).save(out/'site.png')
    small=big.resize((1024,256),Image.LANCZOS)
    small.paste((0,0,0,0),(0,255,1024,256)); small.paste((0,0,0,0),(0,0,1024,1))  # smoothing would carry the edge round to the other side
    # the game smooths the picture, so see-through pixels need her colours: black ones would show as a dark edge
    a=small.getchannel('A'); spread=small.copy(); spread.putalpha(a.point(lambda v:255 if v>150 else 0))
    for _ in range(8):
        wide=Image.new('RGBA',small.size); [wide.alpha_composite(ImageChops.offset(spread,x,y)) for x,y in((1,0),(-1,0),(0,1),(0,-1))]
        wide.alpha_composite(spread); wide.putalpha(wide.getchannel('A').point(lambda v:255 if v else 0)); wide.alpha_composite(spread); spread=wide
    small=spread; small.putalpha(a)
    small.save(out/'teacher_woman.png')
    p=Image.new('RGBA',(2048,512),(120,160,110,255)); p.alpha_composite(big); p.save(out/'preview.png')
    ic=Image.new('RGBA',(512,512),(44,30,66,255)); ic.alpha_composite(big.crop((1024,0,1536,512))); ic.resize((128,128),Image.LANCZOS).save(out/'icon.png')
    ic.resize((400,400),Image.LANCZOS).convert('RGB').save(out/'logo.png')
main(sys.argv[1],pathlib.Path(sys.argv[2]))
