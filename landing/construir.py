# Genera mementos.html (para pegar en WordPress, imágenes en /wp-content/uploads/mementos/) y preview.html (local).
import sys
CORREO="mementos@dagarin.com"
t=open("plantilla.html",encoding="utf-8").read()
def hacer(u):
    return t.replace("{{U}}",u).replace("{{CORREO}}",CORREO)
open("mementos.html","w",encoding="utf-8").write(hacer("https://dagarin.es/wp-content/uploads/mementos/"))
pre=hacer("uploads/mementos/")
open("preview.html","w",encoding="utf-8").write('<!doctype html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Mementos · Lo que escuchas, ves y lees</title><link rel="icon" href="uploads/mementos/favicon.png"></head><body style="margin:0">'+pre+'</body></html>')
print("ok")
