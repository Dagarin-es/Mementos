# Pendientes (al 24-dic-2026, tras la 0.31.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.31.0 y 0.30.1 **probadas por Daniel** (24-dic, checklist): todo bien (vídeo, cola de música, deslizar para bajar, historial de Navidrome). Después pidió retoques del panel del vídeo (abajo).
- 0.30.0 **probada por Daniel** (24-dic): nombre, pantalla completa, web y Jellyfin a medias, todo bien.
- Sin marcar desde antes: la carátula en el coche (0.27.0).
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [ ] **En curso (24-dic)**: fichas de Mementos de páginas de libros y categorías de podcasts; Exportar (abajo); Ajustes → General partido en pestañas **Apariencia / Sincronización / Varios** (app y web).
- [ ] **Notas de los podcasts**: los enlaces que haya en las notas se tienen que poder pulsar (revisar todos los sitios donde salen, app y web).
- [ ] **Vídeo de Mementos**: el cartel «Muy pronto podrás crear tus propios mementos. Visita dagarin.es/mementos» pasa a ser una tarjeta más **al final**, no un banner durante todo el vídeo.
- [ ] **Reproductor (app)**, pedido el 24-dic tras la 0.31.0:
  - Al bajar el reproductor grande, que la barra pequeña aparezca con una animación suave (deslizando), no con un fundido.
  - Que la barra pequeña se pueda quitar deslizándola hacia abajo, con animación: se oculta detrás del menú inferior.
  - Si hay algo en reproducción al quitarla, sale un botón de play en el icono de Podcasts o de Música del menú, según lo que suene. Si no hay nada, desaparece sin más.
  - Confirmado (24-dic): tocar el play **recupera la barra** (el resto del icono abre la sección); en pausa **también sale** el play.
- [x] Panel del vídeo (app): no cortarse por abajo, los dos botones en la misma línea y arreglar la miniatura. Hecho en `main`, sin versión ni probar en el móvil.
- [ ] **Música del propio móvil** (los archivos que hay en el teléfono): anunciada en la página como «Próximamente» (24-dic). **Daniel quiere hacerlo en breve.** Sin diseñar; preguntar antes.
- [ ] **Exportar** (pedido por Daniel el 24-dic, «todo lo posible»): apartado «Exportar» en **Ajustes**, junto a la copia de seguridad, en app y web (la app, sin necesitar el servidor).
  - Trakt: botón «Subir todo» (historial anterior con fechas, notas y pendientes a la watchlist), sin duplicar lo que ya está; revisar los límites de las cuentas gratuitas.
  - Películas: CSV de Letterboxd (id de TMDB, fecha, nota de 10, revisionados).
  - Libros: CSV con formato Goodreads (lo importa StoryGraph). Solo el fichero, sin conexión con Goodreads.
  - Playlists de música: M3U.
  - Podcasts: OPML con carpetas por lista.
  - Todo: CSV para Excel o Sheets (series, películas, libros y escuchas).
  - Comprobar el formato vigente de cada destino antes de hacerlo.
- [ ] Mementos, lo que queda fuera: páginas de libros, categoría de podcasts.
- [ ] Spotify: probar con el fichero real de Daniel. **Esperar a que él avise; no recordárselo.**

## Ideas y futuro (sin fecha, solo cuando Daniel lo pida)
- **Diario unido (fase 3)**: línea de tiempo con podcasts, música, series, películas y libros usando las fechas de visionado/escucha; no perderlas ni sobrescribirlas.
- App de Windows (la web empaquetada o PWA instalable).
- Estadísticas unidas con el origen de cada escucha.
- Minirreproductor web como ventana propia con el audio (aparcado).
- Subir Media3 y Compose (piden AGP 9.1: versión propia); hoy Media3 1.9.5, BOM 2026.06.01, Glance 1.1.1.

- **Tu año en Mementos** (resumen anual): de podcasts, música, series, películas…, **por separado y todo junto**. Se calcula con las fechas del diario (por eso conviene guardar cada escucha de música con su fecha cuanto antes).

## Aparcado / descartado
- Descartados el 20-dic-2026: botón «+1 capítulo» en la lista de series (no se ven series en Mementos); notificaciones de episodios nuevos (se usa Novedades + contador de nuevos).
- Episodio «Exceso en la cadena de subcontratación» de «Están locos estos romanos» que no suena en la web (en la app sí): aparcado por Daniel.
- Descartados: nivelar volumen, saltar silencios, velocidad por podcast, capítulos incrustados en MP3, escribir etiquetas en archivos de música / carpeta de música / MusicBrainz (no volver a proponerlo).
- Música suelta del móvil **como fondo del vídeo** de Mementos: descartada (24-dic).
- Contacto de la landing: `mementos@dagarin.com`.

## Antes de publicar en Google Play (Daniel quiere publicarla; revisado el 22-dic-2026)
- [x] «Certificado propio» por huella (0.26.0).
- [ ] `targetSdk`/`compileSdk` 36 (ahora 35); probablemente haya que subir AGP.
- [ ] Generar `.aab` además de la APK.
- [ ] Política de privacidad en una web pública y formulario de «Seguridad de los datos».
- [ ] Atribución de TMDB en la app (logo y aviso); app gratis y sin anuncios (si no, acuerdo comercial con TMDB).
- [ ] Cuenta de desarrollador: si es personal y nueva, prueba cerrada con 12 personas durante 14 días antes de publicar.
- Sincronización: sin registro de cuentas en la app (así no se exige borrado de cuenta); recomendar HTTPS.

