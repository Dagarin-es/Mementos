# Pendientes (al 28-dic-2026, tras la 1.0.1)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 1.0.0 rehecha el 28-dic-2026 (widgets, Spotify, espera del diario, vídeo). Publicada después la 1.0.1.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
(No generar versión hasta que Daniel diga «genera».)

- [ ] Probar la 1.0.1 en el móvil y la web (diario de la app, carátulas, logo TMDB).
- [ ] Comprobar Android Auto (29-dic, en el coche). El resto de la 1.0.0 está probado y bien.

## Aparcado / descartado
- Descartado el 26-dic-2026 todo lo que estaba «sin fecha»: estadísticas unidas con el origen de cada escucha, minirreproductor web en ventana propia y «Tu año en Mementos». No volver a proponerlo.
- **App de Windows** propia: descartada (25-dic); la web se instala como app desde Edge o Chrome (también en Mac).
- **Alexa** (skill para pedir música y podcasts): olvidada por Daniel (25-dic).
- Descartados el 20-dic-2026: botón «+1 capítulo» en la lista de series (no se ven series en Mementos); notificaciones de episodios nuevos (se usa Novedades + contador de nuevos).
- Episodio «Exceso en la cadena de subcontratación» de «Están locos estos romanos» que no suena en la web (en la app sí): aparcado por Daniel.
- Descartados: nivelar volumen, saltar silencios, velocidad por podcast, capítulos incrustados en MP3, escribir etiquetas en archivos de música / carpeta de música / MusicBrainz (no volver a proponerlo).
- Música suelta del móvil **como fondo del vídeo** de Mementos: descartada (24-dic).
- Contacto de la landing: `mementos@dagalab.es`.

## Antes de publicar en Google Play
Textos, respuestas, icono y gráfico en `tienda/`. Falta:
- [ ] Capturas de la app real (las entregadas son de la web en tamaño móvil).
- [ ] Vídeo de los servicios en primer plano (guion en `tienda/google-play.md`), lo graba Daniel.
- [ ] Daniel en Play Console: cuenta verificada (personal nueva: 12 personas 14 días), subir el `.aab` eligiendo **su clave de firma actual**, declaraciones y activar Android Auto.
- App gratis y sin anuncios (condición de TMDB).

## Pedido el 28-dic (tras la 1.0.1)
- [x] Carátulas: lo de Navidrome las tiene todas (diagnóstico 28-dic: 638/638); faltaban en lo de Spotify. Se casa «(2011 Remix)» y «The Jackson 5», y lo que no está en la biblioteca se completa por detrás con Apple (hecho en `main`; probar en la próxima versión).
- [x] Vídeo para compartir: las tarjetas cortaban títulos o se salían (hecho en `main`, sale en la próxima versión).
- [x] Agenda y álbum: tocar canción o episodio lo pone a sonar y abre el reproductor; serie, peli o libro, su ficha (hecho en `main`; falta probarlo en el móvil).
- [x] Web en pantalla estrecha: la carátula tapaba la X del reproductor (hecho en `main`).
