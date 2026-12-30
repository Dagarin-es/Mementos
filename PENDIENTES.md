# Pendientes (al 29-dic-2026, tras la 1.0.4)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Carátulas en listas y mosaicos del coche (29-dic)
- Hecho en `main`, **sin versión**: las carátulas van dentro de cada fila (`CaratulasLista`), no como dirección `content://`, que Android Auto no pintaba. Las primeras 150 de cada lista. Diagnóstico → «Carátulas en listas del coche». **Sin probar en el coche.**
- [ ] Música lenta en el coche (analizado el 29-dic, sin decidir): (A) una sola caché de carátulas en disco, por identificador y no por dirección/tamaño, con límite y borrado de lo que hace más que no se usa; (B) guardar en disco playlists, álbumes y artistas; (C) opcional, caché de canciones escuchadas. De pódcast, solo carátulas. Apuntar tiempos en Diagnóstico.

## Estado
- 1.0.0 rehecha el 28-dic-2026 (widgets, Spotify, espera del diario, vídeo). Publicadas después la 1.0.1, la 1.0.2, la 1.0.3 y la 1.0.4.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
(No generar versión hasta que Daniel diga «genera».)

- [x] Carátulas como antes de la 1.0.0 (30-dic): a Android Auto se le da la dirección de la imagen, sin caché propia, sin retocar ni incrustar. Hecho en `main`, **sin versión y sin probar en el coche**.
- [ ] Probar en el coche (con la versión que lo lleve): carátulas de pódcast, playlists, álbumes, artistas, colas y reproductor; cambio pódcast ↔ música.
- [ ] Arranque lento (un par de segundos, música en calidad original): mirar «Arranque en el coche» y «Última lista del coche» en el Diagnóstico.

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
