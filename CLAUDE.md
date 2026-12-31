# Mementos — instrucciones para Claude

App de Android (Kotlin + Jetpack Compose + Media3) de podcasts → música → diario de escuchas. Dueño: Daniel («Dagarin»).
Habla en castellano (de España), sin florituras. Él **no programa** y no instala Android Studio: GitHub compila.

## Cómo trabajamos
- Un chat por versión. El código sale siempre de GitHub (rama `main`); este fichero y `PENDIENTES.md` mandan.
- Anota los cambios pedidos en `PENDIENTES.md`; **no generes versión hasta que diga «genera»**.
- Compilar y probar: `./gradlew testDebugUnitTest assembleRelease --no-daemon` **aquí mismo** (no hace falta esperar a GitHub).
  El entorno permite dl.google.com y su script de arranque deja el SDK en `/opt/android-sdk` y `local.properties` (no se sube).
  Si faltara: cmdline-tools + `platforms;android-36` y `build-tools;35.0.0`.
  Antes de entregar, compilar siempre; las pruebas del parser (`RssParserTest`) deben pasar.
- Web: `npm ci && npm run build && npm test` (raíz). Zip: `bash tools/zip-web.sh`. Detalles en `WEB.md`.
- Una versión = mismo número en `app/build.gradle.kts` (versionName/versionCode), `package.json` (raíz, server, web) y `CHANGELOG.md`.
- No subir claves ni `.jks`. Firma solo por secretos de GitHub.

- **Las pruebas del servidor solo pueden usar Node** (nada de `python3`, `unzip`…): se ejecutan dentro de la imagen Alpine al instalar. GitHub construye esa imagen (`docker build .`) en cada subida: comprobar que pasa antes de entregar el zip.

## «Actualiza la web» / «actualiza los manuales» (Daniel, 27-dic-2026)
Hacerlo entero y **publicarlo**, sin pedirle que suba nada. La orden ya es su permiso para los push de abajo.
1. `git pull` y editar las fuentes en este repo (landing, imágenes y manual). Regenerar el manual si ha cambiado.
2. Commit y push de esos cambios en este repo.
3. Añadir y clonar `Dagarin-es/dagalab` junto a este repo (este, en la carpeta `mementos`), leer su `CLAUDE.md`,
   ejecutar antes `cd landing && python3 construir.py` (en `mementos`) y después, en `dagalab`,
   `python3 _herramientas/migrar.py mementos`.
4. Comprobar que no hay imágenes ni enlaces rotos, commit y push en `dagalab`, y decirle **en dos líneas** qué ha cambiado.

Límites:
- No editar a mano las páginas generadas en `dagalab` ni tocar las carpetas de otros proyectos.
- **No es generar una versión**: no cambiar números de versión ni crear etiquetas.
- No tocar nada de dagarin.es.

## Cómo se entrega una versión («genera»), igual que Agendario
Dos entregas por versión, con el mismo número:
1. **Docker (servidor + web), al momento**: compilar y probar aquí (`npm ci && npm run build && npm test`, prueba en navegador),
   subir a `main`, crear el zip con `bash tools/zip-web.sh` y entregarlo enseguida, sin esperar a GitHub Actions.
   Daniel lo instala con `bash /opt/actualizar-mementos.sh` mientras tanto.
2. **APK, en segundo plano**: al subir a `main` GitHub Actions la compila sola; la etiqueta `vX.Y.Z` (que crea el script al
   instalar) publica la Release con la APK firmada. No se espera a que termine para entregar el zip; solo se avisa si falla.

## Decisiones tomadas
- Nombre: **Mementos** (id `es.dagarin.mementos`). Icono por defecto: «2» (ámbar). Otros: 1, 2A, 2B, 2C (índigo con la paleta de Agendario). Todos con la misma «M» gruesa y redondeada.
- Sin directorios: feeds que el usuario pega o, desde la 0.7, que busca por título en índices públicos sin clave (Apple Podcasts y fyyd), a petición suya.
- Carátula por episodio (`itunes:image` del item) y capítulos con imagen (`podcast:chapters`) son requisitos clave.
- Android Auto obligatorio (`PlaybackService` es un `MediaLibraryService`; raíz → Novedades, Corazones, listas, podcasts → episodios).
  Carpetas con icono propio (`res/raw/carpeta_*.png` vía `setArtworkData`). Línea bajo el título: «Capítulo n/N · podcast».
  Lo que se toque dentro de Novedades o Corazones sigue con el resto de esa carpeta (`lastBrowsed`/`browsedQueue`).
  El logo de la app en el reproductor lo pone el coche; la app no lo coloca.
- Corazón (0.8): `liked` en Room (v5) y en el servidor; carpeta **Corazones** en Android Auto y pestaña en la web (solo icono); en la app (0.9) pestaña Corazones solo icono, con cola.
- Novedades como cola (0.8): en app y web la cola es la lista tal como se ve. Desde la 0.9 hay además «Reproducir a continuación» (playlist de Media3 / `player.ts`): va por delante de esa cola, se ve en un diálogo (app) o en «Capítulos y cola» (web), y no sale en Android Auto.
- Cola de reproducción = episodios del podcast en orden cronológico desde el elegido (siguiente = más nuevo).
- Música (fase 2): biblioteca por **Subsonic/OpenSubsonic** (la lee hoy con Symfonium).
- Diario de escuchas (fase 3): historial y puntuaciones de música, podcasts, y más adelante series/películas.
- **Web y Windows**: quiere versión web (escuchar en el ordenador) y quizá app de Windows (la web empaquetada).
  Eso exige un **servidor propio** (Docker, como Agendario) que sirva la web, haga de proxy de feeds (CORS)
  y sincronice suscripciones, posiciones y diario con la app de Android. La app debe seguir funcionando sin él.
- Web aprobada (dic-2026): `server/` + `web/` en este repo, Node 26 LTS + TypeScript + Vite, SQLite, Docker en su Proxmox
  tras Nginx Proxy Manager. En cada «genera» se entrega `mementos-X.Y.Z.zip` (mismo número que la APK) + `actualizar-mementos.sh`.

- Sincronización app ↔ servidor: en la **primera** sincronización manda la app (decisión dic-2026); después gana el cambio más reciente.
- Podcasting 2.0 (0.9): se leen todas las etiquetas `podcast:` (`tagsJson`, Room v6 y `tags_json` en el servidor; las desconocidas en bruto); botón ⓘ con «Tags 2.0» y notas con enlaces; el botón de transcripción solo existe si el episodio la trae, y se borra con el episodio. Fecha de escucha guardada aparte (no al marcar como escuchado). Saltar silencios y velocidad por podcast: descartados.

## Regla fija
- **La app de Android funciona totalmente sola.** El servidor es opcional: si existe, sincroniza con él; si no, la app hace todo
  por su cuenta (feeds, descargas, reproducción, listas, OPML, Android Auto). Nada de la app puede depender del servidor.

## Diseño
- **Todo cambio de estilo va a la vez en la app y en la web** (decisión de Daniel, 18-dic-2026). Música: mismo diseño y piezas que los podcasts (mismo reproductor).
- Estilo de Agendario («Liquid Glass»): **sigue `DISENO.md`** (colores, cristal, acento por icono, piezas). No hace falta leer el repo de Agendario.

## Convenciones de código
- Capa de datos detrás de `Repository` (para poder añadir sincronización sin tocar la interfaz).
- Textos de interfaz en castellano. Sin dependencias pesadas si no hacen falta.

## Hecho en la 0.9 (decisiones)
- Cabecera de la app: logo (icono elegido) arriba a la izquierda y de «volver»; iconos de sección dentro de las pestañas; en un podcast: logo › carátula. Reproductor: una fila (corazón, anterior, play 56 dp, siguiente, dormir), sin saltos de 10/30 s en la app (la web los conserva).
- Posición de las listas: `ScrollMemory` (`ui/Scroll.kt`) guarda y restaura índice+desplazamiento cuando ya hay datos.
- Fecha de escucha (`listenedAt` / `listened_at`): solo al escuchar entero; marcar a mano no la guarda; desmarcar la borra. Transcripciones: guardadas (`filesDir/transcripts` / columna `transcript_json`) y borradas al escuchar entero, al marcar escuchado, al borrar la descarga o el podcast.
- Copia de seguridad: un `.json` (`mementos:1`) con claves feed+guid; mismo formato en `data/Backup.kt` y `/api/copia` del servidor. La app deja elegir dónde guardarla.
- Pendiente para la siguiente versión: sincronización app ↔ servidor; estadísticas unidas guardando aparte el origen de cada escucha.

## Hecho en la 0.10 (decisiones)
- Música, solo conexión: Ajustes → Música (app y web). Direcciones **en casa** y **fuera de casa**, usuario, contraseña, calidad (formato + tasa máxima por separado con wifi y con datos), certificado propio, tiempo de espera, scrobble. «Probar conexión» con `ping`. La sección Música sigue «próximamente».
- Cada sitio guarda lo suyo, **sin sincronizar**: app → SharedPreferences, contraseña cifrada con Keystore (`data/Secretos.kt`), fuera de la copia de seguridad; servidor → tabla `settings`, contraseña AES-256-GCM con `DATA_DIR/secreto.key` (0600, se crea sola). Nunca se manda la contraseña a Subsonic: token md5 + sal.
- Reproductor de la app con cristal (`GlassSlider`, `GlassCircleButton`, cápsula, `CcBadge`, `PlayButton(loading)` con `PlayerUi.buffering`); con capítulos, anterior/siguiente son de capítulo.
- Dependencias: Media3 1.6.1, Compose BOM 2025.02.00 (AGP 8.7.3, Kotlin 2.0.21). Subir a Media3 1.11 / Compose 2026.12 exige AGP 9.1: versión propia.
- `server/data/` está en `.gitignore`: nunca al repo ni al zip.

## Hecho en la 0.10.1 (decisiones)
- Reproductor de la app: la carátula mide `min(ancho-48, alto-390 dp)` (mín. 150 dp) para que quepan todos los controles. Subtítulos dentro (`TranscriptPanel`, item 5 de la lista del reproductor, al que salta el botón CC), antes de notas y capítulos; sustituye al diálogo. Web: `TranscriptPanel` en `Info.tsx`.
- Navegación de la app: pulsar el menú inferior = página principal de la sección (sin `saveState/restoreState`). `MenuAjustes` (⋮ con «Ajustes») en todas las cabeceras salvo Ajustes. Ajustes = pestañas General / Podcasts / Música (ruta `settings?tab=N`; en la web `#/ajustes/podcasts|musica`).
- Sección Música sin servidor: aviso «hay que configurarlo… si no sabes cómo hacerlo, pronto te lo explicaremos» con botón a Ajustes → Música (app y web).
- Música: carátula de playlist sin imagen = **A, montón de polaroids** (4 portadas, ángulos distintos, marco de cristal), para la 0.11.
- Plan de música por versiones (detalle en `PENDIENTES.md`): 0.11 biblioteca, cola y reproductor · 0.12 editar playlists y descargas · 0.13 estadísticas y letras · 0.14 tags y metadatos.

## Hecho en la 0.11 (decisiones)
- Música (biblioteca): `data/MusicaApi.kt` (app, `MementosApp.musica`) y `GET /api/musica/rest/:metodo` (servidor, solo lectura, lista blanca en `METODOS_BIBLIOTECA`) hablan Subsonic; la web usa el puente y no ve la dirección ni la contraseña. La app sigue funcionando sola.
- Una canción es un `MediaItem` con id `song:<id>` (app) o un «episodio» con número negativo (web, sin posición ni corazón). Audio con la calidad de Ajustes → Música; sal fija guardada para direcciones estables; dirección de casa solo con wifi y si responde en 3 s.
- Cola de música: ahora / a continuación / al final / entremezclar (reparto a intervalos regulares); app con modo aleatorio real (la cola enseña el orden en que sonará), web con «Mezclar» una vez.
- Carátula de playlist = **A «Montón»** de polaroids, siempre dibujada con las portadas de sus discos (`PortadaLista` en app y web); si no hay portadas, la del servidor.
- Android Auto: carpeta «Música» tras Corazones (Playlists › Álbumes › Artistas); tocar una canción sigue con el resto del álbum o playlist abiertos (`browsedSongs`). Pestañas Podcasts | Música: pendiente.
- Reproductor: play/anterior/siguiente de 48 dp (como el corazón), cápsula de 56 dp, fila de cristal de 40 dp, subtítulos de 13 sp sin separación; la carátula usa `min(ancho-48, alto-322 dp)`.
- Dependencias: Media3 1.9.4, Compose BOM 2026.06.01 (compilan con AGP 8.7.3); Media3 1.11 / BOM 2026.12 siguen pidiendo AGP 9.1.
- Plan de música (revisado 18-dic-2026, dos versiones): 0.12 playlists, descargas, estadísticas, pestañas Podcasts | Música en Android Auto, carátulas propias · 0.13 letras, etiquetas escritas en los archivos por el servidor de Mementos y metadatos. Detalle en `PENDIENTES.md`.

## Hecho en la 0.12 (decisiones)
- Música, edición de playlists por Subsonic (`createPlaylist` con `playlistId`+`songId[]` reordena; `updatePlaylist` renombra, añade y quita por índice; `deletePlaylist`). `MusicaApi.llamar(…, repetidos)` admite parámetros repetidos; el puente del servidor también (`songId`, `songIdToAdd`, `songIndexToRemove`).
- Room v7: `music_songs` (estadísticas: `plays`, `lastPlayed`, `listenedMs`; descarga: `localPath`) y `music_dl_groups` (`al:ID`, `pl:ID`, `s:ID` con los ids de canciones). Una reproducción cuenta al pasar de min(30 s, mitad) (`PlaybackService.songListened`); con scrobble activo se avisa al servidor de música. Servidor: tabla `music_stats` (migración 12) para la web; cada dispositivo lleva lo suyo.
- Descargas de música: `MusicaDescargas` + `MusicDownloadWorker`, **solo con wifi** (`NetworkType.UNMETERED`), archivo original (`download`) en `filesDir/musica/<id>.audio`; `Cancion.toMediaItem` usa el archivo si existe. Borrar un grupo borra las canciones que no estén en otro grupo.
- Android Auto: con música configurada la raíz es `podcasts` | `music`; `podcasts` contiene Novedades, Corazones, listas y podcasts (misma lista de antes). Sin música, raíz plana.
- Carátula de playlist: ajuste «del servidor» (app `Ajustes.musicaCaratulaServidor`, web `localStorage musicaCaratulaServidor`), por defecto el montón de polaroids. Prueba oculta en Ajustes → Música (7 toques en el título): `subirCaratulaLista` hace `POST /auth/login` y `POST /api/playlist/{id}/image` (multipart `image`, cabecera `x-nd-authorization`); **ruta sin confirmar**.
- Web: aleatorio real (`shuffle` en `player.ts`; `elegirSiguiente`), añadir a playlist, información de canción y edición de playlists.
- Dependencias: Media3 1.10.1 y BOM 2026.08 existen pero piden AGP 9.1 / compileSdk más nuevo; seguimos con Media3 1.9.4 y BOM 2026.06.01. TypeScript 7.1.2.
- Plan restante: **0.13** letras, etiquetas escritas en los archivos por el servidor y metadatos (ver `PENDIENTES.md`).

## Hecho en la 0.13 (decisiones)
- Letras: app = `MusicaApi.letra` (OpenSubsonic `getLyricsBySongId`, luego LRCLIB directo; sin servidor de Mementos) y `LetraPanel`; web = `GET /api/musica/letra` (`server/src/letras.ts`). El botón CC lleva a la letra si suena una canción (`song:<id>`). Parser LRC en `data/Letras.kt` y `letras.ts`.
- **Edición de etiquetas, MusicBrainz y carpeta de música: ELIMINADOS en la 0.14** (decisión de Daniel, 19-dic-2026: no quiere montar la carpeta). Mementos no escribe etiquetas; no volver a proponerlo salvo que él lo pida.
- Carátulas de playlist: las polaroids usan `api.caratula(id, 300)`. Subida a Navidrome (`/auth/login` + `/api/playlist/{id}/image`) en Ajustes → Música y en cada playlist; web vía `POST /api/musica/caratula/:id`. **Ruta sin confirmar en Navidrome 0.65.**
- Temporizador: icono «zzz».

## Hecho en la 0.14 (decisiones)
- Cola: pestaña **Cola** en Música (`ui/Cola.kt`, `ColaLista`; web `ColaMusica`), también en el diálogo del reproductor; asa con arrastre (`ui/Reordenar.kt`, web `Reordenar.tsx`) y X para quitar.
- Playlists: «Borrar playlist» y «Carátula al servidor» en el ⋮; reorden con asa (`createPlaylist` con el nuevo orden); selección múltiple para subir carátulas; pulsar una carátula de canción = ir al álbum (`onAlbum`).
- Letras: caché en disco (`LetrasGuardadas`, `filesDir/letras`; «sin letra» 7 días, los fallos de red no se cachean); icono en las filas (consulta ligera, 2 a la vez); letra grande y pantalla completa.
- Ajustes abre la pestaña de la sección (`abrirAjustes` en `MainActivity`; web `#/ajustes/musica|podcasts`). El ⋮ lleva versión + enlace al CHANGELOG en GitHub.
- Cristal 3D: `Modifier.glass()` con luz arriba/sombra abajo/filo; `PlayButton` con degradado y sombra; `BotonCristal` para acciones sueltas. Web: variables `--g3d-*` en `styles.css`.
- «Seguir escuchando» (web, no existe en la app): X = `POST /api/episodios/:id/ocultar-continuar` (columna `cont_oculto`, migración 13; se limpia al volver a guardar posición); ✓ = marcar escuchado.
- Servidor: `tx()` es reentrante (importar copia con listas fallaba).

## Hecho en la 0.15 (decisiones)
- **En cola** (antes «Cola») en cada sección: Podcasts (icono junto al corazón; web `#/cola`) y Música (pestaña). Cada una filtra la cola del reproductor por tipo (`song:` = música); si suena la otra cosa, sale vacía. `ColaLista(musica=…)`, `ColaAcciones(musica=…)`; web `ColaVista`.
- Búsqueda de música: lupa como última pestaña (app y web); sin búsqueda por año.
- «Cambios de la versión»: ventana propia (`ui/Cambios.kt`, web `Cambios.tsx`). El CHANGELOG.md va dentro de la APK (tarea Gradle `copiarCambios` → assets) y de la web (`__CHANGELOG__` en `vite.config.ts`; el Dockerfile copia `CHANGELOG.md`). `ItemCambios` está en todos los ⋮.
- Carátula de playlist subida a Navidrome: PNG **transparente** (si Navidrome no lo admite, fondo negro). Se quita de Ajustes la subida; queda en cada playlist y en la selección múltiple.
- **Widgets** (Glance 1.1.1, `widget/Widgets.kt`): Ahora suena (instantánea en SharedPreferences `widget`, escrita por `PlaybackService.apuntarWidget`; botones = tecla multimedia al servicio), Seguir escuchando (`playback/last`), Novedades (`dao.newsNow()`), Música rápida (Aleatorio con `getRandomSongs` + 2 primeras playlists guardadas al leerlas). Los toques en episodios y música entran por `MainActivity.atenderWidget` (extras `widget_episodio`, `widget_cola`, `widget_musica`).
- **Minirreproductor web** con Document Picture-in-Picture (`MiniPip.tsx`; solo Chrome/Edge de escritorio). Media Session ya existía.
- **Pendiente 0.16**: valoración 1–10 con medios (opcional), visible en listas; la media del podcast sale de la de sus episodios.

## Hecho en la 0.16 (decisiones)
- **Valoración: 10 estrellas enteras, sin medias** (decisión de Daniel, 19-dic-2026, "como en Trakt y Navidrome"). Room v8 (`episodes.rating`, `music_songs.rating`), servidor migración 14 (`episodes.rating`, tabla `music_ratings`). Podcast = media de las notas de sus episodios. Navidrome recibe `setRating` convertido: 0 quita, resto `max(1, min(5, round(n/2)))`. La nota de 10 solo vive en Mementos.
- **Favoritas de música = 8 o más** (app: `dao.musicRated(8)`; web: `/api/musica/notas?min=8`). Pestañas de Música: Álbumes, Artistas, Playlists, ♥, En cola (icono), lupa.
- Música recordada al cerrar: app en `SharedPreferences "playback"` (`ultimoTipo`, `musicaIds`, `musicaIdx`, `musicaPos`; `PlayerHolder.restaurarMusica`); web `localStorage mementos-musica-ultima`. Se restaura en pausa.
- Menú inferior: Podcasts, Música, Series, Películas, Libros (`Seccion`). Deslizar entre secciones en `MainActivity.Root` (mira la pasada final del gesto: si un hijo ya lo consumió, no cambia de sección).
- Widgets (Glance): Seguir escuchando 2×1, Novedades, Música y Podcasts (`widget_seccion` → `PeticionSeccion`). Play/pausa desde el widget: acción `ACCION_WIDGET_EPISODIO` a `PlaybackService.onStartCommand`. **Ahora suena y Música rápida eliminados.**
- ⋮: «Mementos X.Y.Z» arriba, «Cambios de la versión» pequeño debajo.
- Aparcado por Daniel: episodio de «Están locos estos romanos» que no suena en la web.
- **0.17 decidida**: elegir pestañas en Ajustes → General, Libros, Series/Películas con TMDB (clave pegada en Ajustes, cifrada, no sincronizada). **Trakt, para otra fase.**

## Hecho en la 0.17 (decisiones)
- **Series y Películas = diario con TMDB** (`language=es-ES`). Modelo igual en servidor (`media_items`, migración 15), app (`MediaItemDiario`, Room v9) y web: tipo `tv|movie`, tmdbId (0 = a mano), título, año, carátula, sinopsis, estado `pendiente|viendo|visto`, nota **entera 0–10** (sin medias), comentario, capítulos vistos (`TxE`), total. Serie: pasa a `viendo` al ver un capítulo y a `visto` con todos. Copia de seguridad: clave `diario`, sin duplicados (por tmdbId o título+año).
- **Clave de TMDB**: v3 (≤40 caracteres, en la URL) o token v4 (cabecera). App: `Ajustes.tmdbClave` cifrada con Keystore; servidor: ajuste `tmdb_clave` cifrado (AES-256-GCM). Cada sitio la suya, sin sincronizar y fuera de la copia. La app busca directo en TMDB (sin servidor); la web usa `/api/tmdb/*`.
- **Pestañas a elegir** (Ajustes → General): app `Ajustes.pestanas` (nombres de `Seccion`), web `localStorage mementos-pestanas`. Dock y deslizar usan solo las visibles; si Podcasts está oculta se entra por la primera visible; sin ninguna, `SinPestanas` con botón a Ajustes.
- **Widgets**: solo Seguir escuchando y Novedades (el de Música y Podcasts se quitó).
- **Trakt: otra fase.** Libros sigue «próximamente».
- **Corazón también en Libros** (Daniel, 19-dic-2026): al diseñar la sección Libros, incluir `liked` y la vista de corazones como en Series y Películas.

## Hecho en la 0.18 (decisiones)
- **Corazón** (`liked`) en Series y Películas: pestaña ♥ en el filtro y marca en mosaico/lista. **Libros llevará también corazón** (aún sin empezar).
- **Visto con fecha**: películas una fecha (`visto_en`); series fecha por capítulo (`eps_fechas`, JSON «TxE» → ms; servidor migración 16, Room v10). Opciones siempre: día de estreno (TMDB `estreno`), hoy u otra. Serie completa → Visto con `visto_en` = fecha del último capítulo. Nota y comentario solo con estado Visto. Estados en vertical. Fechas a mediodía local.
- Mosaico/lista (app `Ajustes.diarioEnLista`, web `localStorage mementos-diario-vista`) y calendario por sección (Series y Películas por separado).
- **Trakt por la API** (dic-2026): código de dispositivo, app propia de Daniel (redirect `urn:ietf:wg:oauth:2.0:oob`). Client ID/Secret y sesión cifrados en cada sitio (app: Keystore; servidor: ajustes cifrados), sin sincronizar, fuera de la copia. Se trae visto+fecha, notas 1–10 y watchlist (→ pendiente), cruzando por id de TMDB; lo que ya hay manda (solo se rellenan huecos). Se manda a Trakt lo nuevo (visto con fecha, notas); nunca se borra de Trakt salvo quitar una nota. Sin id de TMDB y especiales (T0) no se traen. La app lo hace sola (`data/Trakt.kt`), sin servidor.
- Widgets sin cambios (Seguir escuchando y Novedades).
- **Las fechas de visionado (películas, capítulos, series, y las de escucha) son la base del diario de Mementos** (fase 3, pedido por Daniel el 19-dic-2026): no perderlas ni sobrescribirlas (Trakt solo rellena huecos), conservarlas en copias de seguridad y sincronización, y usarlas para el diario/línea de tiempo y el calendario.

## Hecho en la 0.18.1 (decisiones)
- **Trakt sin Client Secret**: las apps nuevas de Trakt no lo tienen (PKCE). `device/code` lleva `code_challenge` (S256) y `device/token` el `code_verifier`; el secreto solo se manda si la app lo tiene. Refresco con `client_id` + `redirect_uri` `urn:ietf:wg:oauth:2.0:oob`. **Sin probar contra Trakt real.**

## Hecho en la 0.18.2 (decisiones)
- Conexión con Trakt: botones Copiar código, Abrir Trakt y Comprobar ya (app y web); el sondeo automático sigue.

## Hecho en la 0.18.3 (decisiones)
- Importación de Trakt: una serie está **vista** si Trakt dice que lo está (capítulos vistos ≥ `aired_episodes`, pidiendo `/sync/watched/shows?extended=full`), no por el total de TMDB; fecha = la del último capítulo. Si aquí estaba en «Viendo», pasa a «Vista». La app y el servidor actualizan sin pasar por las reglas de `guardar/cambiar`.
- Sincronización automática con Trakt cada 6 h (servidor: `iniciarAuto`; app: `TraktApi.iniciarAuto`), más «Sincronizar ahora» y «Última vez» en Ajustes.

## Hecho en la 0.18.4–0.18.7 (decisiones)
- 0.18.4: línea de diagnóstico tras sincronizar con Trakt (`detalle`). 0.18.5–0.18.6: «Comprobar una serie» en Ajustes → Trakt (web), cruzando por título **y por id de TMDB** (Trakt guarda el título original).
- 0.18.7: si `/sync/watched/shows` da una serie con `plays` pero sin capítulos (caso «Los años nuevos»), se piden por `/shows/{id}/progress/watched?specials=false&hidden=true` (`rellenarSinCapitulos`, servidor y app). **Sin confirmar contra Trakt real**: comprobar que la serie sale con capítulos y como Vista.

## Hecho en la 0.18.8 (decisiones)
- **Estado `dejada`** (Series y Películas, pestaña «Dejadas»): ni vista ni pendiente; conserva capítulos y fechas; `visto_en` = fecha del último capítulo visto; la sincronización con Trakt nunca cambia una dejada (solo entra como dejada si estaba pendiente/viendo y Trakt la tiene en `/users/hidden/dropped`). Hacia Trakt: `POST /users/hidden/dropped` (y `/remove` al salir) **sin confirmar**; si falla, `progress_watched`. Es texto plano: sin migración.
- **Visto en series con TMDB** = `marcarSerieEntera`: cada capítulo emitido con su fecha de estreno (o la elegida); conserva las fechas existentes; si quedan sin emitir, estado Viendo + aviso; si TMDB falla, una sola fecha.
- **Trakt pagina** (jul-2026): `getTodo` recorre `page`/`limit=100` (cabecera `X-Pagination-Page-Count`) y reintenta en 429. `/sync/watched/shows` ya no trae temporadas: el progreso por serie (`rellenarSinCapitulos`) se pide para todas las que vengan sin capítulos.
- Ficha: carátula + fecha a la izquierda, `EstadosVertical` a la derecha centrado, corazón en la cabecera; `PanelDialog(ancha=true)`. Lista de series: `InfoSerie` de TMDB (temporadas, próxima emisión) en caché de memoria 12 h (`GET /api/diario/info-series`), sin cambios de base de datos.
- Botón Sincronizar con Trakt junto al calendario (app y web).


## Hecho en la 0.19.0 (decisiones)
- **Calendario único** (app `ui/Calendario.kt`, web `screens/Calendario.tsx`): lo visto/escuchado y los próximos estrenos; filtros Vistas / Próximos estrenos y Series / Películas / Podcasts / Música (se abre con el tipo de la pestaña). Colores: **verde = terminada, rojo = dejada, azul = en curso, ámbar = estreno, gris = escuchado**; leyenda debajo. Las dejadas con solo `visto_en` también se marcan. Próximos estrenos: series viendo/vistas (no dejadas) con `next_episode_to_air` y pendientes con fecha futura.
- **Dejadas con temporadas completas** salen también en Visto (`InfoSerie.capsPorTemporada`); orden por fecha de visionado o A–Z (guardado por tipo); enlaces TMDB/Trakt; **volver a ver** = `revistas` (Room v11, servidor migración 17; nunca pisa la primera fecha); ventana de capítulo (TMDB); **dónde verla** (TMDB `watch/providers`, ES) al añadir y en la ficha.
- **Música con fecha**: cada reproducción que cuenta se guarda en `music_listens` (app) / `music_listens` (servidor). Sirve al calendario y a «Tu año».
- **Cabeceras**: logo › icono y título › botones (lista/mosaico, actualizar, añadir, calendario) › ⋮. Podcasts: «+» abre pegar feed o buscar; OPML en Ajustes → Podcasts; segunda barra de listas con **sin escuchar** (Novedades muestra los nuevos); el menú inferior de Podcasts lleva el total sin escuchar. **Búsqueda global** = icono en el menú inferior (`ui/Buscar.kt`, web `#/buscar/<ámbito>`); la lupa de cada sección la abre acotada. Ajustes tiene la pestaña **Series y películas** (TMDB y Trakt).
- **Copia automática** independiente en app (`data/CopiaAuto.kt`: WorkManager + carpeta del selector de Android, puede ser Drive, 14 copias) y servidor (`copiaauto.ts`: carpeta configurable, 14 copias). Siempre incluye el diario. La copia ahora conserva `dejada`, `revistas` y las escuchas de música.
- «Tu nota (N)»: el número de estrellas entre paréntesis.
- **Sin hacer**: aviso de estreno (opcional, desactivado por defecto). **Tu año en Mementos**: solo idea futura.

## Hecho en la 0.19.1 (decisiones)
- **Cabecera**: una sola píldora de cristal con las acciones (`SectionHeader(actions)` + `LocalEnPildora`; web `.cab-acciones`). **Ajustes vive en el logo** (menú: Ajustes, versión, Cambios; con «volver» el logo vuelve). Sin engranaje ni ⋮-Ajustes.
- **Menú inferior**: Podcasts, Música, **Mementos** (solo «próximamente»; será el diario unido), Series, Películas, Libros. **Sin «Buscar»**: la lupa de cada sección abre la búsqueda global filtrada (ruta `buscar?ambito=`; web `#/buscar/<ámbito>`). Migración única que activa Mementos a quien ya había elegido pestañas.
- Calendario: Vistas/Estrenos = iconos en píldora en la cabecera del diálogo; chips de cristal (`ChipCristal`, `ToggleCristal`; web `.cal-pildora`, `.cal-filtro.glass`). Contador de Novedades quitado del segmento.
- 0.19.2: **sin deslizar entre secciones**; Mementos es la última del menú; Ajustes = 6 pestañas (General, Podcasts, Música / Series y pelis, Libros, Mementos); Podcasts sin ⋮; calendario con deslizar entre meses e iconos de tipo por día.

## Hecho en la 0.20.0 (decisiones)
- **Botones en estilo C / C2** (Daniel, 20-dic-2026): lo no marcado = carril hundido (`Modifier.carril`), lo marcado = pieza elevada (`Modifier.pieza`: blanca con sombra en claro; color de acento con brillo en oscuro). `Segmented`, `ChipCristal`, `ToggleCristal` y, en la web, `.segmented`, `.seg.is-on`, `.cal-filtro`, `.cal-tog` (reglas al final de `styles.css`).
- **Gestos de deslizar solo en la app** (`ui/Gestos.kt`, `GestoFila`): **izquierda = positivo, derecha = negativo**; hay que pasar el 32 % del ancho. Cada gesto se activa o desactiva en Ajustes → General → Gestos (`Ajustes.gestosOff`, ids en `Gestos.todos`). Hechos: novedades, episodios, corazones, cola, canciones, descargas, diario y capítulos. Pendientes: ver `PENDIENTES.md`. Sin deslizar entre secciones. En la web no hay gestos.

## Hecho en la 0.21.0 (decisiones)
- **Gestos**: `GestoFila` pinta el color solo en el hueco que deja la fila al moverse (las filas translúcidas dejaban ver el fondo coloreado) y lee las acciones con `rememberUpdatedState` (antes capturaba lambdas viejas). Nuevos: `albumes` (← a continuación, → quitar descarga), `reproductor` (deslizar la carátula: ← siguiente, → anterior) y «La he vuelto a ver» en `diario` (← sobre vistas; añade hoy a `revistas`). «Deshacer» real: no hecho.
- **Descargas de música**: `LocalDescargadas` (ids descargados, provisto en `MainActivity`) marca las canciones; «Borrar descarga» sustituye a «Descargar»; `MusicaDescargas.borrarCanciones`; `BarraSeleccion` (pulsación larga) en álbum y playlist; `DescargasScreen` con resumen, tamaños, detalle por canción y «Reintentar» solo si falta algo.
- **Calendario** a pantalla completa (app y web): Mes/Agenda (agenda en hoy, lo antiguo arriba), «Hoy» y «(N)» en la cabecera del mes, «Sin fecha todavía», botón **Seguir** (busca en TMDB y apunta como pendiente; en la app con aviso activado). Estrenos: si el próximo capítulo no trae `air_date`, se usa el de la temporada (`/tv/{id}/season/{n}`) y se marca «prevista» (`InfoSerie.prevista`, app y servidor). Las series pendientes también se siguen.
- **Avisos de estreno** (solo app): `data/Avisos.kt`, trabajo periódico cada 6 h, canal «Estrenos»; apagados por defecto, campana por serie/película (`Ajustes.avisosClaves` «tv:123»/«movie:456») e interruptor general en Ajustes → Series y películas. Avisa el día del estreno y cuando la fecha aparece o cambia; la primera vez solo la apunta. Sin web, sin hora elegible.
- **Copia automática**: frecuencia Nunca / Cada día / Cada semana + hora + día de la semana (app `CopiaAuto`: trabajo único con retardo que se reprograma solo; servidor `ultimaProgramada`, comprobación cada 15 min). Quitada la tarjeta manual; «Importar copia» junto a «Hacer ahora».
- **Carátulas de temporada**: `InfoSerie.posters` / `DetalleTmdb.temporadas[].poster` (TMDB `seasons[].poster_path`), con la de la serie de respaldo.
- Web: el botón de ordenar va en `.barra-pestanas` junto a las pestañas.

## Hecho en la 0.22.0 (decisiones)
- **Libros** = `media_items` con `tipo="book"` (+ columnas `autor`, `ext_id`; Room v12, servidor migración 18). Estados: pendiente = Quiero leer, viendo = Leyendo, visto = Leído, dejada = Abandonado. Corazón, nota 0–10, comentario, fecha única, calendario, copia. **Sin fecha** es válido (`visto_en` 0; nunca se pone «hoy» sola). Sin duplicados (ISBN/ext_id o título+autor).
- **Calibre-Web por OPDS** (`LibrosApi` en app, `libros.ts` en servidor): en casa → fuera de casa, usuario y contraseña cifrados, sin sincronizar y fuera de la copia; manual o automático semanal/mensual. Solo añade lo que falta; leídos sin fecha. Búsqueda en castellano: Google Books (`langRestrict=es`, clave opcional) + Open Library. Hardcover/Goodreads descartados.
- **Búsqueda «Mi contenido / Fuera»**: Fuera = TMDB (Seguir → pendiente), libros (Quiero leer) y MusicBrainz (discos, solo información). La app busca directo; la web usa el servidor.
- **Trakt = segunda fuente de fechas** de estreno (`next_episode`, hora de España); solo si TMDB no da fecha; «prevista (Trakt)».
- **Vista previa de episodio** (app `VistaPreviaScreen`, ruta `preview/{id}`, `LocalAbrirVista`; web `VistaPrevia.tsx`): pulsar no reproduce. Reproducir con otro sonando: el nuevo suena ya y el anterior queda justo detrás en su punto (`reproducirDesdeVista` / `playKeeping`). Widgets y Android Auto reproducen al pulsar. Botón «Cap. N» en el reproductor baja a los capítulos.
- **Novedades → En cola**: lo nuevo en Novedades se añade al final de la cola; al salir de Novedades se quita solo lo que entró solo. La primera vez solo anota lo que ya había. Si no hay nada cargado, queda pendiente hasta que empiece algo (app: prefs `colaAuto`; web: `localStorage mementos-nov-*`).
- **Widget de Novedades = cola de reproducción** (música y podcasts): el que suena arriba con barra de progreso a lo ancho y play/pausa, y los 3 siguientes; sin nada cargado, Novedades. Acción `ACCION_WIDGET_COLA`.
- Daniel descartó (20-dic-2026): Hardcover y Goodreads. No proponer de nuevo escritura de etiquetas, nivelación de volumen, saltar silencios, velocidad por podcast ni capítulos incrustados en MP3.

## Hecho en la 0.23.0 (decisiones)
- **Carátulas de Calibre-Web**: las imágenes OPDS piden usuario y contraseña, así que la importación las **baja** con las credenciales (app: `filesDir/portadas`, JPEG reducido; servidor: `DATA_DIR/portadas`, servidas en `/api/portadas/:f`). Al reimportar solo se rellena la carátula de los libros sin una visible. Acepta `image` o `image/thumbnail`. `LibrosApi` recibe ahora el `Context`.
- **Calendario rehecho** (app y web): sin «volver»; píldora con + Seguir, Mes, Agenda, Hoy; sin Vistos/Próximos; filtros Series/Pelis/Libros/Podcasts/Música en una línea (`SegmentedMulti`); pulsar el mes = hoy. `GlassIconToggle` aparte de `GlassIconButton`.
- Dejadas con comentario; fichas de temporada y de capítulo (`FichaTemporada`, `FichaCapitulo`; servidor `/api/tmdb/tv/:id/temporada/:n/info`). Series sin `next_episode_to_air`: estreno de temporada o de serie («prevista»). Gestos: banda a toda la altura (`matchParentSize`) y tarjeta de Ajustes con píldoras de color. Descargas: aviso según wifi.

- **Posición de episodios (dic-2026)**: nunca se pierde el punto de un episodio a medias. Al entrar por la cola arranca en su `positionMs` (no en 0); `saveNow` no pisa un punto guardado >10 s con una posición <3 s; `onPositionDiscontinuity` guarda el punto exacto del episodio que se deja. Respetar esto en cualquier cambio del reproductor.

## Hecho en la 0.24.0 (decisiones)
- **Un solo widget: «En cola»** (`NovedadesWidget`, etiqueta «Mementos · En cola»). Quitado «Seguir escuchando» (`SeguirWidget`). `apuntarWidget` no borra lo que enseña cuando Media3 no tiene elemento actual un instante (evita que se «resetee»).
- En cola (app): `ColaLista` lleva arriba la tarjeta «Suena ahora» (cabecera de la lista, `Reordenar(antes = 1)`); web `.cola-ahora`.
- Calendario: los estrenos se calculan priorizando pendientes > viendo > vistos (hasta 400; antes `take(150)` por id dejaba fuera lo último añadido). Respaldo de fecha (temporada, serie, `m.estreno`) siempre que falte el día.
- Libros: filtros «Quiero» / «Dejados». Mosaico: la celda ya no recorta el texto.

## Hecho en la 0.24.1 (decisiones)
- **Android Auto, primera prueba en coche (21-dic-2026)**: las pestañas Podcasts | Música funcionan. El coche **tiñe de blanco** los iconos de las pestañas: deben ser siluetas blancas sobre transparente (`res/raw/tab_podcasts.png`, `tab_musica.png`), no cuadrados de color. Las carpetas sin icono salen con un triángulo de error: Playlists, Álbumes y Artistas llevan el suyo (`carpeta_playlists/albumes/artistas.png`). Toda carpeta nueva de Android Auto debe llevar icono propio.
- Sin confirmar en el coche: carátulas de álbumes y playlists, botones propios, reanudar música.

## Hecho en la 0.25.0 (decisiones)
- **Jellyfin = solo lectura** (nunca se escribe en él). Conexión por **clave de API** (cabecera `X-Emby-Token`): direcciones en casa/fuera (casa con 3 s de espera), usuario (se lee su «visto»; `/Users`) y bibliotecas elegidas (`/Users/{id}/Views`, solo `movies` y `tvshows`). Clave cifrada, sin sincronizar y fuera de la copia (app: `Ajustes.jf*`, Keystore; servidor: ajustes `jf_*`, AES-256-GCM). App sola (`data/Jellyfin.kt`, `JellyfinApi`, `JellyfinCard`) y servidor (`server/src/jellyfin.ts`, rutas `/api/jellyfin/*`, tarjeta web).
- Cruce por `ProviderIds.Tmdb`; sin id se cuenta aparte y se salta. Series: capítulos vistos con `IsPlayed=true` (sin especiales) y `UserData.Played` de la serie = completa. **Visto**: solo rellena (no pisa fechas ni estados). **Pendiente**: lo no visto de las bibliotecas elegidas, solo si no existe ya. **Volver a ver**: se guarda por título la última fecha de Jellyfin (`jf.vistas` / `jf_vistas`); solo si ya había una (no en la primera sincronización), el título está «visto» aquí, la fecha es más reciente y de un día no conocido, se añade a `revistas`. Cada 6 h + «Sincronizar ahora». **No empuja nada a Trakt.** Sin probar contra un Jellyfin real.
- **Deshacer** (`ui/Deshacer.kt`, `AccionGesto.conDeshacer`, aviso en `MainActivity`): se ofrece en episodios (escuchado, corazón, Novedades; `restoreState`), cola (pasar a continuación y quitar) y diario (visto, dejada, volver a ver). No en borrar descargas, quitar de playlist ni capítulos. Con Trakt conectado, «Vista hoy» y «La he vuelto a ver» no ofrecen deshacer.
- Libros: deslizar a «Leído» pregunta la fecha (`PedirFecha`); la ficha ya lo hacía.
- Avisos de estreno: una vez al día a `Ajustes.avisosHora` (trabajo único que se reprograma, `Avisos.milisHastaLaProxima`).
- En cola: tocar un elemento deja lo que sonaba como el primero de lo que viene, en su punto (`playQueueIndex`, web `playQueueAt`; `retomar`).
- Búsqueda de libros: Google Books en castellano **y** sin filtro de idioma, Open Library de apoyo; sin duplicados por título|autor.
- Android Auto: raíz con música = Podcasts, Música, En cola (`QUEUE_ID`); iconos `res/raw/carpeta_*.png` y `tab_*.png` (cristal; las pestañas son siluetas blancas). Título del coche = `tituloCoche`, línea = `lineaPodcast`; carátula compuesta (`playback/CaratulaCoche.kt`) solo para el elemento que suena. Widget: `restaurarUltimo` al arrancar el servicio.
- Dependencias: Vite 8.4.5; Android congelado (Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1: lo nuevo pide AGP 9.1).

## Hecho en la 0.25.1 (decisiones)
- Jellyfin: la clave de API va por `Authorization: MediaBrowser Client=…, Token="…"` **y** `X-Emby-Token` (Jellyfin reciente retira la segunda), con reintento `?api_key=` si da 401/403. El error nombra el host y el código.

## Hecho en la 0.25.2 (decisiones)
- **La cola nunca se vacía sola** (Daniel, 22-dic-2026): Novedades → En cola **solo añade** (al final; si está vacía, la empieza, en el orden de Novedades). Sustituye a la decisión de la 0.22.0 («al salir de Novedades se quita lo que entró solo»), que borraba cosas con quitar, «Vaciar» o escuchar. Lo «en espera» entra al conectar el reproductor o a los 4 s (`volcarPendientes`). Igual en la web (`sincronizarNovedades` en `player.ts`).
- Carátula del coche (`ponerCaratulaCoche`): el elemento que suena lleva solo `artworkData` compuesta y `artworkUri = null` (la dirección original va en `EX_ARTCOCHE`); al dejar de sonar recupera su `artworkUri`. **Sin confirmar en el coche.**
- `PanelDialog`: ventana a pantalla completa (`decorFitsSystemWindows=false`, `systemBarsPadding` + `imePadding`); tocar fuera cierra. Comentario de la ficha: tecla Hecho + «Guardar comentario».
- `playback/Diag.kt` + tarjeta **Diagnóstico** en Ajustes → General (cola automática y carátula del coche).

## Pantalla Mementos (decisiones, 22-dic-2026)
- Resumen tipo «Wrapped» en **app y web**, detrás de la sincronización app ↔ servidor. Diseño y datos: `diseno/mementos/README.md`.
- Se guardan las 18 plantillas; cada vez se encadenan 4–5, una por bloque, variando. «Compartir como imagen» en la primera versión.
- Los capítulos con fecha de estreno (serie marcada entera) no cuentan como fecha de visionado en el resumen. Curiosidades sin IA.

## Hecho en la 0.26.0 (decisiones)
- **Sincronización app ↔ servidor** (`server/src/sync.ts`, `POST /api/sync`, tabla `sync_bases`; app `data/Sincro.kt`, `Episode.changedAt`, Room v13; tarjeta `ui/SincroAjustes.kt`). Primera vez manda la app; después gana el cambio más reciente. Ajustes y contraseñas nunca se sincronizan.
- **Certificado propio de música (app)**: se fija la huella SHA-256 que Daniel acepta (`musica.huellas`); no volver a aceptar cualquier certificado. El servidor sigue con `rejectUnauthorized:false` (no afecta a Google Play).
- **Pantalla Mementos**: escrita una sola vez en `web/src/mementos/` (React). La web la importa; la app carga `app/src/main/assets/mementos.html` en un WebView (`ui/MementosScreen.kt`). **Si se toca `web/src/mementos/`, ejecutar `npm run build:app -w web` y subir el HTML.** Datos con la misma forma en `data/MementosDatos.kt` y `server/src/mementos.ts` (`GET /api/mementos/datos`).
- 18 plantillas; una por bloque, sin repetir la anterior; 10 días o menos = 3 pantallas.
- **Sin hacer**: anécdotas de Wikipedia, importar historial antiguo de Navidrome (`GET /api/scrobble`), páginas de libros, categoría de los podcasts.

## Hecho en la 0.27.0 (decisiones)
- **Cola** (Daniel, 23-dic-2026): pulsar algo que no está en la cola nunca borra nada. Sonando algo: sigue y lo pulsado va al final («Añadido a la cola»); en pausa: suena lo pulsado y lo anterior pasa al final. En app, web, widget y Android Auto.
- **Episodio entero al reproducir** (app), también con datos; se borra al escucharlo entero; las descargas a mano se respetan. La web usa el búfer del navegador.
- **Claves de consulta** (TMDB y Google Books) sí se sincronizan (`/api/claves`; nunca se borran entre sí; fuera de la copia). Contraseñas y sesiones, no. Sustituye a «ajustes nunca se sincronizan» para estas dos.
- Portadas de libros: la app las sube (`PUT /api/portadas/:f`); el servidor nunca guarda rutas `file:`.
- **Mementos**: 40 plantillas (`plantillas.tsx` 1–18, `plantillas2.tsx` 19–40). Anécdotas en `wiki.ts` (es.wikipedia, sin IA, caché en localStorage). Encabezado «Los Mementos de <usuario del servidor>». Compartir = imagen larga de las fichas visibles (`compartir.ts`, `modern-screenshot`); `.m-compartir` no sale en la imagen y `.m-solo-captura` solo sale en ella. Las carátulas de fuera entran por `GET /api/imagen` (solo las ya apuntadas) en la web y por `Puente.imagen()` en la app. Al tocar `web/src/mementos/`: `npm run build:app -w web`.

## Hecho en la 0.28.0 (decisiones)
- **Cola** (Daniel, 24-dic; sustituye a «lo anterior queda el primero de lo que viene»): al tocar uno de la cola suena ese, el resto mantiene su orden y el que sonaba pasa **al final**; igual con «siguiente» en un episodio sin terminar (las canciones siguen como siempre). Nunca queda nada escondido por detrás del actual. X en «Suena ahora» quita lo cargado. Vale para app, web, widget y Android Auto.
- **Cola de podcasts compartida** móvil ↔ web (`server/src/cola.ts`, `POST /api/cola`, app `ColaGuardada` + `Sincro`): gana el cambio más reciente. La cola completa se guarda en la app. La de música, pendiente.
- **Vídeo de Mementos** (`web/src/mementos/`: `video.ts`, `ritmo.ts`, `VideoPanel.tsx`, `animar.ts`): 1080×1920, 30 fps, MP4 H.264 + AAC con `mediabunny` (y `@mediabunny/aac-encoder` donde no hay AAC). Solo música de Mementos o silencio, con aviso de derechos antes de generar. La app sirve la canción en `https://cancion.mementos/<id>` (sin red) y comparte con `com.instagram.android` o guarda en `Movies/Mementos`. Sin registro en Meta (sin botón directo a historia). Música del móvil: descartada.
- Botones foto y vídeo arriba a la derecha; las plantillas de cierre ya no llevan botón propio.
- Al tocar `web/src/mementos/`: `npm run build:app -w web`.

## Hecho en la 0.29.0 (decisiones)
- **«Mementos» (sección) se llama «Rebobina»** (Daniel, 24-dic). La app sigue siendo Mementos; los nombres internos (`mementos`, `Seccion.MEMENTOS`, `web/src/mementos/`) no cambian.
- **Formato de historias** (`Historia.tsx`): una plantilla por pantalla, escalada para que quepa entera (se dibuja a 390 de ancho); tocar, deslizar en las dos direcciones o flechas. **Estética gráfica de siempre** (polaroids, tonos del icono, Caveat, materiales); no la índigo de la primera maqueta. Lo que no quepa bien se recorta, no se encoge.
- 50 plantillas (`plantillas3.tsx`, 41–50) + portada (`Portada.tsx`). Cada vez: portada + 1 de portada + 3 cifras + 2 fechas + 2 curiosidad + 1 cierre (10 días o menos: portada + 1 + 2 + 1).
- Botones elegir / otra versión / foto / vídeo, solo icono, arriba en la historia. **La foto es de la pantalla visible** (sustituye a la imagen larga). El vídeo usa las mismas pantallas.
- Fraunces cursiva 600 solo en «¿qué quieres recordar?» y «¿de cuándo?».
- **«Ordenar»**: solo icono, junto a las pestañas, a la derecha de la lupa, en todas las secciones (app `MenuOrdenar`; web `SortMenu`, en Podcasts vía `JuntoAPestanas`). Música: álbumes por título, artista, año o añadidos; artistas y playlists por nombre; cada dispositivo guarda el suyo.

## Spotify (decidido el 24-dic-2026)
- Solo se importa el historial antiguo que Spotify entrega al pedirlo, con tutorial en app y web. **Descartados**: reproductor de Spotify, conexión automática (Daniel no tiene Premium) y Last.fm (ya no escucha música en Spotify).

## Hecho en la 0.30.0 (decisiones)
- La sección vuelve a llamarse **Mementos** (Daniel, 24-dic; anula «Rebobina» de la 0.29.0).
- App: la historia de Mementos va a **pantalla completa** (sin cabecera de sección, minirreproductor, menú ni barras del sistema); al cerrar vuelven. El HTML avisa con `Puente.historia()` y «atrás» llama a `window.mementosAtras()`.
- **Jellyfin a medias** (solo lectura): `Filters=IsResumable`; pendiente/nuevo pasa a «viendo»; punto por título (`jf_puntos` en servidor, `jf.puntos` en app; sin sincronizar) que se refresca al sincronizar y al abrir la ficha (máx. 1/min). No se muestra en «dejadas».
- **Spotify**: solo el «historial de reproducción ampliado» (.zip); ≥30 s, sin podcasts, id `sp:…`, solo suma (`server/src/spotify.ts`, `data/Spotify.kt`, mismas reglas). `music_listens` gana `album` y `ms` (Room v14, migración en el servidor). Lo importado **no entra en `/api/sync`**: `/api/spotify/resumen|listens`, solo viaja si no coincide. No hay borrado de lo importado. Carátula y género: por disco, servidor de música y si no Apple (máx. 18 consultas a Apple por vez). Sin probar con un fichero real.
- `/api/escuchas` devuelve todo (antes 800 días).


## Página web (dagalab.es/mementos; antes en dagarin.es), rehecha el 24-dic-2026
- 27-dic-2026 (Daniel): la tarjeta final del vídeo pasa a decir «dagalab.es/mementos» (sustituye a «el texto no cambia»; pendiente de hacer).
- Fuente `landing/plantilla.html` → `cd landing && python3 construir.py`. Imágenes nuevas `landing/uploads/mementos/v2-*.webp` (datos inventados).
- **No mencionar autoalojado, servidor propio ni Docker**: Mementos vive en el móvil; la web es opcional. Datos a mi alcance, sincronizados solos o metidos a mano. Estilo polaroid + datos + pódcast, en primera persona.

## Hecho en la 0.30.1 (decisiones)
- **Firma del vídeo** (`video.ts`, `firma`): tarjeta crema con el logo (icono 2) y el texto exacto «Muy pronto podrás crear tus propios mementos. Visita dagarin.es/mementos», por encima de lo que tapa Instagram (`PIE_Y`). Las fichas toman la forma del hueco libre.
- Al fotografiar fichas (`domToCanvas`/`domToPng`) pasar siempre `width`/`height` propios: la historia las enseña ampliadas con `transform` y, sin eso, salen corridas.
- Estrellas de la web: al señalar con el ratón se rellenan hasta esa y sale el número debajo.

## Vídeo de Mementos: cartel (24-dic-2026, hecho en la 0.32.0)
- El cartel «Muy pronto…» irá como **tarjeta final** del vídeo, no como banner fijo (sustituye a la «Firma del vídeo» de la 0.30.1). El texto no cambia.

## Página web: textos (24-dic-2026, segunda tanda)
- Lo escrito a mano (Caveat) empieza con mayúscula. Los textos de «Cómo empezó», Mementos y «Mis datos» son de Daniel: no reescribirlos.
- Cada sección lleva su captura de la web bajo el texto (`landing/uploads/mementos/v3-web-*.webp`, datos inventados).
- Anuncia «Pronto, tu música en tu móvil» (archivos del teléfono): vuelve a estar pendiente en la app.

## Hecho en la 0.31.0 (24-dic-2026)
- **Cola de música compartida** móvil ↔ web (`POST /api/cola/musica`; viaja la ficha de cada canción, hasta 500 en web y 300 en app). Gana el cambio más reciente; nunca corta lo que suena; vaciarla también se comparte.
- **Historial de Navidrome** (`GET /api/scrobble`, Navidrome ≥0.64): se guarda como `nd:<canción>`, contando la **canción entera** (decisión de Daniel). Solo añade; si Mementos ya tenía esa escucha (±60 s), manda la suya. Viaja entre app y web por el mismo camino que Spotify.
- **Deslizar hacia abajo** en el reproductor = **volver atrás**, sigue sonando (decisión de Daniel). Gesto `bajar`.
- **Nada de `vh`/`dvh` en `web/src/mementos/`**: en el WebView de la app pueden valer 0 (el panel del vídeo quedaba fuera de la pantalla). El WebView va con `MATCH_PARENT`.

## Hecho en la 0.32.1: reproductor grande como hoja (25-dic-2026)
- No es una ruta del NavHost: es una capa en `MainActivity` (`playerEn` = entrada sobre la que se abrió; se aparta al navegar desde ella y vuelve al regresar). Abrirlo con `abrirPlayer()`, nunca `navigate("player")`. Así lo de debajo no cambia de tamaño durante la animación.

## Exportar, Ajustes y fichas 51–52 (25-dic-2026, en `main` sin versión)
- **Exportar** en Ajustes → General → Sincronización (Daniel, 25-dic), app (`data/Exportar.kt`, `ui/ExportarCard.kt`, sin servidor) y web (`server/src/exportar.ts`, `GET /api/exportar/…`): mismas reglas en los dos. Al tocar una, tocar la otra.
- **Subir todo a Trakt**: lee antes lo que Trakt ya tiene, sube solo lo que falta, nunca borra; 420 = límite de cuenta gratuita.
- **Ajustes → General** en tres pestañas: Apariencia, Sincronización, Varios.
- Mementos: 52 plantillas. «paginas» (Google Books/Open Library) y «temas» (`itunes:category` del feed). Sin cambios de base de datos.

## Hecho en la 0.33.1 (25-dic-2026)
- **Punto de escucha**: se usa `Episode.puntoMs` (web `puntoSeg`), no `if (!played) positionMs else 0`: lo ya escuchado también conserva el punto al oírlo otra vez; al terminar se guarda 0 (`savePosition`). Daniel vio que se perdía al cambiar en la cola (app y coche); **causa sin confirmar en su caso**: si vuelve a pasar, mirar Diagnóstico → «Puntos de escucha».

## Hecho en la 0.33.0 (25-dic-2026)
- **Dejadas en Trakt**: «Subir todo» las incluye (`/users/hidden/dropped`, mismas reglas en `trakt.ts` y `Trakt.kt`). Quitado el plan B `progress_watched` (no es «dejar» y tapaba el fallo; sustituye a lo dicho en la 0.18.8). Lo que contesta Trakt queda en `trakt_envio` / `trakt.envio` y se ve en Ajustes. **Sin confirmar** que Trakt muestre como dejada una serie sin capítulos vistos.
- **Fichero para Trakt** (`exportar.trakt` / `Exportar.trakt`): formato sacado del código del importador de trakt-web (`media_type` movie|episode|show; en episodios `tmdb_id` es el de la serie; `watched_at` ISO o `unknown`). Nunca una fila sin fecha, nota ni pendiente (Trakt la daría por vista). Sin dejadas: no las importa. **Sin probar con una subida real.**
- **Baúl** (`web/src/mementos/Baul.tsx`): espera al preparar los Mementos y el vídeo; solo anima `transform`/`opacity` (no se corta mientras se genera el vídeo).

## Hecho en la 0.32.0 (25-dic-2026)
- **Enlaces en las notas**: el servidor guarda los `<a>` como `[texto](dirección)`; la web los pinta con `Enlazado` (y `sinEnlaces` en resúmenes). La app usa `htmlAnotado` (http, www y correos).
- **Vídeo**: tarjeta «Muy pronto…» al final (`cierre` en `ritmo.guion`), sin banner fijo; sustituye a la firma de la 0.30.1.
- **Minirreproductor (app)**: deslizar hacia abajo lo quita; play en el icono de Podcasts o Música (también en pausa) lo recupera; vuelve solo al pedir que suene otra cosa (`PlayerHolder.pedidas`) o al abrir el grande. Sube y baja deslizando.

## Hecho en la 0.34.0 (25-dic-2026)
- Android Auto: con una canción, botones de anterior/siguiente (`refreshButtons` deja la lista vacía); «Para ti» = cola de lo que suena (`onGetLibraryRoot` con `isSuggested` → `SUGGESTED_ID`). Daniel **descartó las 4 pestañas** (Novedades · colas · Biblioteca).
- Canciones sin duración en el audio: `ChapterPlayer.getDuration` usa la de la ficha. Sin confirmar que fuera la causa de la barra que faltaba.

## Hecho en la 0.35.0 (25-dic-2026)
- **Música del móvil**: `data/MusicaLocal.kt` (catálogo de la carpeta elegida, solo lectura, incremental), `work/CatalogoWorker.kt`, `data/CaratulasProvider.kt`, `ui/Ordenando.kt` (muñeco). Ids `loc:…`, playlists `local:N`; Room v15 (`local_songs`, `local_lists`). `MusicaApi` mezcla móvil y servidor; repetida = una y suena la del móvil. **Lo que solo está en el móvil no viaja** al servidor, a la web ni a Trakt. Las playlists del móvil entran en la copia (`playlistsMovil`).
- **Colas**: episodios y canciones nunca en la misma cola (app y web); la de la otra sección se guarda y se ve en «En cola». El coche tiene una sola.
- **Corazón en canciones** = nota 8; quitar = sin nota.
- Android Auto: fila «Añadir a la cola» en álbumes y playlists; tocar canción añade; `TintableAttributionIcon`.
- Barra de progreso convirtiendo: `estimateContentLength=true` + salto por tasa constante. **Sin confirmar.**

## Hecho en la 0.36.0 (25-dic-2026)
- **Diario de Mementos**: pestañas Agenda · Álbum · Resumen (diseño en `diseno/diario/`). Una sola pieza React para app y web: `web/src/mementos/diario.ts` (qué pasó cada día, con pruebas en `web/test/diario.test.ts`) y `Diario.tsx` + `diario.css`. Sale de los mismos datos que el Resumen; se leen 2 meses y «Ver meses anteriores» amplía (6, 24, todo). Las horas de series y películas salen de la duración de TMDB; sin ella se cuentan veces.
- Al mes se llega tocando la fecha del Álbum o el calendario de un día de la Agenda. El corcho se pone y quita con el botón del tablero (junto a las pestañas) y se recuerda en cada dispositivo.
- **Notas del día**: `data/NotasDia.kt` (`notas-dia.json`) y tabla `day_notes` (`server/src/notas.ts`, `/api/notas`). En cada día gana la última escrita; texto vacío = borrada. Van en la copia (`notas`).
- Puente de la app: `guardarNota`, `abrir(tipo,id,clase)`, `atras(si)`.
- Calendario: las canciones llevan carátula (`MementosDatos.caratulas`, `/api/escuchas`). Nunca la habían tenido.
- Canciones locales borradas (Daniel, 25-dic; para la siguiente versión): sonar la del servidor si la tiene; si no, saltarla y marcarla «ya no está».

## Hecho en la 0.37.0: Android Auto (26-dic-2026)
- **Una pestaña por cola** (podcasts y música): sustituye a la única «En cola» (y a «El coche tiene una sola» de la 0.35.0, en lo que se enseña).
- **Sin botón «Episodio siguiente»** en el reproductor del coche.
- En su hueco, **botón que alterna podcasts ↔ música**, con el icono de la sección a la que se pasa.
- Raíz con música: Podcasts, Música, **Cola pódcast** (`QUEUE_ID`) y **Cola música** (`SONG_QUEUE_ID`). La que no está cargada sale de `ColaGuardada`; al cambiar, `apuntarSaliente` guarda el punto. Sin música, «En cola» como antes.
- Botón `CMD_CAMBIAR_COLA` (`ic_coche_musica` / `ic_coche_podcast`).
- Canción del móvil borrada: `recuperarCancion` (al fallar la carga) → `igualEnServidor` o «Ya no está» (`MusicaLocal.marcarPerdida`).
- Menú de Mementos (`diario.css`): copia las piezas `.segmented` de la web; si cambian esas, cambiar también estas.

## Hecho en la 0.38.0 (26-dic-2026)
- **Sincronizar (Series y Películas)** lo hace todo: servidor → Jellyfin → Trakt traer → Trakt subir lo que falta → servidor (app `data/SincroTodo.kt`; web, en `screens/Diario.tsx`, sin los pasos del servidor). Daniel sabe que lo borrado a mano en Trakt se vuelve a subir.
- **Nota del día**: la app la manda al escribirla (`sincronizarSoloNotas`); el diario se relee al volver a la pantalla.
- La Agenda no tiene selector de tipo (solo el Resumen).
- Espera de los resúmenes: `Baul.tsx` clava en un corcho lo que saca del baúl, abajo y sin fondo (`.m-espera`).

## Hecho en la 0.39.0 (26-dic-2026)
- **Android 16**: `compileSdk`/`targetSdk` 36, AGP 8.13.2, Gradle 8.14.9, Kotlin 2.0.21. Media3 1.10.2, core 1.17.0, activity 1.12.4, lifecycle 2.9.4, navigation 2.9.8, Room 2.8.4, WorkManager 2.11.2. Compose BOM sigue en 2026.06.01: desde 2026.08 pide AGP 9.1 y compileSdk 37.
- Con poca memoria, compilar con `--max-workers=2 -Dorg.gradle.jvmargs=-Xmx1800m -Pkotlin.compiler.execution.strategy=in-process`.
- **Notas con HTML**: `limpiarHtml` (app, `RssParser.kt`), `htmlToText` (servidor) y `limpiarNotas` (web, al pintar lo ya guardado).
- **Chinchetas**: giro fijo por posición (`INCLINACIONES`, `Diario.tsx`). **Nota del día**: `limitarNota` (70 letras, un salto); la letra encoge hasta 15 px para caber en dos líneas.
- **Polaroids**: posiciones y medidas iguales en `data/Polaroids.kt` y `screens/Music.tsx` (tocar las dos). Canción y artista en Caveat (`res/font/caveat.ttf`); sin texto en miniaturas. Portadas con reintento; el servidor no guarda en caché un error de portada.
- Daniel descartó (26-dic) «Tu año en Mementos», las estadísticas unidas por origen y el minirreproductor web en ventana propia.

## Manual y correo de soporte (27-dic-2026)
- Manual de usuario en `landing/manual/`: `cd landing/manual && python3 generar.py` → `Mementos-Manual.pdf` (texto en `texto.py`; capturas en `capturas/`, de la web con datos inventados, aplanadas con `preparar.py <carpeta de originales>`: **sin transparencias ni sombras**, para Vista Previa de Mac).
- Dice **versión 1.0** aunque la app aún no se haya publicado (Daniel): no subir ese número sin que lo pida.
- Portada: manda el logo de Mementos; DagaLab solo como «Parte de DagaLab», pequeño.
- Publicado en `dagalab.es/mementos/manual/Mementos-Manual.pdf` (lo copia `migrar.py` de dagalab) y enlazado desde la página.
- Correo de soporte y contacto: **mementos@dagalab.es** (página y manual).

## Política de privacidad (28-dic-2026)
- Fuente `landing/privacidad/index.html`; `migrar.py mementos` (dagalab) la publica en dagalab.es/mementos/privacidad/. La app y el pie de la página enlazan ahí. Si cambia a qué servicios se conecta la app, actualizarla.

## Android Auto: cambiar de tipo (Daniel, 28-dic-2026; hecho en la 1.0.0)
- En el coche, elegir algo del otro tipo (pódcast sonando música, o al revés) suena al momento y lo anterior guarda su punto. Dentro del mismo tipo, la regla de la cola no cambia. Solo en el coche: móvil, web y widget siguen como están.

## Hecho en la 1.0.0 (28-dic-2026)
- **Android Auto**: elegir algo del otro tipo suena al momento y lo anterior guarda su punto (se pausa antes de cambiar de cola). Órdenes de voz (`data/Voz.kt`, `onSearch`). Ajustes → General → Varios → Android Auto (`ui/CocheAjustes.kt`): carátula adaptada/completa, al arrancar (lo último/pódcast/música), saltos, álbumes en mosaico/lista. Miniaturas (`data/Miniaturas.kt`). **Sin probar en el coche.**
- **Novedades → En cola**: solo se da por hecho lo comprobado en la cola (`sincronizarNovedades`); sin interruptor. Web igual, sin abrir Novedades.
- **Dos widgets**: Cola pódcast y Cola música.
- **Spotify**: carátulas cruzando por canción contra la biblioteca (`casar.ts` / `data/Casar.kt`, mismas reglas).
- Google Play: `.aab` en la Release, enlace de privacidad, aviso TMDB, materiales en `tienda/`.

## 1.0.0 rehecha (28-dic-2026)
- La 1.0.0 se rehízo una vez (versionCode 58); desde la 1.0.1 Daniel prefiere subir de número «para no liarnos», aunque no haya nada publicado en Google Play.
- **Widgets**: R8 fundía las dos clases de cola y salían iguales; regla `-keep class * extends …GlanceAppWidget` en `proguard-rules.pro`. No quitarla.
- **Spotify**: se casa también por disco+título (el export da el artista del disco); las carátulas ya buscadas no tienen tope; sus canciones van marcadas en el diario; en el vídeo se busca la canción en tu música (`buscarCancion.ts`).
- TMDB exige su logo además del aviso (FAQ de developer.themoviedb.org): pendiente del fichero.
- **Diario con historial grande**: de `musica` solo viaja el periodo y el año anterior; lo antiguo, resumido en `artistas`. La app pasa los datos a la página como fichero (`datos.mementos`), nunca en `evaluateJavascript`, y las carátulas tienen plazo de espera (lo que no llegue, otro día).
- Logo de TMDB («blue square 1»): `res/drawable/tmdb.xml` y `web/public/tmdb.svg`.

## Carátulas de lo de Spotify (28-dic, hecho en la 1.0.2)
- Diagnóstico en el servidor de Daniel: Navidrome 638/638 con carátula; Spotify 398 de 2325 sin ella. Causas: el cruce no quitaba «(2011 Remix)» ni el «The» del artista, y Apple solo se consultaba 18 discos por apertura. Ahora lo pendiente se completa por detrás (una consulta cada 3,5 s), en servidor y app.
- Las reglas de cruce están en tres sitios: `server/src/casar.ts`, `web/src/mementos/buscarCancion.ts`, `data/Casar.kt`.

## Hecho en la 1.0.2 (28-dic-2026)
- Diario (Agenda y Álbum, app y web): tocar una canción o un episodio lo pone a sonar y abre el reproductor (lo que sonaba pasa al final de su cola); serie, peli, libro o pódcast abren su ficha; un día con varias canciones enseña la lista. App: `Puente.sonar` y `PlayerHolder.playAhora`; web: `sonarAhora` y evento `mementos-reproductor`.

## Hecho en la 1.0.3 (29-dic-2026)
- **Coche, cambiar de tipo**: se decide solo por lo tocado y lo cargado. No fiarse de `lastBrowsed` para las colas: Android Auto las relee por su cuenta.
- **Coche, carátulas**: también con «Completa» se entrega `artworkData` (con solo la dirección `content://` no salía). Las de una cola se preparan antes de darla.
- **Ids de Navidrome**: cambian al reorganizar. Manda la carátula actual de la biblioteca; si un id ya no existe se busca por artista y título (app, servidor y al reproducir).
- **App de música**: `appCategory="audio"`, `APP_MUSIC` en los alias y `AudioAttributes` música/voz según lo que suene.
- Diagnóstico nuevo: «Toques en el coche» y «Último fallo al reproducir».

## Hecho en la 1.0.4 (29-dic-2026)
- **Coche, una sola carátula** (Daniel: «que mande siempre la carátula aunque se corte»): fuera la «Adaptada» (`CaratulaCoche.kt` borrado). La imagen va dentro (`artworkData`, sin dirección) en lo que suena y lo siguiente, y en las filas de listas y mosaicos (`CaratulasLista`, máx. 150). Con solo `content://` Android Auto no pintaba las de las listas.
- **Caché de carátulas** (`data/Miniaturas.kt`): clave por id de `getCoverArt` (no por dirección ni tamaño), `noBackupFilesDir/miniaturas`, 60 MB + 40 MB de la de la app (coil), borra lo menos usado.
- **Listas guardadas**: con el contexto `DeLoGuardado` (solo el coche) `MusicaApi` contesta lo guardado y lo renueva por detrás.
- Diagnóstico «arranque» y «lista». La música de Daniel va en calidad original: el retardo al empezar no es la conversión.

## Carátulas: vuelta a lo simple (Daniel, 30-dic-2026; hecho en la 1.0.5)
- «Las carátulas se leen y se mandan a Android Auto: sin caché, sin editar, sin complicaciones.» Cada elemento lleva en `artworkUri` la dirección de internet de su imagen (como antes de la 1.0.0). Fuera `Miniaturas`, `CaratulasLista`, la imagen compuesta e incrustada y la caché de coil de la 1.0.4. Sustituye a lo de carátulas de la 1.0.0, 1.0.3 y 1.0.4. **No volver a añadir nada de esto sin pruebas del coche y sin que él lo pida.** Confirmado en su coche con la 1.0.5 (30-dic): funciona.
- Siguen: la música del móvil por `CaratulasProvider` (sin eso el coche no puede leer esos archivos), las carpetas con icono propio y las listas guardadas (`DeLoGuardado`, no son carátulas).
- Aviso: la guía de Android Auto pide `content://` para las carátulas; con direcciones de internet en su coche salían, lentas.


## Hecho en la 1.0.6 (31-dic-2026)
- Avisos de descarga y ordenado con `FOREGROUND_SERVICE_IMMEDIATE` (Android los retrasaba 10 s y las descargas cortas no lo enseñaban).
- `Repository.recuperarDescargas` al arrancar y «Descargas» en Diagnóstico. Causa del botón que no descargaba: **sin confirmar**.
- `MusicaLocal`: el catálogo se relee como mucho cada 20 s, las claves se guardan y quitar la carpeta corta el catalogado al momento (`PlayerHolder.quitarDelMovil`).
- `overrides`: `glob` 15 para `@fastify/static` (aviso de seguridad).

## Hecho en la 1.0.7 (31-dic-2026)
- **Lo pedido a mano manda** (`Repository.descargarAMano` / `quitarDescarga`, prefs `descargasMano`): un escuchado descargado a mano se conserva; una descarga quitada o cancelada a mano no vuelve sola (ni al reproducir ni desde Novedades) hasta que se pida otra vez o se oiga entero. La interfaz usa estas dos funciones, no `startDownload`/`deleteDownload`.
- Al borrar el archivo de algo cargado, el reproductor pasa a internet (`alBorrarDescarga`). Aviso «Episodio descargado» que se queda, solo en lo pedido a mano. Comprobado por Daniel en su móvil (31-dic): todo bien.
