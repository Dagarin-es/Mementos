# Pendientes (al 20-dic-2026, tras la 0.18.8)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.18.8 entregada (zip + PDF) y subida a `main`; nada a medias en el código. Daniel confirmó que la importación de series de Trakt funciona (0.18.7).
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Pedido para la próxima versión (20-dic-2026, sin generar)
- [ ] **Serie dejada a medias con temporadas completas vistas**: aparece en las dos listas, Vistas (con las temporadas completas) y Dejadas (con el resto). Nunca como pendiente.
- [ ] **Películas**: al marcar como vista no sale la opción de la fecha (día de estreno, hoy u otra). Revisar app y web.
- [ ] **Orden en las listas de Series (y Películas)**: por fecha de visionado o alfabético, ascendente y descendente. App y web.
- [ ] **Calendario web**: más pequeño; días con visionados bien marcados; la lista de lo visto ese día más destacada.
- [ ] **Buscar**: botón de búsqueda en Series y en Películas (app y web).
- [ ] **Ficha de serie o película**: enlaces para ir a TMDB y a Trakt.
- [ ] **Calendario de próximos estrenos** (idea, falta decidir): series empezadas y no dejadas con fecha de la siguiente temporada o capítulo (TMDB `next_episode_to_air` / fechas de temporada), más series y películas que quiera ver (pendientes, con fecha de estreno). Preguntar a Daniel antes de hacerlo: ¿calendario aparte o sobre el actual?, ¿incluir estrenos de películas pendientes?

## Probar la 0.18.8 (lo primero)
- [ ] Serie con varias temporadas → Visto → «Día de estreno de cada capítulo»: cada capítulo con su fecha; si quedan sin emitir, sigue en Viendo con aviso.
- [ ] Estado «Dejada» en Series y Películas (pestaña «Dejadas»); en Trakt debe quedar oculta y no como pendiente (**`POST /users/hidden/dropped` sin confirmar**; si falla, usa `progress_watched`).
- [ ] Trakt «Traer ahora»: trae todas las páginas (llegan más series y notas que antes) y las dejadas en Trakt entran como «Dejada».
- [ ] Ficha (app y web): fecha bajo la carátula, corazón junto al título, botones a la derecha centrados, «cambiar» visible.
- [ ] Botón Sincronizar junto al calendario (app y web).
- [ ] Lista de series: temporadas, capítulos, última vez, nota, corazón y próxima emisión.
- [ ] Web: sin óvalo al pasar el ratón por los mosaicos.
- [ ] Web (Docker): `bash /opt/actualizar-mementos.sh`.

## Sin probar de versiones anteriores (van en el PDF)
- [ ] **Android Auto entero** (apartado aparte): raíz Podcasts | Música, capítulos con anterior/siguiente, carátula y título por capítulo, botones de salto, corazón y siguiente, carpetas con icono, Corazones, carpeta Música (sigue con el resto del álbum o playlist), tarjeta dividida y panel ancho.
- [ ] 0.17: Ajustes → Series y películas (TMDB); búsqueda, capítulos, nota y comentario; añadir a mano; quitar pestañas (una, todas, Podcasts); widgets sin «Música y Podcasts».
- [ ] 0.18: corazón en Series y Películas, película Visto con fecha, serie con fecha por capítulo, calendario, mosaico/lista, Trakt (conectar, copiar código, abrir, comprobar ya), notas y fechas traídas, lo nuevo se manda a Trakt, copia de seguridad conserva corazón, estreno y fechas.
- [ ] 0.16: notas con estrellas en episodio y canción (7 → 4 estrellas en Navidrome); pestaña ♥ (8+) y En cola con icono; música recordada al cerrar; deslizar entre secciones; widgets Seguir escuchando 2×1 y Novedades; minirreproductor web.
- Formato del PDF de comprobaciones: casillas **en blanco**, **Android Auto en un apartado independiente**, quitar lo que Daniel ya marcó, y mantener las novedades de la versión + lo sin marcar de las anteriores.

## Sin confirmar contra servicios reales
- Trakt: orden para ocultar series dejadas (`POST /users/hidden/dropped` y `/remove`, con alternativa `progress_watched`); flujo PKCE; progreso por serie a escala (429).
- Navidrome 0.65: la carátula de playlist transparente sí funciona (confirmado el 19-dic).

## Si algo falla en la 0.18.8, lo más probable
- Ocultar «dejada» en Trakt; «Traer ahora» con muchas páginas (límite 429); el marcado de estreno por capítulo en series largas (muchas llamadas a TMDB).

## Ideas y futuro (sin fecha, solo cuando Daniel lo pida)
- **Libros**: sección aún «próximamente»; llevará corazón (`liked`) y vista de corazones como Series y Películas.
- **Diario unido (fase 3)**: línea de tiempo con podcasts, música, series, películas y libros usando las fechas de visionado/escucha; no perderlas ni sobrescribirlas.
- **Sincronización app ↔ servidor** (decidido, sin hacer): ajustes de servidor en la app; la primera vez manda la app, después gana el cambio más reciente; suscripciones, listas, posiciones y escuchados; datos por usuario en el servidor.
- App de Windows (la web empaquetada o PWA instalable).
- Estadísticas unidas con el origen de cada escucha (depende de la sincronización).
- Minirreproductor web como ventana propia con el audio (aparcado).
- Subir Media3 y Compose (piden AGP 9.1: versión propia); hoy Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1.

## Aparcado / descartado
- Episodio «Exceso en la cadena de subcontratación» de «Están locos estos romanos» que no suena en la web (en la app sí): aparcado por Daniel.
- Descartados: nivelar volumen, saltar silencios, velocidad por podcast, capítulos incrustados en MP3, escribir etiquetas en archivos de música / carpeta de música / MusicBrainz (no volver a proponerlo).
- Contacto de la landing: `mementos@dagarin.com`.
