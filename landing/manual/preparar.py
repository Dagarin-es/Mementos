# Aplana las capturas: esquinas y borde dibujados en la propia imagen, sin transparencias (Vista Previa).
import sys
from PIL import Image, ImageDraw
def plana(src, dst, alto=None):
    im=Image.open(src).convert("RGB")
    if alto: im=im.crop((0,0,im.width,alto))
    s=2; W,H=im.width, im.height
    m=Image.new("L",(W*s,H*s),0); d=ImageDraw.Draw(m); R=44*s
    d.rounded_rectangle((0,0,W*s-1,H*s-1),R,fill=255); m=m.resize((W,H),Image.LANCZOS)
    b=Image.new("L",(W*s,H*s),0); ImageDraw.Draw(b).rounded_rectangle((s,s,W*s-1-s,H*s-1-s),R,outline=255,width=3*s); b=b.resize((W,H),Image.LANCZOS)
    out=Image.new("RGB",(W,H),"#FFFFFF"); out.paste(im,(0,0),m); out.paste(Image.new("RGB",(W,H),"#C9C4BA"),(0,0),b)
    out.resize((600,round(H*600/W)),Image.LANCZOS).save(dst,quality=88)
R=sys.argv[1]
for dst,src,alto in [("podcasts","pod",None),("novedades","nov",None),("reproductor","_player",1688-20),("musica","mus",None),("playlists","playlists",1472),
  ("series","ser",None),("ficha","serie",None),("peliculas","pel",None),("libros","lib",None),("calendario","cal",None),("agenda","mem",None),("album","album",1480),
  ("portada","resumen",None),("numeros","resumen4",None),("ajustes","aj",None),("programa","podd",None),("disco","disco",None)]:
    plana(f"{R}/{src}.png", f"capturas/{dst}.jpg", alto)
