# Pendientes (al 24-dic-2026, tras la 0.29.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.29.0 entregada (Rebobina): **sin comprobar por Daniel**.
- 0.28.0 sin comprobar: compartir el vídeo en Instagram, cola (en pausa y en Android Auto) y sincronización de la cola.
- Sin marcar desde antes: la carátula en el coche (0.27.0). **23-dic: da por probado todo lo anterior a la 0.26.0.**
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [ ] Sincronizar la cola de música entre móvil y web (la de podcasts ya).
- [ ] Rebobina, lo que queda fuera: historial antiguo de Navidrome (`GET /api/scrobble`, sin probar), páginas de libros, categoría de podcasts.
- [ ] Spotify: **importar solo el historial antiguo** («historial ampliado» que se pide a Spotify), en Ajustes → Música, app y web, con tutorial dentro (con enlace directo a https://www.spotify.com/es/account/privacy/). Se elige el .zip; solo canciones de 30 s o más (sin podcasts); repetir la importación no duplica; las escuchas van al diario, calendario y Rebobina. Carátulas: Navidrome y, si no está, Apple. Falta un archivo real de Daniel para ajustar el formato.
- [ ] Jellyfin: traer lo que está a medias (series y películas), marcarlo como **Viendo** y mostrar en la ficha y la lista el punto por el que va («T2 E5 · 23:10 de 45:00», con barra). Se actualiza al sincronizar y, si se puede, al abrir la ficha. Solo lectura, app y web.
- [ ] Bajar en el reproductor = cerrar (parte de «Deshacer», sin hacer).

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

