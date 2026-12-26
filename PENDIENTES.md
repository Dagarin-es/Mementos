# Pendientes (al 25-dic-2026, tras la 0.36.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.36.0 generada (25-dic): diario de Mementos (Agenda · Álbum · Resumen), notas del día, carátulas en el calendario y tres arreglos (ventana «Tu nota», «Añadir a una playlist», muñeco). **Sin probar por Daniel.** La 0.35.0 la dio por buena salvo lo arreglado aquí; Android Auto sin probar.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [ ] **Próxima versión (Daniel, 25-dic):** canción del móvil borrada que sigue en cola, playlist del móvil o ♥: si el servidor la tiene, suena la del servidor; si no, se salta y se marca «ya no está» (hoy no suena).

- [ ] **Android Auto, dos colas (Daniel, 26-dic):** una pestaña para la cola de podcasts y otra para la de música (hoy «En cola» solo le enseña la de podcasts). La de la sección que no suena sale de la cola guardada. Quedan cuatro pestañas: Podcasts, Música y las dos colas, con icono de silueta blanca.
- [ ] **Android Auto, quitar el botón «Episodio siguiente» (Daniel, 26-dic):** el de abajo a la derecha (`CMD_NEXT_EPISODE` en `refreshButtons`); despista. Anterior/siguiente del volante siguen igual.
- [ ] **Android Auto, botón para alternar (Daniel, 26-dic):** en el hueco de «Episodio siguiente», uno que cambie entre podcasts y música. Sonando un podcast, icono de nota: pasa a la cola de música. Sonando música, icono de micrófono: pasa a la de podcasts. Sigue en el punto donde estaba y deja guardada la otra cola. Si la otra está vacía, no sale.
- [ ] **Mementos, menú de arriba (Daniel, 26-dic):** Agenda · Álbum · Resumen y su botón, con el mismo diseño que el de Música (app y web). Va en la 0.37.0.

**Camino a la 1.0 (Daniel, 25-dic):** el diario unificado ya está (0.36.0). Falta probarlo y Android Auto.

**Por comprobar:**
- [ ] **0.36.0 en el móvil**: diario, notas, corcho, «atrás», carátulas del calendario, ventana de playlist y muñeco.
- [ ] **Android Auto (0.35.0)**: añadir a la cola, corazón, icono del panel, «Para ti», canciones del móvil, anterior/siguiente.
- [ ] **Series dejadas y Trakt** (0.33.0): probar la próxima vez que Daniel deje una serie y mirar en Ajustes → Trakt lo que contesta.
- [ ] Spotify: probar con el fichero real de Daniel. **Esperar a que él avise; no recordárselo.**

## Ideas y futuro (sin fecha, solo cuando Daniel lo pida)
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

