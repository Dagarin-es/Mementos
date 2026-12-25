# Pendientes (al 25-dic-2026, tras la 0.35.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.35.0 generada (25-dic): música del móvil, playlists del móvil, colas separadas, corazón en canciones y cambios del coche. **Probada por Daniel (25-dic): todo bien salvo lo apuntado abajo; Android Auto sin probar.**
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
**Pedido el 25-dic para la siguiente versión (sin programar, esperar «genera»):**
- [ ] **Web: ventana «Tu nota»** (al pulsar las estrellas): sobra la barra de desplazamiento lateral.
- [ ] **Ventana «Añadir a una playlist»**: diseño anticuado, sin cristal en ningún botón. Rehacerla con las piezas de cristal (app y web).
- [ ] **Muñeco de «Ordenando tu música»** (le gusta): más pequeño y con el fondo transparente, sin recuadro encima de la interfaz.
- [ ] **Propuesto por Claude, sin confirmar:** canción del móvil borrada que sigue en cola, playlist del móvil o ♥: saltarla al reproducir, marcarla «ya no está» y usar la del servidor si la tiene (hoy no suena).

**Camino a la 1.0 (Daniel, 25-dic):** antes de la 1.0, una versión con el **diario unificado** (línea de tiempo con podcasts, música, series, películas y libros, con las fechas de visionado/escucha). Diseño decidido (25-dic): pestañas Agenda · Álbum · Resumen en Mementos; ver `diseno/diario/README.md` (nombres por confirmar). Lo de arriba y Android Auto, también antes de la 1.0.

**Por comprobar:**
- [ ] **Android Auto (0.35.0)**: añadir a la cola, corazón, icono del panel, «Para ti», canciones del móvil, anterior/siguiente.
- [ ] **Series dejadas y Trakt** (0.33.0): probar la próxima vez que Daniel deje una serie y mirar en Ajustes → Trakt lo que contesta.
- [x] «Subir todo a Trakt»: Daniel lo da por bueno (25-dic).
- [ ] Spotify: probar con el fichero real de Daniel. **Esperar a que él avise; no recordárselo.**

## Ideas y futuro (sin fecha, solo cuando Daniel lo pida)
- **Diario unido (fase 3)**: línea de tiempo con podcasts, música, series, películas y libros usando las fechas de visionado/escucha; no perderlas ni sobrescribirlas.
- Estadísticas unidas con el origen de cada escucha.
- Minirreproductor web como ventana propia con el audio (aparcado).
- Subir Media3 y Compose (piden AGP 9.1: versión propia); hoy Media3 1.9.5, BOM 2026.06.01, Glance 1.1.1.

- **Tu año en Mementos** (resumen anual): de podcasts, música, series, películas…, **por separado y todo junto**. Se calcula con las fechas del diario (por eso conviene guardar cada escucha de música con su fecha cuanto antes).

## Aparcado / descartado
- **App de Windows** propia: descartada (25-dic); la web se instala como app desde Edge o Chrome (también en Mac).
- **Alexa** (skill para pedir música y podcasts): olvidada por Daniel (25-dic).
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

