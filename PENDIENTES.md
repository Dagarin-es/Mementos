# Pendientes (al 20-dic-2026, tras la 0.19.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.19.0 entregada (zip + PDF) y subida a `main`. Daniel confirmó que la importación de series de Trakt funciona (0.18.7).
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [ ] **Cabecera (pedido 20-dic-2026, 01:57, sin generar)**: los botones redondos se comen el título en Podcasts y Películas. Propuesta: **una sola píldora de cristal** con los iconos (lista/mosaico, actualizar, añadir, ordenar, calendario y Ajustes dentro), en app y web; en pantallas estrechas, los que no quepan pasan al menú ⋮. Píldora vertical: descartada de entrada (a confirmar con Daniel).
- [ ] **Cabecera, giro (20-dic-2026, 02:05)**: Daniel prefiere **Ajustes en el icono de Mementos de la izquierda** (en pantallas con «volver», el logo sigue volviendo). Así se gana ese espacio y la píldora de la derecha pierde el ⋮ de Ajustes. A decidir con él.
- [ ] **Botón «Mementos» abajo** (el diario unido de la fase 3: línea de tiempo con todo lo visto y escuchado, con las fechas que ya se guardan). A definir qué lleva. Con Podcasts, Música, Series, Películas, Libros y Buscar ya son 7 iconos: decidir qué se quita o cómo se agrupa.
- [ ] **Lupas**: quitar la lupa propia de cada barra; la lupa abre la búsqueda global ya filtrada por la sección (Podcasts, Música, Series, Películas). Música deja su pestaña lupa.
- [ ] **Bug en Novedades (app)**: con la lupa añadida, el segmento «Novedades» queda estrecho y su contador se ve como una barra. Quitar el contador del segmento (ya sale en la ficha «Todas»).
- [ ] **Aviso de estreno**: opcional, desactivado por defecto (Daniel lo pidió como opcional; no se hizo en la 0.19.0).
- [ ] Música en la app: su búsqueda sigue siendo la pestaña lupa propia (la búsqueda global también existe, en el menú inferior).

## Probar la 0.19.0 (lo primero)
- [ ] Calendario único (app y web) desde Series, Películas, Podcasts y Música: filtros, colores, leyenda, estrenos, dejadas marcadas, escuchados y música con fecha (la música solo cuenta desde esta versión).
- [ ] Serie dejada con temporadas completas: sale en Visto y en Dejadas. Película: al marcar vista sale la fecha de estreno / hoy / otra.
- [ ] Orden, búsqueda y enlaces TMDB / Trakt en la ficha; «La he vuelto a ver»; ⓘ de capítulo; «Dónde verla (España)» al añadir y en la ficha.
- [ ] Cabeceras nuevas; Podcasts con segunda barra de listas y contadores sin escuchar; total en el icono del menú; búsqueda global.
- [ ] Ajustes → Series y películas (TMDB y Trakt) y Ajustes → Podcasts (OPML).
- [ ] Copia automática en la app (carpeta de Drive con el selector) y en el servidor (Ajustes → Copia automática, web).
- [ ] Web (Docker): `bash /opt/actualizar-mementos.sh`.

## Sin probar de la 0.18.8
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

## Si algo falla, lo más probable
- Ocultar «dejada» en Trakt; «Traer ahora» con muchas páginas (límite 429); el marcado de estreno por capítulo en series largas (muchas llamadas a TMDB).

## Ideas y futuro (sin fecha, solo cuando Daniel lo pida)
- **Libros**: sección aún «próximamente»; llevará corazón (`liked`) y vista de corazones como Series y Películas.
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

- Hecho sin versionar (cabecera): píldora única de acciones, Ajustes en el logo, icono «Mementos» (próximamente), sin «Buscar» en el menú, lupas a la búsqueda global, contador de Novedades quitado, calendario con filtros Vistas/Estrenos en la cabecera y chips de cristal. Falta: pantalla real de Mementos (diario).
