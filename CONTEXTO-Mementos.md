# Mementos: contexto del proyecto (actualizado 20 dic 2026, versión 0.18.8)

Resumen para que cualquier chat nuevo arranque sabiendo todo. Detalle de decisiones por versión: `CLAUDE.md`. Tareas y comprobaciones: `PENDIENTES.md`. Cambios: `CHANGELOG.md`.

## La idea
- App de Android (Kotlin + Jetpack Compose + Media3) que empezó como reproductor de **podcasts**, hoy también **música** (Subsonic/OpenSubsonic, Navidrome) y **diario de Series y Películas** (TMDB + Trakt). Meta (fase 3): un **diario de escuchas y visionados** unido (línea de tiempo con podcasts, música, series, películas y más adelante libros), con puntuaciones.
- **Servidor propio** (Docker en su Proxmox, tras Nginx Proxy Manager; Node 26 + Fastify + SQLite) que sirve la **web** (React/Vite) y sincroniza. **La app de Android funciona del todo sola; el servidor es opcional.**
- Quizá app de Windows (la web empaquetada).

## Quién y cómo
- Daniel («Dagarin»), castellano de España, claro y sin rodeos. **No programa y no usa Android Studio**: GitHub Actions compila y firma la APK al subir la etiqueta `vX.Y.Z` (la crea `/opt/actualizar-mementos.sh` al instalar el zip). Trabaja como root: **nunca `sudo`**.
- Un chat por versión. Repo `Dagarin-es/Mementos`, rama `main` = fuente de verdad. No se genera versión hasta que diga «genera».
- Seguridad: nunca claves, `.jks`, `keystore.properties`, `.env` ni `local.properties` en el código ni en los zips; revisar el zip antes de entregar.
- Clave de firma (31-dic-2026): Daniel guarda copia del `.jks`, alias y contraseña en su Vaultwarden (nota «Mementos - clave de firma»). La copia de trabajo sigue en los secretos de GitHub.

## Historia resumida
- 0.1–0.9: podcasts (feeds, carátula por episodio, capítulos con imagen, Android Auto, Novedades, corazón, cola, Podcasting 2.0, copia de seguridad), web con servidor Docker, estilo «Liquid Glass» de Agendario.
- 0.10–0.15: música por Subsonic (biblioteca, cola, playlists, descargas solo wifi, estadísticas, letras, cristal 3D), widgets (Seguir escuchando, Novedades), minirreproductor web.
- 0.16–0.17: valoración 1–10 enteras; menú inferior (Podcasts, Música, Series, Películas, Libros); pestañas a elegir; Series y Películas con TMDB.
- 0.19.0: calendario único (vistas, escuchas y estrenos), volver a ver, dónde verla, capítulo emergente, cabeceras nuevas, búsqueda global, contadores sin escuchar, copia automática (app y servidor) y música con fecha.
- 0.20.0: botones con relieve (hundido/elevado, claro y oscuro) y gestos de deslizar en la app con guía y interruptores en Ajustes.
- 0.19.2: sin deslizar entre secciones, Podcasts sin ⋮, Ajustes con 6 pestañas, Mementos al final, calendario con deslizar e iconos por tipo.
- 0.19.1: cabecera en píldora de cristal, Ajustes en el logo, icono Mementos (próximamente), sin Buscar abajo (lupas → búsqueda global filtrada), calendario con filtros en la cabecera y chips de cristal.
- 0.18–0.18.8: corazón y fechas de visionado (por capítulo en series), calendario, Trakt por la API (PKCE, sin secreto), importación con paginación, estado «Dejada», marcado de serie con el estreno de cada capítulo, ficha rediseñada, botón Sincronizar, lista con más datos.

## Decisiones que no hay que reabrir
- Sin escritura de etiquetas ni carpeta de música (eliminado en la 0.14). Valoración 10 estrellas enteras, sin medias. Favoritas de música = 8 o más.
- Las **fechas de visionado/escucha son la base del diario**: no perderlas ni sobrescribirlas (Trakt solo rellena huecos), conservarlas en copias y sincronización.
- Todo cambio de estilo va a la vez en la app y en la web. Libros llevará corazón.
- Podcasts: feed pegado o búsqueda por título (Apple Podcasts y fyyd); Podcast Index descartado.
- Dependencias (0.39.0): Android 36, Media3 1.10.2, AGP 8.13.2; Compose BOM 2026.06.01 (el siguiente pide AGP 9.1), Glance 1.1.1.

## Estado a 20 dic 2026
- 0.22.0 entregada (ver abajo); 0.20.0 entregada y subida a `main` (zip + PDF de comprobaciones); pendiente la pantalla Mementos y el aviso de estreno (opcional). Daniel confirmó que la importación de series de Trakt ya funciona (0.18.7).
- Sin confirmar contra servicios reales: orden de Trakt para ocultar series dejadas (`POST /users/hidden/dropped`, con alternativa `progress_watched`), subida de carátula de playlist a Navidrome 0.65.
- **Android Auto entero sin probar** (apartado aparte en el PDF).
- Pendientes de futuro (lista antigua, ver `PENDIENTES.md`): diario/línea de tiempo unida, app de Windows, episodio de «Están locos estos romanos» que no suena en la web (aparcado).

## 0.21.0 (20-dic-2026)
Versión de arreglos tras la revisión de la 0.20.0: gestos (dibujado y nuevos), descargas de música con marcas y selección múltiple, calendario a pantalla completa con Agenda, estrenos con fecha de temporada («prevista», caso Silo), botón Seguir, avisos de estreno solo en la app, copia automática con hora y día, y carátula propia por temporada. Detalle en `CHANGELOG.md` y `CLAUDE.md`. Daniel confirmó antes: Agenda correcta, series dejadas de Trakt funcionando, checklists 0.18.8–0.20.0 cerrados.

## 0.22.0 (20-dic-2026)
Nace la sección **Libros** (diario con Calibre-Web por OPDS, búsqueda en castellano con Google Books y Open Library), la búsqueda general **Mi contenido / Fuera**, Trakt como segunda fuente de fechas de estreno, la **vista previa** de episodio (pulsar ya no reproduce; Reproducir deja lo anterior justo detrás), el botón «Cap. N» del reproductor, **Novedades → En cola** automático y el widget de Novedades convertido en la **cola de reproducción** con barra de progreso. Más los arreglos sueltos (reproductor sin recarga, cabecera del calendario, diálogos de confirmación, En cola). Detalle en `CHANGELOG.md` y `CLAUDE.md`. Sin ver en móvil.

## 0.23.0 (20-dic-2026)
Carátulas de Calibre-Web bajadas con credenciales; calendario rehecho; fichas de temporada y capítulo; dejadas con comentario; gestos y descargas pulidos. Detalle en CLAUDE.md y CHANGELOG.md.

## 0.24.0 (20-dic-2026)
Punto de episodios a medias protegido; En cola con lo que suena primero; un solo widget (En cola); calendario sin dejar fuera series nuevas; filtros de Libros. Detalle en CLAUDE.md y CHANGELOG.md.

## 0.24.1 (21-dic-2026)
Primera prueba de Android Auto en un coche real: pestañas Podcasts | Música con icono de silueta y carpetas de música (Playlists, Álbumes, Artistas) con su icono. Detalle en CLAUDE.md y CHANGELOG.md.

## 0.25.0 (21-dic-2026)
Jellyfin (solo lectura: visto con fecha, pendientes y «vuelto a ver»), deshacer tras los gestos, fecha al marcar un libro como leído deslizando, hora de los avisos de estreno, En cola que conserva lo que sonaba, búsqueda de libros sin filtro de idioma, y lo de Android Auto y el widget que se hizo tras la 0.24.1 (En cola, iconos cristal, título y carátula del coche). Detalle en CLAUDE.md y CHANGELOG.md.

## 0.25.1 (21-dic-2026)
Arreglo de Jellyfin: la clave de API se rechazaba con las últimas versiones; ahora se manda por la cabecera oficial y la antigua. Detalle en CLAUDE.md y CHANGELOG.md.

## 0.25.2 (22-dic-2026)
La cola ya no quita nada sola (Novedades solo añade); arreglo de las novedades «en espera»; carátula del coche solo compuesta; ventanas que respetan el teclado y botón Guardar comentario; tarjeta Diagnóstico en Ajustes. Detalle en CLAUDE.md y CHANGELOG.md.

## Pantalla Mementos, diseño (22-dic-2026)
14 maquetas tipo «Wrapped» con polaroids, guardadas en `diseno/mementos/`. Antes de programarla va la sincronización app ↔ servidor.

## 0.26.0 (22-dic-2026)
Pantalla Mementos (app y web, 18 plantillas, compartir como imagen), sincronización app ↔ servidor y certificado propio de música fijado por huella (requisito para Google Play). Detalle en CLAUDE.md y CHANGELOG.md.

## 0.27.0 (23-dic-2026)
Arreglos de sincronización (punto de escucha, portadas, claves de consulta), cola que no borra nada, episodio entero al reproducirlo, y Mementos con 40 fichas, anécdotas de la Wikipedia, encabezado con nombre e imagen larga para compartir. Daniel dio por probado todo lo anterior a la 0.26.0.

## 0.28.0 (24-dic-2026)
Cola: nada se pierde al saltar, X para quitar lo cargado y cola de podcasts compartida entre móvil y web. Mementos: animaciones al bajar, botones de foto y vídeo, y vídeo vertical con música de la biblioteca para Instagram o la galería. Detalle en CLAUDE.md y CHANGELOG.md.

## 0.29.0 (24-dic-2026)
La sección Mementos pasa a llamarse Rebobina y se ve como historias (una ficha por pantalla, con la estética de siempre), con 50 fichas; «Ordenar» junto a las pestañas en todas las secciones, también en Música. Detalle en CLAUDE.md y CHANGELOG.md.

## 0.30.0 (24-dic-2026)
La sección vuelve a llamarse Mementos y en la app se ve a pantalla completa. Jellyfin: lo que está a medias pasa a «Viendo» con su punto. Importación del historial ampliado de Spotify (app y web), pendiente de probar con un fichero real. Detalle en `CLAUDE.md`.

## Spotify (decidido el 24-dic-2026)
- Solo se importa el historial antiguo que Spotify entrega al pedirlo, con tutorial en app y web. **Descartados**: reproductor de Spotify, conexión automática (Daniel no tiene Premium) y Last.fm (ya no escucha música en Spotify).

## Página web (24-dic-2026)
Rehecha entera: cuenta por qué nace (varias apps para algo que podía ser una sola, y un resumen tipo Wrapped con todos los datos). No se menciona autoalojado ni servidor.

## Página web: textos (24-dic-2026, segunda tanda)
- Lo escrito a mano (Caveat) empieza con mayúscula. Los textos de «Cómo empezó», Mementos y «Mis datos» son de Daniel: no reescribirlos.
- Cada sección lleva su captura de la web bajo el texto (`landing/uploads/mementos/v3-web-*.webp`, datos inventados).
- Anuncia «Pronto, tu música en tu móvil» (archivos del teléfono): vuelve a estar pendiente en la app.

## Hecho en la 0.31.0 (24-dic-2026)
- **Cola de música compartida** móvil ↔ web (`POST /api/cola/musica`; viaja la ficha de cada canción, hasta 500 en web y 300 en app). Gana el cambio más reciente; nunca corta lo que suena; vaciarla también se comparte.
- **Historial de Navidrome** (`GET /api/scrobble`, Navidrome ≥0.64): se guarda como `nd:<canción>`, contando la **canción entera** (decisión de Daniel). Solo añade; si Mementos ya tenía esa escucha (±60 s), manda la suya. Viaja entre app y web por el mismo camino que Spotify.
- **Deslizar hacia abajo** en el reproductor = **volver atrás**, sigue sonando (decisión de Daniel). Gesto `bajar`.

- 24-dic-2026: el cartel «Muy pronto…» del vídeo de Mementos pasará a ser una tarjeta final, no un banner fijo (pendiente de hacer).
- 25-dic-2026: hechas en `main` (sin versión) las exportaciones, Ajustes → General en Apariencia/Sincronización/Varios y las fichas de páginas y temas de podcasts.
- 25-dic-2026: 0.32.0 (exportar, pestañas de General, fichas 51–52, enlaces en notas, tarjeta final del vídeo, minirreproductor que se puede quitar).
- 25-dic-2026: pedida la música local del móvil (carpeta elegida en la app, solo lectura). Detalle en `PENDIENTES.md`.

## 0.35.0 (25-dic-2026)
Mementos cataloga también la música guardada en el móvil (solo lectura), mezclada con la del servidor, con playlists propias. Podcasts y música tienen colas separadas. El corazón de una canción es nota 8.

## 25-dic-2026 — 0.36.0
- Diario unificado dentro de Mementos: Agenda · Álbum · Resumen, con notas del día y el mes. Es la versión previa a la 1.0.

## 26-dic-2026 — 0.37.0
- Android Auto: una pestaña por cola (pódcast y música), fuera «Episodio siguiente» y botón para pasar de una sección a otra.
- Canciones del móvil borradas: suena la del servidor o se marcan «Ya no está». Menú de Mementos como el de las demás secciones.

## 0.38.0 (26-dic-2026)
- Sincronizar completo en Series y Películas, nota del día al momento, Agenda sin selector, nueva animación de espera y botón «Cap. N» de la web.

## 0.39.0 (26-dic-2026)
- Android 16 (API 36), requisito de Google Play. Notas sin etiquetas HTML, chinchetas inclinadas, nota del día en dos líneas y polaroids con canción y artista.
- Descartado por Daniel todo lo que estaba «sin fecha» (incluido «Tu año en Mementos»). Series dejadas en Trakt: dadas por buenas.

- 27-dic-2026: la web de Mementos está en dagalab.es/mementos; la tarjeta final del vídeo debe decir esa dirección (pendiente, ver `PENDIENTES.md`).
- 28-dic-2026: Android Auto probado en el coche, correcto salvo pasar de música a pódcast sonando. Decidido: en el coche, elegir algo del otro tipo suena al momento (ver `CLAUDE.md`).

## 28-dic-2026 · 1.0.0
Primera versión 1.0, pensada para enviarla a Google Play: Android Auto (cambio de tipo, voz y opciones), Novedades siempre a la cola, dos widgets, carátulas de lo importado de Spotify, notas web y preparación de la tienda (`tienda/`). Pendiente: probarla, logo de TMDB, publicar la privacidad y los pasos de Play Console.

- 28-dic-2026: 1.0.0 rehecha sin subir de número (nada publicado aún en Google Play). Detalle en `CLAUDE.md`.
- 28-dic-2026: 1.0.1 (diario de la app, carátulas en web, logo TMDB).
- 28-dic-2026: 1.0.2 (tocar en el diario abre el reproductor, carátulas de Spotify, tarjetas del vídeo).
- 29-dic-2026: 1.0.3 (Android Auto: cambiar de tipo y carátulas; canciones que cambian de identificador en Navidrome; Mementos como app de música; aviso de TMDB).

## 1.0.4 (29-dic-2026)
Una sola carátula en el coche, caché de carátulas con límite, listas de música guardadas y tiempos en Diagnóstico. Sin probar en el coche.

## 1.0.5 (30-dic-2026)
Daniel: «las carátulas se leen y se mandan a Android Auto, sin caché, sin editar, sin complicaciones». Vuelta a la dirección directa de la imagen. Las de Navidrome ya se piden reducidas (600/400 px). Sin probar en el coche.

## 1.0.6 (31-dic-2026)
Correcciones antes de la prueba cerrada de Google Play: aviso de descarga al momento, cuelgue con carpetas grandes, quitar carpeta, playlists en la lupa general y menú estrecho. Sin probar en el móvil.

## 1.0.7 (31-dic-2026)
Arreglos de descargas: la 1.0.6 no resolvía el fallo (la app descartaba las descargas de episodios ya escuchados y volvía a bajar lo que se borraba). Daniel grabará el vídeo de Google Play con la 1.0.7 y se enviará esa versión a la prueba cerrada.
31-dic 23:17: enviada a revisión la prueba cerrada (15 cambios, versión 1.0.7; vídeo de servicios en primer plano actualizado).
31-dic 23:19: Daniel da por comprobada la lista de la 1.0.7: todo bien.
