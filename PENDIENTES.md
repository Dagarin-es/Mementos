# Pendientes (al 25-dic-2026, tras la 0.34.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.34.0 generada (25-dic): cambios de Android Auto. **Las 4 pestañas en el coche, descartadas por Daniel.**
- 0.33.1 generada (25-dic): punto de escucha en la cola. **Probada por Daniel en el coche: perfecta.**
- **0.33.0 terminada y dada por buena por Daniel (25-dic).** Siguiente versión, en un chat nuevo.
- Carátulas en Android Auto: bien (Daniel, 25-dic). Sin probar aún: las series dejadas en Trakt (cuando deje una).
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
**Para la siguiente versión (0.35.0, decidido el 25-dic): todo lo de abajo hasta «Música local» entra junto.** (Anterior/siguiente en canciones ya va en la 0.34.0.)
- [ ] **Coche: añadir a la cola** (Daniel, 25-dic): una playlist o una canción a la cola de música, un episodio a la de podcasts. Hoy tocar un episodio con algo sonando ya lo añade; tocar una canción sustituye la cola por el álbum. Las acciones propias en las listas suelen no estar disponibles en Android Auto del móvil. Hacer: fila «Añadir a la cola» al principio de cada álbum y playlist, y que tocar una canción la añada.
- [ ] **Corazón en canciones** (Daniel, 25-dic): no hace nada (solo está programado para episodios, en móvil y coche). En la 0.34.0 desaparece del coche con canciones. Propuesta: corazón = nota 8 (favorita); quitarlo = sin nota; si ya tiene 8 o más sale lleno.
- [ ] **Coche: icono de Mementos en la tarjeta del panel** (Daniel, 25-dic; como Symfonium): ahora sale un play genérico. Falta `androidx.car.app.TintableAttributionIcon` en el manifiesto con un vectorial monocromo.
- [ ] **Coche: «Para ti» sigue sin enseñar la cola** (0.34.0, Daniel 25-dic). No se sabe si el coche pide la raíz de sugerencias: añadir registro en Diagnóstico. Según Google, «Para ti» son recomendaciones para cuando no suena nada.
- [ ] **Barra de progreso en música** (25-dic): confirmado en Diagnóstico: «el audio dice nada, no se puede saltar» (ficha 4:45). Es el audio convertido al vuelo. Confirmado por Daniel: con formato original la barra sale. La duración de la ficha (0.34.0) no bastó. La barra tiene que salir **también convirtiendo**; si no se consigue, avisar a Daniel (alternativa: usar siempre el original). Arreglo a probar: pedir MP3 con `estimateContentLength=true` y activar el salto por tasa constante en ExoPlayer.
- [ ] **Música y podcasts sin mezclarse en la cola**: tocar un episodio mientras suena música lo lleva a la cola de podcasts (hoy se añade a la de música). En el coche hay una sola cola.
- [ ] **Series dejadas y Trakt** (0.33.0): probar la próxima vez que Daniel deje una serie y mirar en Ajustes → Trakt lo que contesta.
- [ ] **Música local, la del propio móvil** (Daniel, 25-dic). Pedido:
  - Elegir en la app una carpeta con los MP3 y que Mementos la catalogue.
  - Puede tardar: se hace en segundo plano y se puede seguir usando la app. Abajo a la derecha, encima de la pantalla sin estorbar, el muñeco del baúl mirando canciones y colocándolas en una estantería, con un mensaje de que está ordenando.
  - En las listas, las canciones locales llevan un icono (móvil o disco guardado).
  - La búsqueda enseña las del servidor y las locales; con servidor configurado, filtro «solo locales».
  - Solo lectura: no se escriben etiquetas.
  - Decidido (25-dic): canciones locales **mezcladas** en Álbumes y Artistas; si está en el servidor y en el móvil sale **una sola vez** y suena la del móvil; **playlists con canciones del móvil ya en esta versión**.
  - Propuesto por Claude (cambiable): carpeta en Ajustes → Música, con subcarpetas; MP3, FLAC, M4A y similares; nuevas al abrir la app; icono de móvil; catalogación también con la app cerrada; sin servidor, Música funciona solo con lo local; cola, notas, corazón, historial y coche como las demás; las playlists del móvil admiten locales y del servidor, y entran en la copia de seguridad; las del servidor solo canciones del servidor; a la web no viajan las canciones que solo están en el móvil.
  - Sin programar: esperar «genera».
- [ ] «Subir todo a Trakt»: sin probar contra Trakt real.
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

