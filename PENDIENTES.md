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

## Versión 0.9 (pedido 18-dic-2026, sin generar)
- [ ] Web, mosaico de Podcasts: el título del podcast **centrado** bajo la carátula.
- [ ] Web, Novedades: al arrastrar un episodio la animación es tosca. Que sea como en la APK: el episodio que mueves **flota** sobre los demás (sombra, ligeramente levantado) hasta que lo sueltas en su sitio, y los demás se apartan con suavidad.
- [ ] **Icono de la app en el móvil** (captura de Daniel, One UI): el dibujo sale demasiado grande y se recorta, no se ve el borde de la polaroid. Causa: en la 0.8 el primer plano del icono adaptable quedó a escala 0.9 (era 0.68 hasta la 0.7); `ic_fg_*.xml` y `tools/gen_icons.py` no coinciden. Volver a la escala 0.68 (zona segura) en los 5 iconos, regenerar con el script y comparar con el original (`web/public/iconos/2.svg`: polaroid completa con su margen sobre ámbar).
- [ ] App, reproductor: botón de **temporizador para dormir solo con el icono** (sin texto); el de **me gusta** igual. Botón de play un poco más pequeño; barra de tiempo menos alta; temporizador y corazón **en la misma fila** que anterior / play / siguiente. **Quitar** los botones de adelantar 30 s y retroceder 10 s (el desplazamiento se hace con la barra). (Solo en la app, confirmado por Daniel: en la web se quedan, hay espacio de sobra.)
- [ ] App, cabecera: el **logo de Mementos siempre arriba a la izquierda**. Los iconos de cada sección van en sus botones, no en la cabecera.
- [ ] App, dentro de un podcast: arriba siempre el icono de Mementos, a su derecha una flecha («>») y la carátula del podcast.
- [ ] Web, «Temporizador para dormir»: quitar el borde general raro de la ventana y dar efecto cristal a los botones de tiempo (como los demás botones de cristal).
- [ ] Web: la sección **Corazones** solo con el icono del corazón, sin texto. **Añadir Corazones también a la app** (lista de episodios con corazón, con cola como en la web).
- [ ] Estadísticas: con web y app, lo escuchado en un dispositivo y en otro se verá **todo junto** (sincronizado con el servidor, depende de la sincronización app ↔ servidor). Guardar aparte el origen (dispositivo/app/web) de cada escucha para poder sacar estadísticas de dónde se escucha más, sin mezclarlo en la vista normal.
- Preguntas de Daniel (18-dic): ¿Spotify como fuente de búsqueda? ¿compatibilidad con Podcasting 2.0? ¿qué falta? Respondidas en el chat. Ideas que él propone: **comentarios/notas del episodio con sus enlaces** y **subtítulos (transcripciones)**.
- [ ] **App: volver a la misma posición** (18-dic-2026): al entrar en un podcast y salir, la lista/rejilla de Podcasts (y Novedades, Listas, Corazones) debe volver **exactamente al punto donde estaba**, no saltar a otro sitio. Guardar la posición del scroll (y la vista lista/mosaico) al salir y restaurarla al volver; también tras girar la pantalla o recomponer. En la web ya existe «Volver» a la misma altura (0.6): comprobar que sigue igual.
- [ ] **Etiquetas Podcasting 2.0 + botón Info (ⓘ)** (pedido 18-dic-2026): leer **todas** las etiquetas del espacio de nombres `podcast:` (de canal y de episodio) y guardarlas (transcript, chapters, soundbite, person, location, season, episode, trailer, license, alternateEnclosure, guid, value, medium, images, funding, locked, liveItem, txt, updateFrequency, podroll, socialInteract, publisher, y las que vayan saliendo; las desconocidas se guardan en bruto). Botón **ⓘ** (la i en un círculo) en el episodio y en el podcast que abre una ventana con arriba la sección **«Tags 2.0»** y debajo todo lo de interés: notas del episodio con **enlaces pulsables**, personas (presentadores, invitados con su rol y foto), temporada y número, ubicación, licencia, enlaces de apoyo, soundbites, tráiler, medio, bloqueado, etc. Solo se muestra lo que el feed trae. App y web.
- [ ] **Notas de cada capítulo** con sus enlaces (si el feed las trae en el JSON de capítulos: `url`, `img`, etc.) dentro de la misma ventana o en la lista de capítulos.
- [ ] **Subtítulos / transcripciones** (`podcast:transcript`: SRT, VTT, JSON, HTML o texto): el botón **solo aparece si el episodio tiene transcripción** (si no, ni se muestra). Al abrirlo se descarga y se guarda; se muestra el texto y tocar una línea salta a ese punto del audio, resaltando la línea que suena. **Se borra la transcripción al terminar de escuchar el episodio o si lo marcas como escuchado sin haberlo terminado** (decisión de Daniel, 18-dic-2026); también si borras el episodio. App y web (en la web, el servidor la guarda y la limpia igual).
- [ ] **Botón «Descargar» manual** en cada episodio (app) para dejarlo guardado para luego, sin esperar a Novedades. Las descargas manuales se respetan: no se borran solas (ya es la regla de la 0.6). Poder quitar la descarga a mano.
- [ ] **Fecha en que escuchaste** cada episodio: se guarda al escucharlo (al llegar al final o al dejarlo escuchado por reproducción), **no** cuando se pulsa el botón «Marcar como escuchado». Sirve para estadísticas y, en las listas con «mostrar escuchados», cada episodio escuchado enseña **esa fecha** («Escuchado el 18 dic»). App y web; en la base de datos (Room y servidor) y en las estadísticas.
- [ ] **Cola «Reproducir a continuación»** (18-dic-2026, aprobada): añadir un episodio suelto a la cola desde cualquier lista (también de podcasts que no entran en Novedades). Va por delante de la cola automática de Novedades/Corazones; se puede ver, reordenar y vaciar. App, web y Android Auto (si el coche deja mostrar la cola).
- [ ] **Marcar como no escuchado** (aprobada): en cada episodio, para recuperar uno marcado por error (vuelve a la posición 0 y no cuenta en estadísticas). Comprobar si la app ya lo tiene; la web sí.
- Descartado por Daniel (18-dic-2026): nivelar el volumen.
- Descartado por Daniel (18-dic-2026): saltar silencios y velocidad por podcast. Capítulos incrustados en el MP3: no pedidos por ahora.
- Con esto la parte de **reproducción de podcasts** queda completa por ahora; lo siguiente es sincronizar con el servidor (opcional).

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
