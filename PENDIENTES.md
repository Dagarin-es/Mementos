# Pendientes (al 23-dic-2026, tras la 0.27.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.27.0 **comprobada por Daniel (24-dic)**: todo correcto salvo «en pausa, pulsa otro: el anterior queda al final» (❌, ver la cola en Abierto; probar tanto si el pulsado ya estaba en la cola como si no). Sin marcar: la carátula en el coche. **23-dic: da por probado todo lo anterior a la 0.26.0.**
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [ ] **Mementos: animaciones y vídeo** (decidido 24-dic):
  - La pantalla se genera como ahora, con **más animaciones al hacer scroll**.
  - **Dos botones arriba a la derecha del Memento: foto y vídeo** (sustituyen al botón «Compartir como imagen» del final).
  - Vídeo **opcional**, vertical 9:16, animado con las fichas; se hace en el propio dispositivo. Dos opciones: **Compartir en Instagram** (preseleccionado en la app, `ACTION_SEND` con `com.instagram.android`; sin registrarse en Meta) o **Guardar vídeo**. En la web, el menú de compartir del navegador o descarga.
  - **Música: solo la de Mementos** (no del móvil ni generada). Al elegir, salen por defecto las carátulas de las canciones más escuchadas del periodo del Memento. También **silencio**.
  - Con música, **advertencia de derechos de autor antes de generar** el vídeo.
  - **Vídeo sincronizado con la música** elegida (cambios de ficha al ritmo).
  - Descartado el botón directo a historia/reel (pide ID de app de Meta).
- [ ] **Cola: al tocar uno que ya está en la cola desaparecen los de en medio** (24-dic, fallo de la app). Causa: `playQueueIndex` salta con `seekTo` y lo saltado queda por detrás del actual, donde la cola no lo enseña (sigue en el reproductor). **Daniel (24-dic): suena el tocado, ninguno se pierde y el que sonaba pasa al final** (sustituye a «queda el primero de lo que viene», 0.25.0). En app y web (`playQueueAt`), también desde las listas, widget y coche. Mismo criterio con «siguiente»: nada sin terminar queda escondido detrás. Con prueba del orden de la cola.
- [ ] **No se puede quitar de la cola lo que está cargado** (24-dic, fallo): la tarjeta «Suena ahora» no tiene X y `removeFromQueue` rechaza el actual (app); en la web, igual. «Vaciar» solo quita lo de detrás. **Decidido (24-dic)**: X en la tarjeta (app y web) que guarda el punto y lo quita; si hay más, se carga el siguiente en pausa; si no, el reproductor y el widget quedan vacíos y no vuelve al reabrir la app (`restaurarUltimo`, `ultimo` de la web).
- [ ] **Sincronizar la cola de podcasts** (pedido el 24-dic): viaja entre móvil y web con su orden y lo que está sonando; gana el último cambio. Al pausar en uno, se sigue en el otro donde estaba. La cola de música, más adelante.
- [ ] Mementos, lo que queda fuera: historial antiguo de Navidrome (`GET /api/scrobble`, sin probar), páginas de libros, categoría de podcasts.
- [ ] Bajar en el reproductor = cerrar (parte de «Deshacer», sin hacer). Android Auto «En cola» salta sin reordenar (la app y la web sí dejan lo anterior el primero).

## Ideas y futuro (sin fecha, solo cuando Daniel lo pida)
- **Libros**: ver el apartado de Calibre-Web arriba; llevará corazón (`liked`) y vista de corazones como Series y Películas.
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
- Música suelta del móvil (MP3 en el teléfono): descartada por Daniel (24-dic).
- Contacto de la landing: `mementos@dagarin.com`.

## Antes de publicar en Google Play (Daniel quiere publicarla; revisado el 22-dic-2026)
- [x] «Certificado propio» por huella (0.26.0).
- [ ] `targetSdk`/`compileSdk` 36 (ahora 35); probablemente haya que subir AGP.
- [ ] Generar `.aab` además de la APK.
- [ ] Política de privacidad en una web pública y formulario de «Seguridad de los datos».
- [ ] Atribución de TMDB en la app (logo y aviso); app gratis y sin anuncios (si no, acuerdo comercial con TMDB).
- [ ] Cuenta de desarrollador: si es personal y nueva, prueba cerrada con 12 personas durante 14 días antes de publicar.
- Sincronización: sin registro de cuentas en la app (así no se exige borrado de cuenta); recomendar HTTPS.

