# Pendientes (al 28-dic-2026, tras la 1.0.2)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 1.0.0 rehecha el 28-dic-2026 (widgets, Spotify, espera del diario, vídeo). Publicadas después la 1.0.1 y la 1.0.2.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
(No generar versión hasta que Daniel diga «genera».)

- [x] Probada la 1.0.2 (28-dic): todo bien salvo carátulas; Android Auto pendiente.
- [ ] «Source error» al pasar a música en el coche (29-dic, hecho en `main`, sin versión; causa sin confirmar): ahora busca la canción con su identificador actual o reintenta, y apunta el fallo en Diagnóstico.
- [ ] Android Auto, carátula «Completa» (29-dic, hecho en `main`, sin versión): no salía la del pódcast (con «Adaptada» sí); ahora se entrega la imagen hecha en las dos. Probar.
- [ ] Android Auto (29-dic, hecho en `main`, sin versión): tocar un pódcast en su cola con música sonando no lo ponía (dependía de la última carpeta leída por el coche) y las carátulas de la cola no salían hasta reproducir. Probar en el coche; si falla, copiar el Diagnóstico.
- [ ] Aviso de TMDB (28-dic): el logo a la derecha y el texto a la izquierda, en la misma fila y ocupando la misma altura.
- [ ] Carátulas (28-dic, hecho en `main`, sin versión): canciones que cambiaron de identificador en Navidrome («Rojitas las orejas») seguían pidiendo la carátula antigua; ahora manda siempre la que Navidrome tiene hoy (también en discos, que se revisan a diario). Comprobar en web y app tras la próxima versión.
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
