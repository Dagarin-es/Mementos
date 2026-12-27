# Manual de Mementos -> Mementos-Manual.pdf   (python3 generar.py)
from PIL import Image as P
from reportlab.lib.pagesizes import A4
from reportlab.lib.units import mm
from reportlab.lib.colors import HexColor
from reportlab.lib.styles import ParagraphStyle
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import (BaseDocTemplate, PageTemplate, Frame, Paragraph, Spacer, Image, Table, TableStyle, PageBreak, KeepTogether, NextPageTemplate, CondPageBreak)
from reportlab.platypus.tableofcontents import TableOfContents
import io
from reportlab.lib.utils import ImageReader

VERSION="1.0"; FECHA="Diciembre de 2026"; CORREO="mementos@dagalab.es"
F="/usr/share/fonts/truetype/crosextra/Carlito-"
for n,f in (("T","Regular"),("TB","Bold"),("TI","Italic"),("TBI","BoldItalic")): pdfmetrics.registerFont(TTFont(n,F+f+".ttf"))
pdfmetrics.registerFontFamily("T",normal="T",bold="TB",italic="TI",boldItalic="TBI")
pdfmetrics.registerFont(TTFont("Mano","../../app/src/main/res/font/caveat.ttf"))
TINTA=HexColor("#231F1A"); AMBAR=HexColor("#F0B33C"); OSCURO=HexColor("#8A5A00"); CREMA=HexColor("#FAF5EA"); LINEA=HexColor("#DDD3BF"); GRIS=HexColor("#6F675C")
W,H=A4; M=18*mm; AN=W-2*M
txt=ParagraphStyle("t",fontName="T",fontSize=11.5,leading=15.5,textColor=TINTA,spaceAfter=6)
h1=ParagraphStyle("h1",parent=txt,fontName="TB",fontSize=24,leading=28,spaceAfter=10)
h2=ParagraphStyle("h2",parent=txt,fontName="TB",fontSize=14,leading=18,textColor=OSCURO,spaceBefore=8,spaceAfter=4)
vin=ParagraphStyle("v",parent=txt,leftIndent=12,bulletIndent=2,spaceAfter=3)
pie=ParagraphStyle("p",parent=txt,fontSize=9.5,leading=12,textColor=GRIS,alignment=1)
cel=ParagraphStyle("c",parent=txt,fontSize=10.5,leading=13,spaceAfter=0)

def plano(path, fondo):
    im=P.open(path).convert("RGBA"); b=P.new("RGBA",im.size,fondo); b.alpha_composite(im)
    bio=io.BytesIO(); b.convert("RGB").save(bio,"PNG"); bio.seek(0); return ImageReader(bio), im.size

class Doc(BaseDocTemplate):
    def afterFlowable(self,f):
        if isinstance(f,Paragraph) and f.style.name=="h1" and getattr(f,"toc",True):
            k="c%d"%id(f); self.canv.bookmarkPage(k); t=f.getPlainText()
            self.canv.addOutlineEntry(t,k,0); self.notify("TOCEntry",(0,t,self.page,k))

def portada(c,d):
    c.setFillColor(CREMA); c.rect(0,0,W,H,fill=1,stroke=0)
    ic,_=plano("icono.png","#FAF5EA"); c.drawImage(ic,W/2-27*mm,H-92*mm,54*mm,54*mm)
    c.setFillColor(TINTA); c.setFont("TB",50); c.drawCentredString(W/2,H-116*mm,"Mementos")
    c.setFont("T",15); c.setFillColor(GRIS); c.drawCentredString(W/2,H-127*mm,"Lo que escuchas, ves y lees, para recordarlo")
    c.setFillColor(AMBAR); c.rect(W/2-18*mm,H-138*mm,36*mm,1.2*mm,fill=1,stroke=0)
    c.setFillColor(TINTA); c.setFont("TB",18); c.drawCentredString(W/2,H-152*mm,"Manual de uso")
    c.setFont("T",13); c.drawCentredString(W/2,H-160*mm,f"Versión {VERSION} · {FECHA}")
    c.setFont("Mano",20); c.setFillColor(OSCURO); c.drawCentredString(W/2,H-182*mm,"Pódcast · música · series · películas · libros")
    c.setFont("T",11); c.setFillColor(GRIS); c.drawCentredString(W/2,54*mm,f"Contacto y soporte: {CORREO}")
    c.linkURL("mailto:"+CORREO,(W/2-45*mm,52*mm,W/2+45*mm,59*mm))
    c.drawCentredString(W/2,38*mm,"Parte de")
    lg,(a,b)=plano("dagalab.png","#FAF5EA"); an=40*mm; c.drawImage(lg,W/2-an/2,35*mm-an*b/a,an,an*b/a)
    c.linkURL("https://dagalab.es/",(W/2-an/2,35*mm-an*b/a,W/2+an/2,42*mm))

def normal(c,d):
    c.setStrokeColor(LINEA); c.line(M,14*mm,W-M,14*mm); c.setFont("T",9); c.setFillColor(GRIS)
    c.drawString(M,9*mm,f"Mementos · Manual {VERSION}"); c.drawCentredString(W/2,9*mm,CORREO); c.drawRightString(W-M,9*mm,str(d.page))

def S(t): return Paragraph(t,h2)
def T(t): return Paragraph(t,txt)
def L(*a): return [Paragraph(x,vin,bulletText="•") for x in a]
def cap(n,pieT,ancho):
    im=P.open(f"capturas/{n}.jpg"); a,b=im.size
    return [Image(f"capturas/{n}.jpg",ancho,ancho*b/a),Spacer(1,4),Paragraph(pieT,pie)]
def dos(cuerpo,n,pieT,ancho=58*mm):
    t=Table([[cuerpo,cap(n,pieT,ancho)]],colWidths=[AN-ancho-6*mm,ancho+6*mm])
    t.setStyle(TableStyle([("VALIGN",(0,0),(-1,-1),"TOP"),("LEFTPADDING",(0,0),(-1,-1),0),("RIGHTPADDING",(0,0),(0,0),8),("RIGHTPADDING",(1,0),(1,0),0),("TOPPADDING",(0,0),(-1,-1),0)]))
    return t
def fila(*ps,ancho=52*mm):
    t=Table([[cap(n,p,ancho) for n,p in ps]],colWidths=[AN/len(ps)]*len(ps))
    t.setStyle(TableStyle([("VALIGN",(0,0),(-1,-1),"TOP"),("ALIGN",(0,0),(-1,-1),"CENTER")])); return t
def tabla(filas,anchos):
    t=Table([[Paragraph(x,cel) for x in f] for f in filas],colWidths=anchos,repeatRows=1)
    t.setStyle(TableStyle([("BACKGROUND",(0,0),(-1,0),CREMA),("LINEBELOW",(0,0),(-1,-1),0.6,LINEA),("VALIGN",(0,0),(-1,-1),"TOP"),("TOPPADDING",(0,0),(-1,-1),4),("BOTTOMPADDING",(0,0),(-1,-1),5)])); return t
def capitulo(t): return [PageBreak(),Paragraph(t,h1)]

exec(open("texto.py",encoding="utf-8").read())

doc=Doc("Mementos-Manual.pdf",pagesize=A4,title=f"Mementos · Manual de uso {VERSION}",author="DagaLab",subject="Manual de Mementos",lang="es")
doc.addPageTemplates([PageTemplate("portada",[Frame(M,M,AN,H-2*M)],onPage=portada),PageTemplate("normal",[Frame(M,18*mm,AN,H-34*mm,leftPadding=0,rightPadding=0,topPadding=0,bottomPadding=0)],onPage=normal)])
doc.multiBuild(historia)
print("ok")
