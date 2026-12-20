# Pendientes (al 20-dic-2026, tras la 0.18.8)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.18.8 entregada (zip + PDF) y subida a `main`; nada a medias en el código. Daniel confirmó que la importación de series de Trakt funciona (0.18.7).
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Pedido para la próxima versión (20-dic-2026, sin generar)
- [ ] **Serie dejada a medias con temporadas completas vistas**: aparece en las dos listas, Vistas (con las temporadas completas) y Dejadas (con el resto). Nunca como pendiente.
- [ ] **Películas**: al marcar como vista no sale la opción de la fecha (día de estreno, hoy u otra). Revisar app y web.
- [ ] **Orden en las listas de Series (y Películas)**: por fecha de visionado o alfabético, ascendente y descendente. App y web.
- [ ] **Buscar**: botón de búsqueda en Series y en Películas (app y web).
- [ ] **Ficha de serie o película**: enlaces para ir a TMDB y a Trakt.
- [ ] **Calendario único, rehecho (app y web)** — decidido por Daniel el 20-dic-2026:
  - Un solo calendario, el actual ampliado. Dos botones de filtro «Vistas» y «Próximos estrenos»: se puede tener pulsado uno o los dos. Otros dos para **Series** y **Películas**, también uno o los dos.
  - El botón de calendario de cada pestaña (Series, Películas) abre este mismo calendario con su tipo marcado por defecto.
  - Web: calendario **más pequeño**; días con algo marcado bien claros; la lista de lo visto ese día más destacada.
  - Título de la ventana **más grande y con icono de calendario** (app y web).
  - Series y películas se distinguen **por icono** cuando se mezclan. Color por estado: **verde = terminada, rojo = dejada, en curso = azul** (recomendado: el índigo de la paleta; el rojo y el verde solos fallan con daltonismo, por eso además va el icono). Próximo estreno = ámbar, para que no se confunda con ningún estado.
  - **Leyenda debajo del calendario** (app y web): icono de serie y de película; verde = terminada, rojo = dejada, azul = en curso, ámbar = próximo estreno. Colores confirmados por Daniel.
  - **Lo escuchado también va en este calendario** (podcasts y música), con sus iconos y filtros que se ponen y quitan igual que Series y Películas (cuatro: Series, Películas, Podcasts, Música). Ojo: la música hoy solo guarda la **última** reproducción por canción (`lastPlayed`), así que hace falta una tabla con cada escucha y su fecha (Room + servidor) y empezar a guardarla ya; lo anterior no se puede reconstruir.
  - **Próximos estrenos**: series empezadas y no dejadas con fecha del siguiente capítulo o temporada (TMDB `next_episode_to_air` y fechas de temporada), más series y películas **pendientes** (las que quiere ver) con su fecha de estreno. Sin cambios de base de datos si se puede (caché como `InfoSerie`).
  - **Error a revisar y corregir**: no se marca el capítulo visto de una serie **dejada**. Pista del código (`vistosPorDia`, `Diario.tsx` y `DiarioScreen.kt`): los capítulos con fecha entran siempre, pero si la serie dejada no tiene fechas por capítulo (p. ej. vino de Trakt solo con `visto_en`) no se mete en ningún día, porque el caso «sin fechas» solo vale para `visto`; y las películas dejadas tampoco. Hay que meter también `dejada` con su `visto_en`, y comprobar que cada estado queda bien marcado (vista, viendo, dejada; serie y película).

### Series y películas (más pedidos, 20-dic-2026)
- [ ] **Volver a ver**: varias fechas por película y por serie, sin pisar las anteriores (cada visionado conserva su fecha; copia de seguridad y Trakt incluidos).
- [ ] **Ventana emergente por capítulo** en la ficha de la serie: información del capítulo (TMDB: sinopsis, fecha de emisión, duración, imagen, nota…), además de su fecha vista.
- [ ] **Dónde verla** (TMDB «watch providers», región España): **imprescindible en la ventana de búsqueda al seleccionar una serie o película**; también en la ficha, en pendientes y en los próximos estrenos.
- [ ] **Aviso de estreno**: opcional, **desactivado por defecto**. (Para el resto no hay notificaciones: ver «Descartado».)

### Podcasts, música y general (20-dic-2026)
- [ ] **Contador de episodios sin escuchar**: el **total en el icono de Podcasts del menú inferior** y el de cada lista en la barra de listas (y por podcast, como ya marca). Cuenta los episodios sin escuchar. Sin notificaciones; Daniel manda a Novedades los que le interesan.
- [ ] **Copia de seguridad automática**: frecuencia a elegir por Daniel y destino **Google Drive**; la copia **siempre incluye el diario** (series, películas, escuchas…). **App y servidor independientes** (decidido 20-dic-2026): la app la hace sola con el selector de carpeta de Android (puede ser de Drive, con su permiso persistente) y el servidor la suya, cada uno a su ritmo. Drive directo desde el servidor (Google Cloud) solo si el selector falla; la app nunca depende del servidor.
- [ ] **Búsqueda global**: un icono más **en el menú inferior de secciones**; busca en podcasts, música, series y películas a la vez.

### Reordenar las cabeceras (Podcasts, Música, Series, Películas…) — app y web
- [ ] **Título con su icono arriba a la izquierda**, justo a la derecha del icono de la app.
- [ ] **Parte derecha, antes de Ajustes (⋮)**: cambiar lista/mosaico (en todas las secciones donde tenga sentido, también Podcasts y Música), actualizar y **añadir**. En Podcasts desaparece la barra de añadir actual: el botón añadir abre una opción para escribir (pegar el feed) o buscar.
- [ ] **Barra principal de opciones** de cada sección: todas con su botón de **búsqueda**, su **corazón** y, donde proceda, su botón de **lista de reproducción** (en cola).
- [ ] **Podcasts**: quitar los botones de importar/exportar OPML (se quedan solo en Ajustes → Podcasts) y quitar el texto que dice en qué opción estamos (ya lo dice la cabecera). **Segunda barra justo debajo de la barra principal de arriba** (Novedades / Podcasts / Listas…) con las distintas listas y, en cada una, el número de episodios sin escuchar. No va abajo: abajo solo el menú de secciones con la búsqueda global.
- [ ] **Ajustes**: las conexiones de **Trakt y TMDB pasan a una pestaña nueva** (no en General).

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

- **Tu año en Mementos** (resumen anual): de podcasts, música, series, películas…, **por separado y todo junto**. Se calcula con las fechas del diario (por eso conviene guardar cada escucha de música con su fecha cuanto antes).

## Aparcado / descartado
- Descartados el 20-dic-2026: botón «+1 capítulo» en la lista de series (no se ven series en Mementos); notificaciones de episodios nuevos (se usa Novedades + contador de nuevos).
- Episodio «Exceso en la cadena de subcontratación» de «Están locos estos romanos» que no suena en la web (en la app sí): aparcado por Daniel.
- Descartados: nivelar volumen, saltar silencios, velocidad por podcast, capítulos incrustados en MP3, escribir etiquetas en archivos de música / carpeta de música / MusicBrainz (no volver a proponerlo).
- Contacto de la landing: `mementos@dagarin.com`.
