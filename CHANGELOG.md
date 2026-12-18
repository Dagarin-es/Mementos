# Cambios

## 0.8.0 — 18 dic 2026
- **Novedades como cola**: al acabar un episodio que empezaste desde Novedades sigue el siguiente de esa lista, en el orden que estés viendo (nuevo, antiguo, alfabético, «Mi orden»; y solo los de la lista elegida). App, web y Android Auto (en el coche, desde la carpeta Novedades).
- **Android Auto**: anterior/siguiente saltan de capítulo (volante, pantalla y notificación); la carátula y el título cambian con el capítulo; botones de atrás 10 s, adelante 30 s, corazón y episodio siguiente; la línea bajo el título dice «Capítulo 3/12 · podcast» (también en la tarjeta y el panel pequeños).
- **Android Auto, carpetas con carátula**: Novedades, Corazones y las listas tienen su propio icono.
- **Corazones**: marca los episodios que te gustan (reproductor de la app, de la web y de Android Auto). Carpeta **Corazones** en Android Auto y pestaña **Corazones** en la web; lo que empieces desde ahí sigue con el resto.
- **Web**: el reproductor muestra «Capítulo 3/12» y tiene botón de corazón. Las carátulas ya no se ven con el borde y el reflejo mal (las oscuras quedaban lavadas y las claras sin marco).
- **Web, margen de las carátulas**: en el mosaico de Podcasts, si un título ocupaba dos líneas, el marco de cristal de las demás carátulas de esa fila se estiraba y dejaba un margen de sobra abajo. Ya no se estira.
- Dependencias: WorkManager 2.10.5. Media3 1.5.1, Compose BOM 2024.12.01, Room 2.6.1 y Coil 2.7.0 ya son lo último de su serie.
- Servidor: nueva columna `liked` en los episodios (migración automática) y rutas `/api/corazones` y `/api/episodios/:id/corazon`.

## 0.7.0 — 18 dic 2026
- **Novedades reordenable**: un asa (los puntitos) en cada episodio para arrastrarlo arriba o abajo. El orden queda guardado como «Mi orden».
- **Ordenar** desde la cabecera (app y web): más nuevo, más antiguo, alfabético, alfabético inverso, más largo, más corto y, en Novedades, «Mi orden». En Podcasts: último episodio y nombre.
- **Buscar podcasts por título** desde el botón +: se busca en Apple Podcasts y fyyd (sin claves) y tocar un resultado lo añade. La app busca por su cuenta; la web, a través del servidor. Pegar la dirección del feed sigue funcionando igual.
- **Temporizador para dormir** (app y web): de 15 en 15 minutos o un tiempo propio; baja el volumen al final, pausa y apaga el reproductor.
- App, modo oscuro: los títulos que salían en negro sobre el fondo oscuro ahora se ven (era el color de texto por defecto fuera de las tarjetas).
- App: el título de la sección va arriba, en la línea de los botones, con el icono a la izquierda y el texto centrado.
- App: el botón «+ Lista» tiene la misma altura y alineación que las demás fichas.

## 0.6.0 — 17 dic 2026
- **Podcasts en lista o en mosaico** (botón arriba): la lista muestra carátula, nombre, descripción, episodios, sin escuchar,
  fecha del último y botones para marcar todo como escuchado y para quitar el podcast.
- El número de la carátula ahora es el de **episodios sin escuchar** (antes solo contaba los de Novedades).
- **Episodios en mosaico** dentro de cada podcast, además de la lista (botón arriba a la derecha).
- **Más cristal en las carátulas**: marco de cristal, reflejo y canto claro en el mosaico y en la ficha.
- Web: botón **Volver** en la ficha del podcast, que lleva a donde estabas (y a la misma altura de la página).
- **Estadísticas de escucha** (Ajustes): tiempo escuchado hoy, en 7 días y en total, y episodios escuchados enteros.
  Lo que marcas como escuchado con el botón no cuenta. Empiezan a contar desde esta versión.
- App: **espacio de lo descargado sin escuchar** (Ajustes), por podcast, con botón para borrarlo.
- App, descargas: las que se bajaron solas se borran también si el episodio sale de Novedades sin escucharlo, y las que
  esperaban al wifi se cancelan si lo escuchas o lo quitas antes. Las descargas hechas a mano se respetan.
- Script de actualizar: coge el zip de **/opt** y lo borra de ahí al terminar bien (guarda copia en /opt/mementos/versiones).

## 0.5.0 — 17 dic 2026
- **Diálogos propios** con el estilo de la app en lugar de los del navegador o de Android (marcar todo, quitar podcast, borrar lista, vaciar Novedades…).
- **Ficha del podcast** nueva (web y app): carátula con efecto cristal sobre su color, botonera de cristal como en Agendario
  e interruptores «Ocultar escuchados» y «En Novedades». La app gana «Ocultar escuchados».
- **Capítulos en la lista**: pulsa «capítulos» en un episodio para verlos con su imagen y empezar desde cualquiera.
- Web: la **versión** abajo a la derecha.
- Arregladas las tildes rotas en algunas descripciones («d&iacute;a» → «día»).
- **APK con firma fija**: se acabó el «no se puede actualizar» (la primera vez hay que desinstalar la anterior).

## 0.4.0 — 17 dic 2026
**Novedades** (app y web): una lista automática con los episodios nuevos que van llegando de los podcasts que sigues
(lo que ya había al suscribirte no cuenta). Salen al escucharlos, al marcarlos como escuchados o al quitarlos; se puede vaciar.
- En cada podcast: **«Marcar todo como escuchado»** y el interruptor **«Añadir a Novedades»**.
- **Contadores** de lo nuevo en todas partes: Novedades, «Todos», cada lista, cada podcast y el menú inferior.
- **App y Android Auto**: las Novedades se descargan solas (por defecto solo con wifi) y la descarga se borra al terminar de escucharlas.
  En Android Auto, carpeta «Novedades» la primera y contadores en listas y podcasts; al conectar busca episodios nuevos.
  Se busca lo nuevo cada 2 horas. Todo se puede cambiar en Ajustes → Novedades y descargas.
- **Menú inferior** por secciones: Podcasts, y Música, Series y Películas (próximamente).
- **Estilo de Agendario**: cristal en los controles, tarjetas opacas, modo oscuro (sistema, claro u oscuro, en Ajustes).
- **El color de los botones de reproducir es el del icono elegido**, y cambia al elegir otro. La web también deja elegir los 5 iconos.
- Servidor: los datos (podcasts, listas, posiciones) son comunes a todos los usuarios; separarlos por usuario llega con la sincronización.

## 0.3.0 — 17 dic 2026
**Nuevo: Mementos web** (servidor propio en Docker, para escuchar en el ordenador).
- Pega feeds o importa tu OPML; exporta a OPML (todo o una lista).
- Episodios con su propia carátula; capítulos con imagen: la portada cambia con el capítulo y puedes saltar a cualquiera.
- Reproductor en el navegador: ±10/30 s, velocidad, posición guardada, siguiente episodio (el más nuevo), teclas multimedia y atajos de teclado.
- «Seguir escuchando», listas de podcasts (crear, renombrar, borrar, elegir podcasts), marcar escuchado.
- Usuario y contraseña. Busca episodios nuevos cada hora.
- Se instala y actualiza con `bash /opt/actualizar-mementos.sh` (copia la base de datos antes y vuelve a la versión anterior si algo falla).
- Aún no sincroniza con la app del móvil (llega en la próxima versión); mientras, pasa los podcasts por OPML.

App de Android: sin cambios (solo el número de versión).

## 0.2.0 — 17 dic 2026
- Importar y exportar OPML. Listas de podcasts (también en Android Auto, como carpetas).

## 0.1.0
- Borrador inicial: feeds, carátula por episodio, capítulos con imagen, descargas, Android Auto, cinco iconos.
