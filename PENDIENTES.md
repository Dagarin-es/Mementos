# Pendientes (al 31-dic-2026, tras la 1.0.7)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 1.0.0 rehecha el 28-dic-2026 (widgets, Spotify, espera del diario, vídeo). Publicadas después de la 1.0.1 a la 1.0.7 (la última, comprobada por Daniel el 31-dic).
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
(No generar versión hasta que Daniel diga «genera».)

- [ ] Vídeo de Mementos para Instagram (1-ene): que al generarlo pregunte la duración (app y web). Opciones: 15, 30 y 60 segundos y «Completo» (como ahora); en las cortas salen menos fichas, para que dé tiempo a leerlas (aprobado el 2-ene).


## En pausa
- 31-dic: Mementos queda en pausa hasta que Google responda a la prueba cerrada.

## Aparcado / descartado
- Versión iOS: abandonada por ahora (1-ene-2027), tras analizarla.
- Caché de canciones escuchadas: descartada (31-dic).
- Arranque en el coche: aparcado (31-dic), va mejor. Si vuelve: «Arranque en el coche» y «Última lista del coche» en el Diagnóstico.
- Descartado el 26-dic-2026 todo lo que estaba «sin fecha»: estadísticas unidas con el origen de cada escucha, minirreproductor web en ventana propia y «Tu año en Mementos». No volver a proponerlo.
- **App de Windows** propia: descartada (25-dic); la web se instala como app desde Edge o Chrome (también en Mac).
- **Alexa** (skill para pedir música y podcasts): olvidada por Daniel (25-dic).
- Descartados el 20-dic-2026: botón «+1 capítulo» en la lista de series (no se ven series en Mementos); notificaciones de episodios nuevos (se usa Novedades + contador de nuevos).
- Episodio «Exceso en la cadena de subcontratación» de «Están locos estos romanos» que no suena en la web (en la app sí): aparcado por Daniel.
- Descartados: nivelar volumen, saltar silencios, velocidad por podcast, capítulos incrustados en MP3, escribir etiquetas en archivos de música / carpeta de música / MusicBrainz (no volver a proponerlo).
- Música suelta del móvil **como fondo del vídeo** de Mementos: descartada (24-dic).
- Contacto de la landing: `mementos@dagalab.es`.

## Antes de publicar en Google Play
En marcha desde el 30-dic: Mementos ahora; Rebotica cuando esté lista.

- [x] App creada en Play Console (30-dic): «Mementos: pódcast y recuerdos», `es.dagarin.mementos`, es-ES, gratis; protección automática de Google activada (la de serie).
- Confirmado en su panel: hace falta prueba cerrada con 12 probadores durante 14 días antes de pedir producción.
- [ ] Conseguir que al menos 12 probadores se apunten con el enlace.
- [x] Clave de firma: la actual de Daniel, subida a Play App Signing (30-dic; huella SHA-256 36:E1:D8:AE…, igual que la APK 1.0.5). Es también la clave de subida: el `.aab` de GitHub vale tal cual.
- [x] Prueba interna: publicada la 63 (1.0.5) el 30-dic. Falta elegir probadores.
- Listas de correo en Play Console: «Solo Daniel» (1) y «Testers Lite» (28). Las dos puestas en la prueba cerrada; nadie recibe aviso hasta que se les pase el enlace.
- [ ] Prueba cerrada **enviada a revisión el 31-dic** con la 1.0.7 (65); Google dice hasta 7 días y se publica sola al aprobarse. Después: pasar el enlace a los testers, llegar a 12 apuntados durante 14 días y pedir producción.
- [ ] Web (31-dic): lleva el cartel «En proceso de aprobación por Google» (portada, formulario y preguntas). Quitarlo y cambiar «Muy pronto» cuando Mementos se publique.
Textos, respuestas, icono y gráfico en `tienda/`. Falta:
- [x] Capturas de la app real: hechas (30-dic) (datos inventados).
- App gratis y sin anuncios (condición de TMDB).
- [x] Play Console (30-dic): privacidad, anuncios, inicio de sesión, público (13+), seguridad de datos, ID de publicidad, gobierno, finanzas, salud, categoría, contacto y textos de la ficha (borrador).
- [x] Clasificación de contenido enviada (30-dic): PEGI 3, correo mementos@dagalab.es, «contenido en línea: sí».
- [x] Ficha: icono y gráfico subidos (30-dic).
- [x] Ficha: capturas subidas (30-dic): 7 de móvil y 8 de plegable, con datos inventados; sin tablet. Comprobado en Play Console: «Lista para enviar a revisión».
- [x] Ficha: recursos etiquetados como hechos con IA (Daniel, 30-dic). Ficha terminada.

- [ ] (31-dic) Google Play avisa de que el `.aab` lleva código nativo sin símbolos de depuración: añadirlos (`ndk.debugSymbolLevel` o subirlos aparte) para ver bien los fallos y ANR. No impide publicar.
