"""Draws the teacher, a fennec fox with glasses: frames idle, talking, happy, angry."""
from PIL import Image, ImageDraw
import pathlib
A=pathlib.Path(__file__).resolve().parent.parent/'src/main/resources/assets/ustadh'
O,F,L,C,P,K,G,B,R=[(88,54,34),(226,172,104),(196,138,76),(250,236,210),(236,160,150),(34,26,26),(60,70,110),(44,110,100),(170,40,40)]
def frame(mood):
    im=Image.new('RGBA',(32,32)); d=ImageDraw.Draw(im); dy=2 if mood=='angry' else 0
    for s in (0,1):
        m=(lambda pts:[(31-x if s else x,y) for x,y in pts])
        d.polygon(m([(1,1+dy*2),(5,1+dy),(13,10),(6,16)]),F,O); d.polygon(m([(4,5+dy),(10,10),(7,13)]),P)
    d.rectangle((6,26,25,31),B,(24,70,64)); d.polygon([(12,25),(19,25),(16,31),(15,31)],C)
    d.ellipse((5,8,26,27),F,O); d.ellipse((6,17,16,26),C); d.ellipse((15,17,25,26),C); d.rectangle((14,10,17,15),L)
    d.rectangle((13,20,18,23),C)
    for x in (8,18):
        d.rectangle((x,14,x+5,19),(238,246,255),G)
        if mood=='happy': d.point([(x+1,17),(x+2,16),(x+3,16),(x+4,17)],K)
        else: d.rectangle((x+2,16,x+3,17),K); d.point((x+2,16),(255,255,255))
    d.line((14,16,17,16),G)
    if mood=='angry': d.line((7,11,13,14),R); d.line((24,11,18,14),R)
    d.rectangle((14,20,17,21),K)
    if mood=='talk': d.rectangle((14,23,17,25),(150,50,50),K)
    elif mood=='happy': d.line([(12,22),(13,23),(18,23),(19,22)],K)
    elif mood=='angry': d.line([(13,24),(14,23),(17,23),(18,24)],K)
    else: d.line((14,23,17,23),K)
    return im
fr=[frame(m) for m in('idle','talk','happy','angry')]
s=Image.new('RGBA',(128,32)); [s.paste(f,(i*32,0)) for i,f in enumerate(fr)]; s.save(A/'textures/gui/teacher.png')
ic=Image.new('RGBA',(32,32),(28,62,84,255)); ic.alpha_composite(fr[2]); ic.resize((128,128),0).save(A/'icon.png')
s.resize((1024,256),0).save('run-art-preview.png')
