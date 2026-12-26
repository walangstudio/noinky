from PIL import Image, ImageDraw, ImageFont
import sys
DARK=(0x1A,0x1A,0x1A); PAPER=(0xE9,0xE6,0xDC); RED=(0xC8,0x1E,0x1E); YEL=(0xF0,0xC8,0x00)

def icon(size, bg_transparent=True):
    S=size*4; k=S/48
    im=Image.new("RGBA",(S,S),(0,0,0,0) if bg_transparent else DARK+(255,))
    d=ImageDraw.Draw(im)
    p=lambda *xy:[v*k for v in xy]
    d.rounded_rectangle(p(4,4,44,44),radius=4*k,fill=DARK)
    d.rectangle(p(9,9,39,33),fill=PAPER)
    d.polygon([(x*k,y*k) for x,y in [(9,27),(17,19),(23,25),(27,21),(39,31),(39,33),(9,33)]],fill=RED)
    d.ellipse(p(28,12.5,34,18.5),fill=YEL)
    w=int(1.6*k)
    for r in (2.5,5.0):
        d.arc(p(24-r,40.6-r,24+r,40.6+r),start=225,end=315,fill=PAPER,width=w)
    d.ellipse(p(23,39.6,25,41.6),fill=PAPER)
    return im.resize((size,size),Image.LANCZOS)

icon(512, bg_transparent=False).convert("RGB").save("icon-512.png")
# Feature graphic 1024x500
fg=Image.new("RGB",(1024,500),PAPER)
ic=icon(300)
fg.paste(ic,(80,100),ic)
d=ImageDraw.Draw(fg)
bold=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",96)
reg=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",32)
d.text((430,150),"InkTap",font=bold,fill=DARK)
d.text((434,280),"Your photos on NFC e-paper",font=reg,fill=DARK)
d.text((434,326),"frames. No battery, no account.",font=reg,fill=(0x55,0x55,0x55))
fg.save("feature-1024x500.png")
