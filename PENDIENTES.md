# Pendientes (al 20-dic-2026, tras la 0.22.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.22.0 generada (zip + PDF). Daniel debe revisarla en el móvil (PDF de comprobaciones). **Android Auto no lo ha revisado**; no insistir.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [x] **Hecho en `main`, sin versión** (Daniel, 20-dic-2026): calendario rehecho (app y web): cabecera como Series (sin «volver»; a la derecha + Seguir, Mes, Agenda y Hoy en la píldora), sin Vistos/Próximos (siempre sale todo), filtros de tipo (Series, Pelis, Libros, Podcasts, Música) en una línea con el formato del selector de Series (solo texto, `SegmentedMulti`), pulsar el mes = ir a hoy, número del día e iconos más grandes con más aire. Sin ver en móvil.
- [x] **Hecho en `main`, sin versión** (Daniel, 20-dic-2026): series/películas **dejadas** admiten comentario (la nota sigue solo con Visto); pulsar una **temporada** abre su ficha (carátula, estreno, sinopsis, progreso, marcar entera, Cerrar; la flecha despliega los capítulos) y pulsar un **capítulo** abre su ficha (imagen, sinopsis, Marcar visto/Desmarcar, Cerrar; la casilla sigue marcando). App y web (servidor: `/api/tmdb/tv/:id/temporada/:n/info`). Sin ver en móvil.
- [x] **Hecho en `main`, sin versión** (Daniel, 20-dic-2026): gestos con la banda de color a toda la altura de la fila (`matchParentSize`); aviso de descarga «Descargando…» con wifi (si no, «Sin wifi: se descargará cuando te conectes»); series nuevas sin «próximo capítulo» en TMDB salen en el calendario con el estreno de su temporada o de la serie (app y servidor), y al añadir una serie se olvida su caché. Sin ver en móvil.
- [x] **Hecho en `main`, sin versión** (Daniel, 20-dic-2026): Ajustes → General → Gestos con píldoras de color y flechas grandes como en Agendario (← verde, → rojo). Sin ver en móvil.
- [x] **Hecho en `main`, sin versión** (Daniel, 20-dic-2026): **carátulas de Calibre-Web**: sus imágenes piden usuario y contraseña, y la app y la web las cargaban sin ellos. Ahora la importación las baja con tus credenciales (app: reducidas a `filesDir/portadas`; servidor: `DATA_DIR/portadas`, servidas en `/api/portadas/…`) y también acepta la miniatura OPDS. Al volver a importar, rellena solo la carátula de los libros que no la tienen; nada más se toca. Sin probar contra tu Calibre-Web.
- [ ] **Revisar la 0.21.0 y la 0.22.0 en el móvil** (gestos, avisos de estreno, copia automática, descargas, calendario; y de la 0.22: Libros, Calibre-Web, vista previa, Capítulos, Novedades→En cola, búsqueda Fuera, widget de cola).
- [ ] **«Deshacer»** tras un gesto (hoy el mismo gesto lo revierte). Bajar en el reproductor = cerrar: no hecho.
- [ ] **Avisos de estreno**: elegir la **hora** del aviso (hoy se comprueba cada 6 h); sin avisos en la web.
- [ ] **Pantalla «Mementos»** (diario unido de la fase 3: línea de tiempo con todo lo visto y escuchado). Hoy solo icono + «próximamente»; Daniel aún no ha definido qué lleva.
- [ ] «Tu año en Mementos»: solo idea futura.
- [ ] Libros: páginas leídas y avisos como los demás (no hechos en la 0.22.0).

## Sin confirmar contra servicios reales
- 0.22.0: OPDS de Calibre-Web (`/opds/readbooks`, `/opds/books/letter/00`) contra su instancia; Google Books sin clave; Trakt `next_episode` como respaldo de fechas; widget de cola (la barra solo se actualiza al pausar, cambiar de pista o de cola).
- Trakt: flujo PKCE y progreso por serie a escala (429). Series dejadas (`POST /users/hidden/dropped`): **confirmado por Daniel el 20-dic-2026**.
- Navidrome 0.65: la carátula de playlist transparente sí funciona (confirmado el 19-dic).

## Si algo falla, lo más probable
- Ocultar «dejada» en Trakt; «Traer ahora» con muchas páginas (límite 429); el marcado de estreno por capítulo en series largas (muchas llamadas a TMDB).

## Ideas y futuro (sin fecha, solo cuando Daniel lo pida)
- **Libros**: ver el apartado de Calibre-Web arriba; llevará corazón (`liked`) y vista de corazones como Series y Películas.
- **Diario unido (fase 3)**: línea de tiempo con podcasts, música, series, películas y libros usando las fechas de visionado/escucha; no perderlas ni sobrescribirlas.
- **Sincronización app ↔ servidor** (decidido, sin hacer): ajustes de servidor en la app; la primera vez manda la app, después gana el cambio más reciente; suscripciones, listas, posiciones y escuchados; datos por usuario en el servidor.
- App de Windows (la web empaquetada o PWA instalable).
- Estadísticas unidas con el origen de cada escucha (depende de la sincronización).
- Minirreproductor web como ventana propia con el audio (aparcado).
- Subir Media3 y Compose (piden AGP 9.1: versión propia); hoy Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1.

- **Tu año en Mementos** (resumen anual): de podcasts, música, series, películas…, **por separado y todo junto**. Se calcula con las fechas del diario (por eso conviene guardar cada escucha de música con su fecha cuanto antes).

## Aparcado / descartado
- Descartados el 20-dic-2026: botón «+1 capítulo» en la lista de series (no se ven series en Mementos); notificaciones de episodios nuevos (se usa Novedades + contador de nuevos).
- Episodio «Exceso en la cadena de subcontratación» de «Están locos estos romanos» que no suena en la web (en la app sí): aparcado por Daniel.
- Descartados: nivelar volumen, saltar silencios, velocidad por podcast, capítulos incrustados en MP3, escribir etiquetas en archivos de música / carpeta de música / MusicBrainz (no volver a proponerlo).
- Contacto de la landing: `mementos@dagarin.com`.

