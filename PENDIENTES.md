# Pendientes (al 30-dic-2026, tras la 1.0.5)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Lentitud de la música en el coche
- Hecho en la 1.0.4: playlists, álbumes y artistas guardados en el móvil.
- [ ] Caché de canciones escuchadas: sin decidir.
- [ ] Daniel prueba en casa `ND_IMAGECACHESIZE=500MB` en Navidrome (su caché de carátulas reducidas es de 100 MB de serie).

## Estado
- 1.0.0 rehecha el 28-dic-2026 (widgets, Spotify, espera del diario, vídeo). Publicadas después la 1.0.1, la 1.0.2, la 1.0.3, la 1.0.4 y la 1.0.5.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [ ] (31-dic) Con una carpeta de música muy grande, la app se quedó colgada al descargar un pódcast. Causa probable, sin confirmar: al catalogar, `MusicaLocal.catalogar` vuelve a leer e indexar TODO el catálogo cada 200 canciones o 4 s. Arreglo: recargar mucho menos (p. ej. cada 30 s y al final) y no indexar lo ya indexado.
- [ ] (31-dic) «Quitar la carpeta» mientras ordena no hace nada: `olvidarCarpeta` espera al catalogado, `recorrer` no atiende la cancelación, y la orden va en el ámbito de la pantalla (se pierde al salir). Arreglo: quitar en el ámbito de la app, comprobar la cancelación al recorrer y quitar la carpeta al momento en la interfaz.
- [ ] (31-dic) Tras quitar la carpeta no se podía reproducir un pódcast hasta poner una canción (que desde entonces va bien). Visto en el código: `olvidarCarpeta` no saca de la cola (reproductor y guardada) las canciones del móvil. Sin confirmar que sea la causa: falta el Diagnóstico de Daniel.
- Órdenes de voz en el coche: probadas por Daniel, funcionan.
(No generar versión hasta que Daniel diga «genera».)

- [x] Carátulas como antes de la 1.0.0 (30-dic): a Android Auto se le da la dirección de la imagen, sin caché propia, sin retocar ni incrustar. Hecho en la 1.0.5.
- [x] Probado en el coche (1.0.5, 30-dic): las carátulas y el coche funcionan. Daniel: «ya la podemos dar por buena».
- [ ] Menú inferior en móviles estrechos (unos 360 dp de ancho) con las seis secciones: la palabra «Mementos» sale cortada (visto al hacer las capturas, 30-dic). Para la próxima versión.
- [ ] Arranque lento (un par de segundos, música en calidad original): mirar «Arranque en el coche» y «Última lista del coche» en el Diagnóstico.
- [ ] Búsqueda de música (31-dic): que busque también en el nombre de las playlists (app y web; lupa de Música y búsqueda global).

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
En marcha desde el 30-dic: Mementos ahora; Rebotica cuando esté lista.

- [x] App creada en Play Console (30-dic): «Mementos: pódcast y recuerdos», `es.dagarin.mementos`, es-ES, gratis; protección automática de Google activada (la de serie).
- Confirmado en su panel: hace falta prueba cerrada con 12 probadores durante 14 días antes de pedir producción.
- [ ] Buscar los 12 probadores.
- [x] Clave de firma: la actual de Daniel, subida a Play App Signing (30-dic; huella SHA-256 36:E1:D8:AE…, igual que la APK 1.0.5). Es también la clave de subida: el `.aab` de GitHub vale tal cual.
- [x] Prueba interna: publicada la 63 (1.0.5) el 30-dic. Falta elegir probadores. La próxima subida necesita un número de versión mayor.
- Listas de correo en Play Console: «Solo Daniel» (1) y «Testers Lite» (28). Las dos puestas en la prueba cerrada; nadie recibe aviso hasta que se les pase el enlace.
- [ ] Prueba cerrada montada el 31-dic SIN ENVIAR (15 cambios en «Resumen de publicación»): 178 países, las dos listas de testers, comentarios a mementos@dagalab.es, versión 63 (1.0.5) y declaración de servicios en primer plano. Falta el OK de Daniel para enviar.
- [ ] Vídeo de la declaración (https://youtube.com/shorts/VqHbmECeuLY, oculto): sale una notificación de FreeStyle Libre 2 en 0:12 y 0:53 y no se ve la descarga de un pódcast. Decidir si se envía así o se regraba.
- [ ] Mañana (31-dic): recuperar el `.jks`, alias y contraseña de los secretos de GitHub, cifrados con una contraseña temporal larga, y guardarlos en Vaultwarden (opción A elegida por Daniel). Después borrar ese secreto temporal.
Textos, respuestas, icono y gráfico en `tienda/`. Falta:
- [x] Capturas de la app real: hechas (30-dic), generadas con la rama temporal `capturas-tienda` (se puede borrar).
- App gratis y sin anuncios (condición de TMDB).
- [x] Play Console (30-dic): privacidad, anuncios, inicio de sesión, público (13+), seguridad de datos, ID de publicidad, gobierno, finanzas, salud, categoría, contacto y textos de la ficha (borrador).
- [x] Clasificación de contenido enviada (30-dic): PEGI 3, correo mementos@dagalab.es, «contenido en línea: sí».
- [x] Ficha: icono y gráfico subidos (30-dic).
- [x] Ficha: capturas subidas (30-dic): 7 de móvil y 8 de plegable, con datos inventados; sin tablet. Comprobado en Play Console: «Lista para enviar a revisión».
- [x] Ficha: recursos etiquetados como hechos con IA (Daniel, 30-dic). Ficha terminada.
