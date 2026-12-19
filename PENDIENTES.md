# Pendientes

## Borrador 0.1 (hecho)
- Feeds RSS, episodios con carátula propia, capítulos JSON con imagen, descargas, reproductor, Android Auto, 5 iconos.

## Versión 0.2 (hecho)
- Importar suscripciones desde OPML (⋮ → Importar OPML…), con opción de guardarlas además como lista. Exportar a OPML (todo o la lista que estés viendo).
- Listas de podcasts con nombre: crear, renombrar y borrar; elegir sus podcasts desde la lista o desde cada podcast (⋮ → Listas…). En Android Auto, las listas salen como carpetas.

## Probar en el móvil y en el coche (lo primero)
- [ ] Importar el OPML de Pocket Casts (Perfil → Ajustes → Importar y exportar → Exportar OPML) y revisar los que fallen.
- [ ] Listas: crear, añadir y quitar podcasts, renombrar, borrar; ver que en Android Auto aparecen como carpetas.
- [ ] Instalar la APK, añadir 2-3 feeds reales, comprobar carátulas por episodio y capítulos.
- [ ] Android Auto (modo desarrollador → orígenes desconocidos): árbol de podcasts/episodios y carátulas.
- [ ] Cambio de icono en Ajustes (cada lanzador lo refresca a su ritmo).

## Siguiente (propuestas, orden por decidir)
- [ ] Capítulos incrustados en el MP3 (ID3 CHAP) con su imagen, además de los de JSON.
- [ ] La carátula del capítulo también en la notificación y en Android Auto al cambiar de capítulo.
- [ ] Descarga automática de los episodios nuevos (por podcast) y limpieza de los ya escuchados.
- [ ] Temporizador de apagado, saltar silencios, velocidad por podcast.
- [ ] Marcar escuchado/no escuchado a mano, cola propia, orden de reproducción configurable.
- [ ] Icono monocromo (iconos temáticos de Android 13+) y tema claro/oscuro a elegir.

## Versión 0.3 (hecho)
- Mementos web: servidor Docker (Node 26 + SQLite) con la web. Feeds, OPML, listas, carátula por episodio, capítulos con imagen, reproductor con posición guardada, «Seguir escuchando», usuario y contraseña. Puerto 8095. Ver WEB.md.
- Entrega en cada «genera»: código a main → GitHub compila la APK; `mementos-X.Y.Z.zip` (con `tools/zip-web.sh`) + `actualizar-mementos.sh`, que instala, copia la BD, vuelve atrás si falla y crea la etiqueta vX.Y.Z en GitHub (→ Release con la APK).

## Probar la web (lo primero)
- [ ] Instalar en el Proxmox (WEB.md), crear usuario, entrar por http://IP:8095.
- [ ] Importar el OPML de Pocket Casts; escuchar un episodio con capítulos; ver que la carátula cambia.
- [ ] Publicarla con Nginx Proxy Manager (HTTPS) y entrar desde fuera.
- [ ] Comprobar que el script crea la etiqueta en GitHub (si no, poner GITHUB_TOKEN en /opt/mementos/.env).

## Versión 0.4 (hecho, 17-dic-2026)
- [x] Por podcast: botón «Marcar todo como escuchado».
- [x] Lista automática **Novedades**: los episodios nuevos que van llegando de los podcasts que sigues (no el archivo antiguo al suscribirte). Sale al escucharlo entero, al marcarlo como escuchado o al quitarlo de Novedades.
- [x] Por podcast: interruptor «Añadir a Novedades» (sí por defecto).
- [x] App (y Android Auto): los episodios que entran en Novedades se descargan solos; al terminar de escuchar uno, se borra su descarga. Ajustes: activar/desactivar y «solo con wifi». En Android Auto, carpeta «Novedades» la primera.
- [x] Contador de lo nuevo en todas partes: Novedades, «Todos», cada lista, cada podcast y la sección Podcasts del menú.
- [x] Menú inferior por secciones: Podcasts (ahora), Música, Series y Películas (próximamente).
- [x] Estilo de Agendario («Liquid Glass»): cristal en los controles (menú inferior, cabecera, pestañas, menús), tarjetas opacas, modo oscuro (sistema/claro/oscuro), letra Google Sans/Roboto.
- [x] Color de acento = el del icono elegido (botones de play, pestañas activas…); cambia al elegir otro icono.
- [x] Ajustes: elegir entre los 5 iconos también en la web (la app ya lo tenía).
- Pregunta de Daniel: ¿se guardan las listas por usuario? **No**: en el servidor los podcasts, listas y posiciones son comunes a todos los usuarios (el usuario solo protege la entrada). Separarlos por usuario va con la sincronización (ver abajo).

## Probar la 0.4 (lo primero)
- [ ] Novedades: esperar a que salga un episodio nuevo (o «Buscar nuevos») y ver que aparece, se cuenta y se descarga solo con wifi.
- [ ] Escucharlo entero: sale de Novedades y se borra la descarga.
- [ ] Android Auto: carpeta Novedades la primera, con su contador.
- [ ] Cambiar de icono y de modo (claro/oscuro) en Ajustes: el color de los botones cambia.

## Versión 0.5 (hecho, 17-dic-2026)
- [x] Diálogos de confirmación propios con el estilo de la app (web: sin `confirm()` del navegador; app: sin el AlertDialog de Material).
- [x] Ficha del podcast: carátula con marco de cristal sobre su color difuminado; botonera de cristal como el menú de Agendario; «Ocultar escuchados» y «En Novedades» como interruptores de cristal (encendido = color del acento con punto de luz).
- [x] Capítulos desplegables en la lista de episodios (pulsar «capítulos»); tocar uno empieza a escuchar desde ahí.
- [x] Web: versión abajo a la derecha (como Agendario).
- [x] Descripciones con tildes rotas («d&iacute;a»): se arreglan (web y app).
- [x] App: lo mismo que la web en la ficha del podcast (incluido «Ocultar escuchados»).
- [x] Play Protect no dejaba actualizar: cada APK de GitHub iba firmada con una clave de depuración distinta. Ahora la Release solo se publica con la clave fija (secretos ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS). La primera vez hay que desinstalar la app vieja (exportar antes el OPML).
- Pregunta de Daniel: ¿la lista se actualiza sola? Sí: el servidor busca episodios nuevos cada hora (REFRESCO_HORAS) y la app cada 2 horas; «Actualizar» es para no esperar.

## Probar la 0.5 (lo primero)
- [ ] Poner los 3 secretos de firma en GitHub y comprobar que la Release v0.5.0 sale con la APK.
- [ ] Exportar OPML, desinstalar la app vieja, instalar la 0.5.0 e importar el OPML.
- [ ] Android Auto en el coche.

## Versión 0.6 (hecho, 17-dic-2026)
- [x] Contador de episodios **sin escuchar** en cada podcast (antes solo contaba Novedades).
- [x] Web: botón «Volver» en la ficha del podcast, a donde estabas y a la misma altura (la app ya lo tenía).
- [x] Podcasts en mosaico o en **lista** (carátula, nombre, descripción, nº episodios, sin escuchar, fecha del último, marcar escuchado, quitar).
- [x] Ficha del podcast: episodios en lista o en **mosaico**.
- [x] Más efecto cristal en las carátulas (mosaico, lista y ficha).
- [x] Ajustes (app): espacio de lo descargado sin escuchar, por podcast, con botón para borrar.
- [x] Descargas: se borran también las automáticas que salen de Novedades sin escuchar; las pendientes (esperando wifi) se cancelan. Las manuales se respetan.
- [x] Estadísticas de escucha (app y web): tiempo escuchado por día/episodio y episodios terminados; lo marcado con el botón no cuenta.
- [x] Script: coge el zip de /opt y lo borra al acabar bien.
- Pregunta de Daniel: no veía «Ocultar escuchados» → tenía aún la 0.4 instalada.

## Probar la 0.6 (lo primero)
- [ ] Android Auto en el coche (árbol, Novedades, reproducir, pasar al siguiente).
- [ ] Ajustes → Estadísticas: tras escuchar un rato, sube el tiempo; al terminar un episodio, sube «escuchados enteros».
- [ ] Quitar de Novedades un episodio descargado solo → desaparece su descarga (Ajustes → espacio).
- [ ] Vista en lista y mosaico de episodios en la app y en la web.

## Versión 0.7 (hecho, 18-dic-2026)
- [x] **Novedades reordenable**: asa (los cuadraditos/rayas) en cada episodio para arrastrarlo arriba o abajo. El orden elegido se guarda (app y web).
- [x] **Ordenar** desde la cabecera (junto a Actualizar, ⋮ y el tipo de vista): más nuevo primero, más antiguo primero, alfabético y por duración. En Novedades, además, «Manual» (el del arrastre).
- [x] App, modo oscuro: hay títulos en negro que no se ven sobre el fondo oscuro. Revisar todos los colores de texto (títulos de sección, cabeceras, tarjetas) para que salgan claros.
- [x] Título de la sección donde estás: subirlo a la línea de los menús de arriba, con el icono a la izquierda y el texto centrado.
- [x] Botón «+ Lista» desalineado: alinearlo con el resto.
- [x] Botón **+**: además de pegar el feed, escribir un título y **buscar el podcast** en índices públicos (resultados con carátula, nombre y autor; tocar = suscribirse). Índices sin clave: Apple Podcasts (iTunes Search API) y fyyd; se juntan y se quitan repetidos por feed. App y web; la app busca por su cuenta, sin servidor.
- [x] **Temporizador para dormir** (app y web): en el reproductor, de 15 en 15 minutos (15, 30, 45, 60…) o personalizado; muestra lo que queda; al acabar se pausa y se apaga el reproductor.
- Cambio de decisión: antes era «sin buscador»; Daniel lo pide ahora expresamente (solo búsqueda por título, sin directorio ni recomendaciones).
- Orden y «Mi orden» se guardan en cada dispositivo (en la web, en el navegador); sincronizarlos va con la sincronización app ↔ servidor.

## Probar la 0.7 (lo primero)
- [ ] Novedades: arrastrar con el asa, salir y volver: se mantiene «Mi orden». Probar cada opción de Ordenar.
- [ ] Modo oscuro: ya no hay títulos negros; título de sección arriba con su icono; «+ Lista» alineado.
- [ ] Botón +: escribir un título (p. ej. «hoy por hoy») y añadir uno de los resultados (app y web). (Los dos índices respondieron bien en una prueba desde aquí y sus datos se leen correctamente.)
- [ ] Temporizador: 15 min o el tuyo; al acabar se apaga el reproductor.

## Versión 0.8 (hecho, 18-dic-2026)
- [x] **Novedades como cola**: al terminar un episodio que empezaste desde Novedades, empieza el siguiente de esa lista, en el orden que estés viendo (nuevo, antiguo, alfabético, «Mi orden»…; y si estás en una lista, solo los de esa lista). App y web: la cola es la lista tal como se ve. Android Auto: la carpeta Novedades sale en el orden elegido en la app y lo que se toque sigue con el resto de Novedades. Al reanudar tras reiniciar el servicio se vuelve a armar la misma cola. Probar: empezar desde Novedades, dejar acabar y ver que sigue el siguiente (también de otro podcast); cambiar el orden y repetir; con una lista elegida; en Android Auto desde la carpeta Novedades; en la web.
- Daniel: lo de la pantalla (tamaño/disposición), «si es lo que hay, es lo que hay»: no se toca.

- [x] **Android Auto y reproductor** (pedido 18-dic-2026): saltar entre capítulos con anterior/siguiente (volante, pantalla y notificación; al pasar del último capítulo, siguiente episodio); la carátula y el título cambian con el capítulo que suena; botones atrás 10 s / adelante 30 s; corazón (episodio que te gusta); botón de episodio siguiente; carátulas en cuadrícula en Android Auto; estado de escuchado en los episodios; icono (logo) más grande dentro del círculo. En la app: botones de capítulo anterior/siguiente y corazón en el reproductor.
- [x] **Android Auto, más mejoras** (elegidas por Daniel 18-dic-2026, maqueta A + C): (1) pantalla del reproductor a pantalla completa (maqueta A): carátula del capítulo lo más grande posible (la del episodio pequeña en la esquina), «Capítulo 3/12» en la línea bajo el título y **logo de la app (el icono elegido en Ajustes) arriba a la derecha**; (2) carpetas Novedades, Listas y Corazones con su propia carátula/icono (maqueta C) y **Corazones** como carpeta nueva con los episodios marcados; (3) en la tarjeta de pantalla dividida y en el panel ancho (maquetas D y E, según sus fotos del coche) el coche solo muestra título, una línea de texto, carátula, progreso y los botones que caben: título = capítulo, segunda línea = «Capítulo 3/12 · podcast». El logo arriba a la izquierda del panel lo pone el coche (icono de la app). Descartado por ahora: botón de velocidad en el coche. Maqueta: «Mementos: maqueta de Android Auto» (lienzo en Claude).
- [x] **Web**: «Capítulo n/N» y corazón en el reproductor, pestaña Corazones (servidor: columna `liked`, `/api/corazones`), y arreglo del dibujo de las carátulas (el reflejo lavaba las oscuras y dejaba sin borde las claras).
- Nota: el logo arriba a la derecha de la maqueta A y el de arriba a la izquierda del panel los pone Android Auto/el coche con el icono de la app; la app no puede colocarlo. Los botones extra (corazón, saltos) solo salen si el coche tiene sitio.
- Nota: en Android Auto la cola de Novedades/Corazones solo se aplica si lo último que abriste fue esa carpeta.
- PR #1 (capítulos en Android Auto, carátula por capítulo, corazón y botones) **fusionada en main** el 18-dic-2026; sin probar aún en un coche real.

## Probar la 0.8 (checklist de Daniel, 18-dic-2026)
- [x] Móvil: Novedades como cola (varios podcasts, cambio de orden, con lista elegida) y corazón en el reproductor.
- [x] Web: pestaña Corazones, corazón y «Capítulo n/N», carátulas, migración del servidor.
- [x] De 0.4–0.7: Android Auto básico (árbol, Novedades, reproducir y pasar al siguiente), estadísticas, descargas automáticas, buscador de podcasts, temporizador, modo oscuro y Release v0.8.0 con la APK firmada.
- [ ] **Sin probar aún (coche): lo nuevo de Android Auto 0.8**: saltar de capítulo con anterior/siguiente; carátula y título por capítulo, con «Capítulo n/N · podcast»; botones atrás 10 s / adelante 30 s / corazón / siguiente episodio; carpetas con icono (Novedades, Corazones, listas); episodio con corazón en la carpeta Corazones; seguir con el resto de la carpeta desde Novedades o Corazones; tarjeta dividida y panel ancho.

## Versión 0.9 (hecho, 18-dic-2026)
- [x] Web: título del podcast centrado; arrastre flotante en Novedades; diálogo de dormir con cristal y sin borde raro; Corazones solo con el icono.
- [x] Icono del móvil: escala 0.68 en los 5 iconos (regenerados con `tools/gen_icons.py`).
- [x] App, reproductor: dormir y corazón solo icono en la misma fila que anterior/play/siguiente, play más pequeño, barra más fina, sin saltos de 10/30 s (solo en la app).
- [x] App, cabecera: logo de Mementos arriba a la izquierda; iconos de sección en las pestañas; en un podcast: logo › carátula.
- [x] Corazones en la app (pestaña solo icono, con cola); «Marcar como no escuchado» y «Descargar» también en los menús de Novedades y Corazones.
- [x] App: vuelve al punto exacto de la lista/rejilla (Podcasts, Novedades, Corazones y ficha del podcast).
- [x] Etiquetas Podcasting 2.0 + botón ⓘ (app y web) con «Tags 2.0» arriba, notas con enlaces y enlaces de capítulos.
- [x] Subtítulos (solo si el episodio los trae), guardados y borrados al terminar / marcar escuchado / borrar.
- [x] Fecha de escucha (no al marcar a mano) en listas y base de datos (Room v6 y servidor).
- [x] Cola «Reproducir a continuación» (app y web).
- [x] Copia de seguridad (app: Exportar/Importar en Ajustes; servidor: `/api/copia`; web: botones en Ajustes). Mismo formato.
- No hecho en la 0.9: **estadísticas unidas con el origen de la escucha** (dependen de la sincronización app ↔ servidor, versión siguiente). La cola «a continuación» no se muestra en Android Auto.
- Descartado por Daniel: nivelar volumen, saltar silencios, velocidad por podcast; capítulos incrustados en MP3 no pedidos.
- Con esto la parte de **reproducción de podcasts** queda completa por ahora.

## Probar la 0.9 (lo primero)
- [ ] Instalar la APK de la Release v0.9.0 (la migración de la base de datos es automática) y ver que el icono ya no se recorta.
- [ ] Reproductor: una sola fila (corazón, anterior, play, siguiente, dormir); sin saltos de 10/30 s; velocidad, ⓘ, subtítulos y cola debajo.
- [ ] Logo arriba a la izquierda en todas las pantallas; en un podcast: logo › carátula; el logo vuelve atrás.
- [ ] Entrar en un podcast y salir: la lista (Podcasts en lista y mosaico, Novedades, Corazones, episodios del podcast) vuelve al mismo punto.
- [ ] ⓘ de un podcast y de un episodio con Podcasting 2.0 (p. ej. de un podcast que use personas, transcripción o apoyo): «Tags 2.0» arriba, enlaces pulsables.
- [ ] Subtítulos en un episodio que los traiga (el botón no sale si no): línea resaltada, tocar una línea salta; se borran al terminarlo o marcarlo escuchado.
- [ ] «Reproducir a continuación» desde Novedades y desde un podcast que no entra en Novedades: sale en la cola del reproductor, se reordena y se vacía.
- [ ] Fecha «Escuchado el …» tras escuchar un episodio entero; no sale (ni se guarda) al marcarlo a mano.
- [ ] Pestaña Corazones en la app (solo icono) y «Quitar el corazón».
- [ ] Copia de seguridad: Exportar en Ajustes y guardarla en Descargas/NAS; luego Importar (idealmente tras borrar un podcast) y ver que vuelve todo.
- [ ] Web (Docker): `bash /opt/actualizar-mementos.sh`; título centrado, arrastre flotante, dormir, ⓘ, subtítulos, cola en «Capítulos y cola», Corazones solo con el icono, copia en Ajustes.
- [ ] **Coche (sigue sin probar, de la 0.8)**: Android Auto: capítulos con anterior/siguiente, carátula y título por capítulo, botones, carpetas con icono y Corazones.

## Versión 0.10 (hecho, 18-dic-2026)
- [x] Volver a la posición de la lista (Podcasts en mosaico y lista); ⓘ del episodio en el reproductor; recuadro CC; notas del episodio en el reproductor.
- [x] Reproductor con más cristal (maqueta C) y animación de descarga dentro del play (app y web).
- [x] Música: Ajustes → Música (app y web) con direcciones local/externa, usuario, contraseña, calidad por red, certificado propio, tiempo de espera, scrobble y «Probar conexión».
- Decidido: la configuración de música se guarda en cada sitio por separado (móvil / servidor), sin sincronizar.
- Queda para otra versión: subir Media3 a 1.11 y Compose a 2026.12 (piden AGP 9.1).

## Versión 0.10.1 (hecho, 18-dic-2026)
- [x] Carátula del reproductor más pequeña según la pantalla; subtítulos dentro del reproductor (antes de las notas y los capítulos, sincronizados); menú inferior a la página principal; menú ⋮ arriba a la derecha con Ajustes; Ajustes por pestañas General / Podcasts / Música; aviso en Música sin servidor. App y web (la web con engranaje en vez de ⋮).

## Versión 0.12 (hecho, 18-dic-2026)
- [x] Editar playlists, añadir a playlist, descargas de música y su gestor, estadísticas e información de canción, Android Auto con pestañas Podcasts | Música, ajuste de carátula del servidor + prueba oculta de subida a Navidrome, aleatorio real en la web. Ver CHANGELOG.
- No comprobado aún: la subida de carátula a Navidrome 0.65 (la ruta `/api/playlist/{id}/image` es una suposición; Daniel debe elegir una playlist para probar), las descargas contra su servidor real y Android Auto en un coche.

## Probar la 0.12 (lo primero)
- [ ] Playlist: Editar → subir/bajar, quitar, renombrar y borrar (una de prueba). ⋮ de una canción → Añadir a una playlist (existente y nueva). App y web.
- [ ] Descargar una canción, un álbum y una playlist (con wifi); Música → icono de descarga: ver el estado, poner el modo avión y reproducir, Reintentar, borrar.
- [ ] ⋮ → Información en una canción: veces, última vez, tiempo y playlists. Ajustes → Música: resumen y las 10 más oídas. Scrobble en Navidrome.
- [ ] Ajustes → Música: «Carátulas de playlist del servidor» (encendido/apagado) en la app y en la web.
- [ ] **Prueba oculta** (Ajustes → Música, tocar 7 veces el título): elegir una playlist de prueba, «Subir carátula de prueba» y **contarme lo que dice** (HTTP …); si es 200, mirar la carátula en Navidrome.
- [ ] Web: botón «Aleatorio» en la cola de música; Información de una canción.
- [ ] Android Auto: la raíz con pestañas Podcasts | Música.
- Formato del checklist en PDF: casillas **en blanco** (cuadro dibujado) y dejar lo marcado por Daniel como está.

## Probar la 0.11 (lo primero)
- [ ] Reproductor con podcast: botones más pequeños y la carátula más grande; subtítulos y notas más compactos (app y web).
- [ ] Música (con el servidor configurado): Álbumes, Artistas y Playlists en mosaico y en lista; entrar en un álbum, artista y playlist; Reproducir y Aleatorio.
- [ ] Búsqueda: una canción, un artista, una playlist y un año (p. ej. 1994).
- [ ] Carátula de playlist con polaroids (y las que no tengan portadas).
- [ ] Cola: ⋮ en una canción y en un álbum: Reproducir ahora / a continuación / al final / entremezclar; ver la cola en el reproductor; Aleatorio (app).
- [ ] Calidad: con wifi y con datos se ajusta a lo elegido; en casa y fuera de casa conecta con la dirección que toca.
- [ ] Certificado propio: si lo usas, que suenen el audio y salgan las carátulas.
- [ ] Web (Docker): `bash /opt/actualizar-mementos.sh`; Música, reproductor y «Mezclar».
- [ ] **Coche (sigue sin probar, de la 0.8 y ahora la carpeta Música)**: Android Auto con anterior/siguiente de capítulo, carátula y título por capítulo, botones, carpetas con icono, Corazones y tarjeta dividida; carpeta Música → Playlists/Álbumes/Artistas → canción sigue con el resto.
- [ ] **De la 0.9 sin marcar**: ⓘ con Tags 2.0; «Reproducir a continuación» y su cola; fecha «Escuchado el…» solo al terminar entero; copia de seguridad (exportar, borrar un podcast, importar); icono sin recorte en One UI.
- Formato del checklist en PDF: casillas **en blanco** (cuadro dibujado) y dejar lo marcado por Daniel como está.

## Música: lo que queda tras la 0.13
- Si la subida de carátulas funciona, valorar subirla automáticamente al crear/editar una playlist.
- Sigue sin probar: Android Auto en coche, y lo de la 0.8/0.9 del checklist.
- Posible: editar etiquetas también desde la app (hoy solo web, porque la app debe funcionar sola).

## Música (pedido por Daniel el 18-dic-2026, sin generar). Todo muy parecido a los podcasts, con el mismo estilo
**Regla nueva: cualquier cambio de estilo va a la vez en app y web** (anotada en CLAUDE.md).

Reparto acordado (cada trozo, una versión):
- **0.11 Biblioteca (hecho)**: vistas por **álbum, artista y playlist**, cada una en **mosaico y en lista** (como los podcasts); **búsqueda** (canción, álbum, playlist, año, artista…); reproductor **el mismo** de los podcasts (mismo diseño y formato); importar las **playlists** del servidor; lista **Cola**: ver, **aleatoria**, poner una la siguiente o **«ahora»**, y al añadir (canción, álbum o playlist completa) elegir **siguiente / al final / entremezclar**; carátula de playlist generada (ver abajo); Android Auto con pestañas Podcasts | Música (hoy: carpeta Música).
- **0.12 Playlists y descargas**: editar playlists (quitar, reordenar, añadir canciones, renombrar, borrar); **descargar** playlist, álbum o canción para escuchar sin conexión; **gestor de descargas de música** como el de podcasts (canciones, discos, playlists).
- **0.13 Estadísticas y letras**: veces reproducida, última vez, playlists a las que pertenece, tiempo escuchando música **por dispositivo**; **letras**: primero las del servidor (OpenSubsonic `getLyricsBySongId`) y, si faltan, **LRCLIB** (gratis, sin registro ni clave; con letra sincronizada), con la línea que suena resaltada.
- **0.14 Tags y metadatos**: editar etiquetas con **selección múltiple** (mismo año, álbum…). Subsonic/Navidrome no escriben etiquetas (Navidrome no toca los archivos): **decisión aplazada** (opciones: el servidor Mementos escribe en los archivos montando la carpeta de música, o los cambios solo viven en Mementos). Búsqueda de metadatos sin registro: **MusicBrainz + Cover Art Archive** (sin clave; piden un User-Agent propio y 1 petición por segundo).

**Carátula de playlist sin imagen** (elegida la **A, «Montón»**, 18-dic-2026; subirla también a Navidrome): mosaico de polaroids con el estilo Mementos, hecho por la app y la web con las portadas de sus discos. Maquetas en el lienzo «Mementos: música, carátulas de playlist y Android Auto». Navidrome genera su propio mosaico de 4 portadas y desde la **0.61** deja subir carátulas de playlist desde su web; **falta comprobar** si se puede subir por la API Subsonic/nativa y qué versión tiene Daniel; si no, solo se verá en Mementos.

**Android Auto: Podcasts o Música**: pestañas en la raíz, etiqueta «PODCAST» / «MÚSICA» en el reproductor y línea «álbum · artista» (música) frente a «Capítulo n/N · podcast»; el logo de arriba a la izquierda lo pone el coche. Maqueta en el mismo lienzo (pendiente de visto bueno).

## Siguiente versión: sincronizar app ↔ servidor (decidido)
- [ ] En la app: Ajustes → servidor (dirección, usuario, contraseña). Sin servidor, todo sigue igual.
- [ ] **Primera sincronización: manda la app** (decisión de Daniel, 18-dic-2026): lo que tenga la app sustituye al servidor la primera vez; después gana el cambio más reciente.
- [ ] Sincronizar suscripciones, listas, posición y escuchados (gana el cambio más reciente).
- [ ] En el servidor: API de sincronización y token para la app.
- [ ] Datos por usuario en el servidor (suscripciones, listas, posiciones, Novedades), para que cada usuario tenga lo suyo.

## Fases grandes
1. ~~Servidor + web~~ (0.3, hecho) · sincronización con la app (siguiente).
2. **Música**: biblioteca Subsonic/OpenSubsonic en la app y en la web.
3. **Diario de escuchas**: historial, puntuaciones, y quizá series/películas.
4. **Windows**: la web empaquetada (o PWA instalable).

## Versión 0.13 (hecho, 19-dic-2026)
- [x] Letras (app y web), editar etiquetas en los archivos con deshacer (web), MusicBrainz, carátulas de playlist arregladas + subida a Navidrome, «zzz» del temporizador. Ver CHANGELOG.
- No comprobado aún: subida de carátula a Navidrome 0.65, escritura de etiquetas en tu biblioteca real, LRCLIB/MusicBrainz en vivo.

## Probar la 0.13 (lo primero)
- [ ] Carátulas de playlist: en la app ya no salen en blanco las polaroids. En una playlist, «Carátula al servidor» (y Ajustes → Música → «Subir todas»): **contarme lo que dice (HTTP …)** y mirar en Navidrome.
- [ ] Letra: reproducir una canción con letra, botón CC → Letra sincronizada (línea resaltada, tocar salta). Probar una sin letra. App y web.
- [ ] Web (Docker): en `/opt/mementos/.env` poner `MEMENTOS_MUSICA=` (tu carpeta de música, con escritura; `MEMENTOS_USUARIO=0:0` si no deja), `bash /opt/actualizar-mementos.sh`. Ajustes → Música → «Etiquetas en los archivos» debe decir «Disponible».
- [ ] Probar con un álbum **de prueba**: Seleccionar canciones → Editar etiquetas (varias), guardar; ver el cambio en Navidrome tras el escaneo; Ajustes → Deshacer.
- [ ] «Buscar datos en MusicBrainz» en ese álbum: resultados con portada, elegir uno, ver que empareja títulos y pistas.
- [ ] Icono de zzz en el temporizador (app y web).
- Pendiente de la 0.12 (no marcado): ver su lista arriba; y lo de la 0.11 y 0.9.
- Formato del checklist en PDF: casillas **en blanco** (cuadro dibujado) y dejar lo marcado por Daniel como está.

## Versión 0.14 (hecho, 19-dic-2026)
- [x] Todo lo pedido el 19-dic: cola con asa y pestaña Cola, borrar playlist en ⋮, Ajustes por sección, carátulas varias al servidor, icono y caché de letras, letra grande y a pantalla completa, carátula → disco, versión y changelog en ⋮, más glass 3D, fuera etiquetas/carpeta de música, arreglo de importar copia, «Seguir escuchando» con X y ✓ (solo web). Ver CHANGELOG.
- Sobre «el asa de la lista de reproducción no funciona»: se ha rehecho el asa de la cola y de las playlists; el asa de Novedades no se ha tocado. Si falla otra lista, decir cuál.
- No comprobado aún: subida de carátula a Navidrome 0.65 (ruta sin confirmar), LRCLIB en vivo, el aspecto del cristal 3D en el móvil real.

## Probar la 0.14 (lo primero)
- [ ] Web: importar una copia (con listas) en Ajustes → Podcasts → «Importar copia».
- [ ] Reproductor y cola (podcast y música, modo claro y oscuro): cristal 3D, asa para arrastrar, X para quitar.
- [ ] Música → pestaña **Cola**: reordenar con el asa, quitar, aleatorio.
- [ ] Playlist: ⋮ → «Borrar playlist»; en lista, reordenar con el asa; «Carátula al servidor» y selección múltiple de playlists (**contarme el «HTTP …» que sale**).
- [ ] Pulsar la carátula de una canción (reproductor y listas) → abre el disco.
- [ ] Icono de letra en la lista de canciones; letra más grande y pantalla completa.
- [ ] Ajustes desde Música / Podcasts / otra sección abre su pestaña. ⋮ con versión y enlace a los cambios.
- [ ] Web: «Seguir escuchando» → X (sigue pendiente en su podcast) y ✓ (queda escuchado).
- [ ] Web (Docker): `bash /opt/actualizar-mementos.sh`; ya no hace falta `MEMENTOS_MUSICA`.
- [ ] Pendientes anteriores sin marcar: lista de la 0.12, 0.11 y 0.9 (Android Auto en coche, descargas, Tags 2.0, copia de seguridad…).
- Formato del checklist en PDF: casillas **en blanco** (cuadro dibujado) y dejar lo marcado por Daniel como está.

## Versión 0.15 (hecho, 19-dic-2026)
- [x] «En cola» por sección (Podcasts y Música, cada una la suya), lupa de búsqueda sin año, versión y «Cambios» en el ⋮ de todas las secciones con ventana propia, fuera la subida de carátulas de Ajustes, carátula subida transparente, web móvil (reproductor y Novedades), 4 widgets de Android y minirreproductor web (PiP). Ver CHANGELOG.
- Contacto de la landing: `mementos@dagarin.com` es el correcto.
- Comprobado por Daniel (19-dic): todo lo de la 0.15 está bien, incluidos los widgets (los botones de «Ahora suena» con la tecla multimedia funcionan, así que sirven para Novedades) y la carátula **transparente** en Navidrome 0.65 (la subida funciona). Solo queda por probar Android Auto en el coche.

## Probar la 0.15 (solo queda esto)
- [ ] Android Auto (apartado aparte): raíz Podcasts | Música, capítulos, carátulas, botones de salto, corazón y siguiente, Corazones y carpeta Música.

## Aparcado (no hacer hasta que Daniel lo pida)
- Minirreproductor web como **ventana propia que tenga el audio** (popup), para poder cerrar la página principal sin cortar la música. De momento vale instalar la web como aplicación (Chrome/Edge → icono de instalar). El PiP actual necesita la pestaña abierta.

## Versión 0.16 (hecho, 19-dic-2026)
- [x] Valoración de 1 a 10 estrellas **enteras** (sin medias), en reproductor y ficha, visible en listas; media del podcast; Navidrome (10→5). Música ♥ (8+) y «En cola» como icono, Libros, deslizar entre secciones, música recordada al cerrar, minirreproductor web adaptable, ⋮ con versión primero, widgets nuevos. Ver CHANGELOG.
- Podcast «Están locos estos romanos» (episodio «Exceso en la cadena de subcontratación») que no suena en la web (en la app sí): **aparcado por Daniel**; si vuelve a pasar con otro episodio, se retoma.

## Probar la 0.16 (lo que sigue sin marcar)
- [ ] Notas: poner estrellas en un episodio y en una canción (reproductor y ficha ⓘ); ver el chip en las listas y la media en el podcast. En Navidrome, la canción debe quedar con la nota convertida (7 → 4 estrellas).
- [ ] Música: pestaña ♥ (8 o más) y «En cola» con icono; la lupa sigue al final.
- [ ] Música recordada: poner una canción, cerrar la app (y la web) y volver a abrir: queda lista en pausa, en la misma canción y punto, con su cola.
- [ ] Deslizar a izquierda/derecha entre Podcasts, Música, Series, Películas y Libros; comprobar que no molesta en listas horizontales ni al arrastrar con asa.
- [ ] Menú ⋮: «Mementos 0.16.0» arriba y «Cambios de la versión» debajo, más pequeño. Libros en el menú inferior (app y web).
- [ ] Widgets (quitar los viejos y añadir): Seguir escuchando 2×1 (play/pausa sobre la carátula), Novedades (tocar = play/pausa, barra bajo el que suena), Música y Podcasts (abren esa sección).
- [ ] Web: minirreproductor flotante adaptable (agrandar y reducir) con la cola.
- Formato del checklist en PDF: casillas **en blanco**, **Android Auto en un apartado independiente**, y dejar lo marcado por Daniel como está.

## Versión 0.17 (hecho, 19-dic-2026)
- [x] Series y Películas con TMDB (búsqueda, diario, nota 1–10 entera, comentario, capítulos, a mano), clave de TMDB en Ajustes, pestañas a elegir, widget Música y Podcasts quitado. Ver CHANGELOG.

## Probar la 0.17 (lo primero)
- [ ] Ajustes → General → Series y películas (TMDB): seguir los pasos, pegar la clave y guardar (app y web).
- [ ] Series: buscar una serie, añadirla, ver sinopsis y carátula; marcar capítulos (pasa a «Viendo»; con todos, a «Visto»); poner nota y comentario.
- [ ] Películas: buscar, añadir, marcar visto, nota y comentario. «Añadir a mano» con un título que no esté en TMDB.
- [ ] Copia de seguridad: exportar e importar y comprobar que el diario vuelve (sin duplicados).
- [ ] Ajustes → General → Pestañas: quitar Libros y Series; comprobar menú inferior y deslizar. Quitar todas: pantalla vacía con botón a Ajustes. Quitar Podcasts: se abre la primera que quede.
- [ ] Widgets: ya no existe «Música y Podcasts»; Seguir escuchando y Novedades siguen.
- [ ] Android Auto (apartado aparte): raíz Podcasts | Música, capítulos, carátulas, botones de salto, corazón y siguiente, Corazones y carpeta Música.

## Versión 0.18 (hecho, 19-dic-2026)
- [x] Corazón en Series y Películas (pestaña ♥, marca en mosaico y lista), Trakt por la API (código de dispositivo: notas 1–10, fecha de visionado, estado y pendientes; lo nuevo se manda a Trakt), flujo de «Visto» con fecha (estreno / hoy / otra; por capítulo en las series), nota y comentario solo en Visto, estados en vertical, mosaico y lista, calendario por sección, arreglos web (engranaje de Ajustes, aro de enfoque). Ver CHANGELOG.
- **Libros: también llevará corazón** (Daniel, 19-dic). La sección aún no está empezada; al diseñarla, mismo `liked` y pestaña de corazones que en Series y Películas.
- Trakt: Daniel debe crear su aplicación en trakt.tv/oauth/applications/new (redirect `urn:ietf:wg:oauth:2.0:oob`) y pegar solo el Client ID (sin secreto, PKCE, 0.18.1). Para títulos y carátulas en español al traer necesita la clave de TMDB. Las series de Trakt sin id de TMDB no se pueden traer (se cuentan aparte). Los especiales (temporada 0) no se traen.

- **Recordar (Daniel, 19-dic):** todas estas fechas (visto, capítulos, escucha) se usarán luego para el **diario de Mementos**: línea de tiempo unida de podcasts, música, series y películas.

## Probar la 0.18 (lo primero)
- [ ] Series/Películas: ♥ en la ficha y pestaña ♥ en el filtro; el corazón sale en mosaico y en lista (app y web).
- [ ] Película: pasar a Visto → pregunta fecha (estreno / hoy / otra); solo entonces salen nota y comentario; «cambiar» la fecha.
- [ ] Serie: marcar un capítulo pregunta fecha; «Marcar la temporada entera» pregunta una vez (o estreno de cada uno); al completar la serie pasa a Visto con la fecha del último.
- [ ] Botones Pendiente / Viendo / Visto en vertical.
- [ ] Icono de mosaico/lista (se recuerda) y calendario: cambiar de mes, días marcados, tocar un día y abrir la ficha (Series y Películas por separado).
- [ ] Trakt: crear la aplicación, pegar el Client ID (sin secreto) en Ajustes → General, «Conectar con Trakt» (código), «Traer de Trakt ahora» (app y web, **contarme cuántos nuevos y cuántos sin id de TMDB**); comprobar notas y fechas traídas.
- [ ] Marcar algo como visto o puntuarlo aquí y ver que aparece en Trakt; quitar una nota (se quita en Trakt).
- [ ] Copia de seguridad: exportar e importar (corazón, estreno y fechas de capítulos se conservan).
- [ ] Web (Docker): `bash /opt/actualizar-mementos.sh` (migración 16 automática); la APK migra a la base v10.
- [ ] Pendientes de 0.16 y 0.17 sin marcar: ver el PDF.
- [ ] Android Auto (apartado aparte): raíz Podcasts | Música, capítulos, carátulas, botones de salto, corazón y siguiente, Corazones y carpeta Música.
- Formato del checklist en PDF: casillas **en blanco**, **Android Auto en un apartado independiente**, y dejar lo marcado por Daniel como está.

## Pedido el 19-dic (23:13), sin generar: series «dejadas» (app y web)
- [ ] **Poder marcar una serie como «dejada de ver»** (Daniel: series que no va a terminar porque no le gustan). Es un estado nuevo, distinto de Viendo y de Visto: **no cuenta como vista** (sus capítulos no se marcan como vistos ni salen en el calendario) y **tampoco queda pendiente** (no sale en Pendiente ni en Viendo). Se conservan los capítulos que ya había visto, con sus fechas.
- Propuesta: nuevo estado `dejada` (servidor `ESTADOS`, Room, copia de seguridad, app y web), cuarto botón vertical en la ficha y **pestaña nueva «Dejadas»** en el filtro de Series **y también en Películas** (decidido por Daniel, 19-dic).
- **Trakt (decidido por Daniel, 19-dic):** lo único que no quiere es que **Trakt la deje como pendiente/en curso**. En Mementos la dejada guarda como fecha la del último capítulo (o lo último) que vio (`visto_en`) y la sincronización no le cambia el estado. Para Trakt: **ocultarla del progreso** (Trakt tiene «ocultar de progreso», endpoint `/users/hidden/progress_watched`; **comprobar en la documentación actual al hacerlo**), sin marcar como vistos los capítulos que no vio. Si eso no sirviera, queda a decidir con Daniel (p. ej. marcar como vistos los que faltan con la fecha del último).

## Pedido el 19-dic (23:22), sin generar: ficha y botón de sincronizar (app y web)
- [ ] **Ficha de Series/Películas más grande**: menos margen en los laterales y algo más alta/ancha (hoy deja mucho hueco a los lados en el móvil).
- [ ] **Botón «Sincronizar con Trakt» arriba, junto al calendario** (en la barra de Series y de Películas; hoy solo está en Ajustes). Icono de sincronizar; que enseñe que está trabajando y el resultado (si Trakt no está conectado, llevar a Ajustes → Trakt).
- [ ] **Fallo visto en la captura de la ficha (app)**: «Terminada el 29 mar 2024» sale muy separada de los botones (hueco grande) y el enlace «cambiar» no se ve. Colocar la fecha justo debajo de los botones y con «cambiar» visible.
- [ ] **Web, Series/Películas en mosaico: efecto al pasar el ratón** (Daniel, 19-dic, captura de «Pluribus»): hoy sale un **óvalo** enorme y feo detrás del título y debajo de la carátula (el hover del cristal con radio muy grande). Cambiarlo por otro efecto sobre la **carátula** (p. ej. elevarla un poco con sombra y aro del color de acento) o sobre **la ficha entera** con esquinas normales. Revisar también el mosaico de Podcasts y Música por si tiene el mismo fallo. Solo web (la app no tiene hover).
- [ ] Ejemplos de series que **siguen en «Viendo»** tras sincronizar y que hay que revisar con la línea de diagnóstico: «Los años nuevos», «Yakarta» y «Pluribus» (a ver si en Trakt les falta algún capítulo por marcar, o no tienen id de TMDB).


## Pedido el 19-dic (23:40), sin generar: lista de Series con más información a la derecha (app y web)
- [ ] **Vista de lista de Series (y Películas, con lo que aplique)**: aprovechar la parte derecha de cada fila con: **temporadas** (n.º), **capítulos vistos/total**, **última fecha vista** si existe, **valoración** (estrellas o n/10), **corazón** si lo tiene y, si la serie está en emisión, **fecha de la próxima temporada o capítulo** (de TMDB: `next_episode_to_air` / temporada futura). Películas: año, fecha vista, nota y corazón.
- [ ] **La valoración debe traerse de Trakt**: Daniel ve que no llega (p. ej. «Los años nuevos» tiene 4 estrellas en Trakt y en Mementos sale sin nota). Es el mismo síntoma que «sigue en Viendo con 0/10»: esa serie no se está cruzando con Trakt. Resolver junto al diagnóstico de la 0.18.5 (Ajustes → Trakt → «Comprobar una serie»): id de TMDB distinto o ausente, o la nota no se rellena aunque el id coincida. Recordar que las notas de Trakt (1–10) deben rellenar el hueco si aquí no hay nota.
- Dudas a preguntar a Daniel al hacerlo: qué columnas caben en el móvil (si apretado, dejar solo capítulos, nota y corazón y el resto en la ficha).
- [ ] **«Los años nuevos» (tmdb 238106)**: en Mementos viendo, 0/10, nota 8 (la nota sí llegó de Trakt); el diagnóstico 0.18.5 no la encontró en Trakt por título (Trakt guarda título original/inglés). Diagnóstico ya cruzado también por id de TMDB (sin versionar aún); falta ver qué dice Trakt de sus capítulos.
