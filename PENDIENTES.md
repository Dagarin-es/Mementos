# Pendientes (al 25-dic-2026, tras la 0.32.1)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.32.1 generada (25-dic): arreglos de las animaciones del reproductor. **Sin probar por Daniel** (su checklist en PDF incluye lo de la 0.32.0).
- 0.31.0 y 0.30.1 probadas (24-dic), todo bien. Sin marcar desde antes: la carátula en el coche (0.27.0).
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [x] Web: en la cabecera de temporada el título va pegado a la carátula. En `main` (25-dic), sin versión.
- [ ] **Series dejadas y Trakt** (25-dic): no se sincronizan bien. Sentido: dejadas en Mementos que no aparecen en Trakt (quizá las que no tienen capítulos vistos, sin confirmar). Visto en el código: «Subir todo a Trakt» no sube las dejadas, y las marcadas antes de conectar Trakt no llegan nunca; los errores al leer o mandar las dejadas se callan. Al hacerlo: que «Subir todo» las incluya, que se vea lo que contesta Trakt y que «Comprobar una serie» mire la lista de dejadas. Daniel ya las corrigió a mano en Trakt: lo probará la próxima vez que deje una serie (25-dic).
- [ ] **Fichero para Trakt** (25-dic): en Exportar (app y web), un fichero para subirlo en el importador de Trakt, sin conectar. Admite CSV (`tmdb_id`, `watched_at`, `watchlisted_at`, `rating`, `rated_at`); confirmar el formato de los capítulos y probarlo con un fichero real.
- [ ] **Animación mientras se genera el memento** (25-dic): un muñequito buscando en un baúl de recuerdos y sacando fotos, vídeos, libros… (`web/src/mementos/`, vale para app y web).
- [x] Exportar pasa a Ajustes → General → **Sincronización** (app y web). Hecho en `main` (25-dic), **sin versión**.
- [x] Web: la cabecera de temporada en la ficha de una serie salía con el borde inferior redondeado. Arreglado en `main` (25-dic), **sin versión**: irá en la próxima.
- [ ] **Música del propio móvil** (los archivos que hay en el teléfono): anunciada en la página como «Próximamente» (24-dic). **Daniel quiere hacerlo en breve.** Sin diseñar; preguntar antes.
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

