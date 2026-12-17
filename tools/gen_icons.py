#!/usr/bin/env python3
"""Genera los iconos de Mementos (vectores de Android) a partir de las definiciones de abajo.
Uso: python3 tools/gen_icons.py   (desde la raíz del proyecto)"""
import os

RES = "app/src/main/res"
CREAM = "#FBF4E6"


def rrect(x, y, w, h, r):
    return (f"M{x + r},{y} h{w - 2 * r} a{r},{r} 0 0 1 {r},{r} v{h - 2 * r} a{r},{r} 0 0 1 -{r},{r} "
            f"h-{w - 2 * r} a{r},{r} 0 0 1 -{r},-{r} v-{h - 2 * r} a{r},{r} 0 0 1 {r},-{r} z")


def fill(path, color, extra=""):
    return f'<path android:pathData="{path}" android:fillColor="{color}" {extra}/>'


def group(inner, rot=None):
    if rot is None:
        return inner
    return f'<group android:rotation="{rot}" android:pivotX="128" android:pivotY="128">{inner}</group>'


def m_path(x0, ytop, yvert, ybot, x1):
    xm = (x0 + x1) / 2
    return f"M{x0},{ybot} V{ytop} L{xm},{yvert} L{x1},{ytop} V{ybot}"


def stroke(path, color, w):
    return (f'<path android:pathData="{path}" android:strokeColor="{color}" android:strokeWidth="{w}" '
            f'android:strokeLineCap="round" android:strokeLineJoin="round"/>')


def tri(pts, color, sw):
    d = "M" + " L".join(f"{a},{b}" for a, b in pts) + " Z"
    return (f'<path android:pathData="{d}" android:fillColor="{color}" android:strokeColor="{color}" '
            f'android:strokeWidth="{sw}" android:strokeLineJoin="round"/>')


BIG_M = m_path(80, 82, 134, 168, 176)
BIG_TRI = [(113, 150), (113, 176), (138, 163)]

ICONS = {
    # nombre: (fondo, contenido)
    "2": ("#F0B33C", group(fill(rrect(50, 40, 156, 180, 12), "#E3D3A8"), 8) + group(
        fill(rrect(50, 40, 156, 180, 12), CREAM) + stroke(BIG_M, "#1F5F5B", 24) + tri(BIG_TRI, "#E2492F", 4)
        + fill(rrect(72, 200, 70, 8, 4), "#9BB5B2"), -6)),
    "1": ("#1F5F5B", group(fill(rrect(62, 50, 132, 156, 10), "#D9CDB6"), 7) + group(
        fill(rrect(62, 50, 132, 156, 10), CREAM) + fill(rrect(74, 62, 108, 108, 4), "#F0B33C")
        + stroke(m_path(93.4, 85, 122.4, 147, 162.6), "#1F5F5B", 17.3)
        + tri([(117, 134), (117, 152.4), (135, 143)], "#E2492F", 3)
        + fill(rrect(74, 184, 70, 8, 4), "#9BB5B2"), -8)),
    "2a": ("#1B1B1F", group(fill(rrect(50, 40, 156, 180, 12), "#8E8672"), 8) + group(
        fill(rrect(50, 40, 156, 180, 12), CREAM) + stroke(BIG_M, "#1F5F5B", 24) + tri(BIG_TRI, "#E2492F", 4)
        + fill(rrect(72, 200, 70, 8, 4), "#9BB5B2"), -6)),
    "2b": ("#7A3E5C", fill(rrect(50, 40, 156, 180, 12), CREAM) + stroke(BIG_M, "#7A3E5C", 24)
           + tri(BIG_TRI, "#F0B33C", 4) + fill(rrect(72, 200, 70, 8, 4), "#C9B3BE")),
    # Índigo de Agendario (tema Índigo: 950 de fondo, 700 para la M, 300 y ámbar de acento)
    "2c": ("#1E1B4B", group(fill(rrect(50, 40, 156, 180, 12), "#A5B4FC"), 8) + group(
        fill(rrect(50, 40, 156, 180, 12), CREAM) + stroke(BIG_M, "#4338CA", 24) + tri(BIG_TRI, "#F59E0B", 4)
        + fill(rrect(72, 200, 70, 8, 4), "#A5B4FC"), -6)),
}

HEAD = ('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{w}dp" '
        'android:height="{w}dp" android:viewportWidth="256" android:viewportHeight="256">')

os.makedirs(f"{RES}/drawable", exist_ok=True)
os.makedirs(f"{RES}/mipmap-anydpi-v26", exist_ok=True)
colors = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
for name, (bg, art) in ICONS.items():
    colors.append(f'    <color name="icbg_{name}">{bg}</color>')
    # Primer plano del icono adaptable (se reduce para quedar dentro de la zona segura)
    fg = (HEAD.format(w=108) + '<group android:scaleX="0.68" android:scaleY="0.68" android:pivotX="128" '
          f'android:pivotY="128">{art}</group></vector>')
    open(f"{RES}/drawable/ic_fg_{name}.xml", "w").write(fg)
    # Vista previa completa (para la pantalla de Ajustes)
    prev = HEAD.format(w=96) + fill(rrect(0, 0, 256, 256, 58), bg) + art + "</vector>"
    open(f"{RES}/drawable/ic_preview_{name}.xml", "w").write(prev)
    open(f"{RES}/mipmap-anydpi-v26/ic_launcher_{name}.xml", "w").write(
        '<?xml version="1.0" encoding="utf-8"?>'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">'
        f'<background android:drawable="@color/icbg_{name}"/>'
        f'<foreground android:drawable="@drawable/ic_fg_{name}"/></adaptive-icon>')
colors.append("</resources>")

# Los mismos iconos en SVG para la web (Ajustes → Icono, favicon y cabecera)
def to_svg(xml):
    import re
    xml = re.sub(r'<group android:rotation="([-\d.]+)" android:pivotX="128" android:pivotY="128">',
                 r'<g transform="rotate(\1 128 128)">', xml).replace("</group>", "</g>")
    return (xml.replace("android:pathData", "d").replace("android:fillColor", "fill")
            .replace("android:strokeColor", "stroke").replace("android:strokeWidth", "stroke-width")
            .replace("android:strokeLineCap", "stroke-linecap").replace("android:strokeLineJoin", "stroke-linejoin"))

os.makedirs("web/public/iconos", exist_ok=True)
for name, (bg, art) in ICONS.items():
    body = to_svg(fill(rrect(0, 0, 256, 256, 58), bg) + art)
    # Los trazos de la M no llevan relleno
    body = body.replace('stroke-linecap="round"', 'stroke-linecap="round" fill="none"')
    open(f"web/public/iconos/{name}.svg", "w").write(
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256">{body}</svg>\n')
open(f"{RES}/values/ic_colors.xml", "w").write("\n".join(colors))
print("Iconos generados:", ", ".join(ICONS))
