# Pendientes (al 24-dic-2026, tras la 0.28.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.28.0 **sin comprobar por Daniel**: vídeo y compartir en Instagram, cola (también en pausa y en Android Auto) y sincronización de la cola.
- Sin marcar desde antes: la carátula en el coche (0.27.0). **23-dic: da por probado todo lo anterior a la 0.26.0.**
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [ ] **Mementos pasa a llamarse «Rebobina»** (24-dic), en formato de historias (referencia: vídeo de Spark Re:cap que mandó Daniel): portada con nombre y periodo; una plantilla por pantalla completa; barra de avance arriba; avanzar/retroceder tocando o deslizando (arriba/abajo o izquierda/derecha) y flechas en la web, con transición suave; cada elemento entra escalonado; etiqueta, cifra grande, explicación y un gráfico animado; título final («tu tipo») y resumen en baldosas de cristal. Colores índigo de la app. **La foto comparte la pantalla que se está viendo** (sustituye a la imagen larga). Aprobado el FORMATO de historias (24-dic): rehacer las plantillas así, con animaciones, pero con la **estética gráfica actual de Mementos** (polaroids, tonos variados del color del icono, letra manuscrita, materiales: ticket, estantería, marquesina…), no la índigo de la primera maqueta.
  - 10 plantillas nuevas (hasta 50), maquetadas: racha, día récord, máquina del tiempo (décadas), caras conocidas (reparto), géneros, el crítico (reparto de notas), recién salido (lo que tardas en oír lo nuevo), caras nuevas (descubrimientos), antes y ahora (periodo anterior), verdad o mentira (se juega tocando).
- [ ] **«Ordenar» igual en todas partes** (24-dic): junto a las pestañas, a la derecha de la lupa, en web y app (como está hoy en series, películas y libros en la web). **Aprobado**: solo el icono, para que quepa en el móvil. Falta en: Podcasts (web: fila aparte en Novedades y Podcasts; app: en la cabecera), Series/Películas/Libros en la app (cabecera) y **Música, que hoy no tiene ordenar** (añadirlo: álbumes por título, artista, año o añadidos recientemente; artistas y playlists por nombre).
- [ ] **Letra de «¿qué quieres recordar?» y «¿de cuándo?»** (24-dic): elegida **Fraunces cursiva** (600). Solo en esas dos preguntas.
- [ ] **Mementos, botones solo icono** (24-dic): Series, Películas, Podcasts, Música y Libros en una sola línea, sin texto (con `aria-label`/`title`).
- [ ] **Mementos, botones de la pantalla generada en la cabecera** (24-dic): elegir, otra versión, foto y vídeo, solo icono, en la píldora de la cabecera (web `CabAcciones`; app `SectionHeader` con puente al WebView), para tenerlos al desplazarse.
- [ ] Sincronizar la cola de música entre móvil y web (la de podcasts ya).
- [ ] Mementos, lo que queda fuera: historial antiguo de Navidrome (`GET /api/scrobble`, sin probar), páginas de libros, categoría de podcasts.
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

