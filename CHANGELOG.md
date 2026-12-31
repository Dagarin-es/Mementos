# Cambios

## 1.0.7 (31-dic-2026)

- Ya se puede descargar a mano un episodio escuchado, y se queda guardado.
- Al borrar una descarga o cancelarla, la app no vuelve a bajarla sola.
- Borrar la descarga de lo que está sonando ya no corta la reproducción: sigue por internet.
- Al terminar una descarga pedida a mano queda el aviso «Episodio descargado».
- Ajustes → Podcasts: el espacio descargado separa lo escuchado de lo que no.

## 1.0.6 (31-dic-2026)

- El aviso de descarga sale al momento, también en descargas cortas.
- Una descarga que se quedaba «descargando» sin avanzar vuelve a ofrecer el botón al abrir la app.
- Diagnóstico nuevo: «Descargas», con lo que se pide, empieza o falla.
- Música del móvil: con carpetas muy grandes la app ya no se queda clavada mientras ordena.
- «Quitar la carpeta» funciona también mientras está ordenando, y sus canciones salen de la cola.
- La lupa general encuentra playlists por su nombre (app y web).
- La palabra «Mementos» del menú inferior ya no se corta en pantallas estrechas.

## 1.0.5 (30-dic-2026)

- Android Auto: las carátulas vuelven a leerse como antes, con la dirección de cada imagen: pódcast, playlists, álbumes, artistas, colas y reproductor. Sin guardarlas ni retocarlas.
- Se borran del móvil las carátulas que se habían guardado para el coche.
- Servidor y web: corrección de seguridad en una dependencia (minimatch).

## 1.0.4 (29-dic-2026)

- Android Auto: las carátulas se ven en listas y mosaicos.
- Android Auto: una sola carátula, entera, igual en listas, cola y reproductor. Desaparece la opción «Adaptada / Completa».
- Android Auto: la carátula de la siguiente canción se prepara antes, para que no se redibuje al cambiar.
- Carátulas guardadas en el móvil una sola vez, con un límite de unos 100 MB; se borran las que hace más que no se usan.
- Android Auto: playlists, álbumes y artistas salen al momento con lo guardado y se actualizan por detrás.
- Diagnóstico: cuánto tarda en sonar lo que se toca en el coche y en salir cada lista.

## 1.0.3 (29-dic-2026)

- Android Auto: tocar un pódcast con música sonando (o al revés) suena al momento.
- Android Auto: carátulas de la cola preparadas de antemano, y la opción «Completa» ya las enseña.
- Carátulas: las canciones que cambiaron de sitio en Navidrome vuelven a tener la suya, y suenan.
- Una canción del servidor que no abre se busca de nuevo o se reintenta; el fallo queda en Diagnóstico.
- Mementos se presenta a Android como aplicación de música, y la música ya no se anuncia como voz.
- Aviso de TMDB: texto a la izquierda y logo a la derecha.

## 1.0.2 (28-dic-2026)

- En el diario, tocar una canción o un episodio lo pone a sonar y abre el reproductor; una serie, película o libro abre su ficha.
- Más carátulas de lo escuchado en Spotify. Las que faltan se van completando solas.
- Vídeo para compartir: las tarjetas de canciones ya no cortan los títulos ni se salen.
- En la web del móvil, la carátula ya no tapa el botón de cerrar el reproductor.

## 1.0.1 (28-dic-2026)

- El diario ya no se queda cargando en la app con un historial grande.
- Más carátulas en la web, también de lo escuchado en Navidrome.
- Logo de TMDB junto a su aviso.

## 1.0.0 — 2026-12-28

### Android Auto
- Elegir un **pódcast con música puesta** (o al revés) suena al momento; lo anterior guarda su punto. El botón de cambiar de cola funciona también sonando.
- **Órdenes de voz**: «pon Mementos», «pon el pódcast…», «pon música de…», y búsqueda desde el coche.
- Nueva sección **Ajustes → General → Varios → Android Auto**: carátula adaptada o completa (con muestra), qué cola se prepara al arrancar, segundos de los saltos y álbumes en mosaico o lista.
- Las carátulas de las colas cargan mucho antes.

### Cola
- **Todo lo que entra en Novedades va a la cola** de pódcast, también con la app cerrada y en la web. Lo que quitas no vuelve.

### Widgets
- Dos widgets: **Cola pódcast** y **Cola música**, con el icono de Mementos arriba (abre la cola), letra más grande y el botón de play/pausa al día.

### Otras mejoras
- Tocar la carátula de un episodio lleva a su **pódcast**.
- Las escuchas de **Spotify** reconocen las canciones de tu biblioteca por artista y título: muchas más carátulas.
- En «Tu estantería» los títulos largos caben en dos líneas.
- Botón **Copiar** en Diagnóstico.
- La web ya no enseña restos de etiquetas al final de algunas notas.
- El vídeo de Mementos termina con «dagalab.es/mementos».
- Atribución de TMDB y enlace a la política de privacidad.
- Widgets: la cola de pódcast y la de música vuelven a ser distintas.
- Spotify: aparecen muchas más carátulas en el diario, y sus canciones van marcadas.
- Vídeo: una canción escuchada en Spotify se busca en tu música.
- El diario enseña la animación mientras carga.


## 0.39.0 — 2026-12-26

### Android 16
- La app pasa a **Android 16 (API 36)**, lo que Google Play exige para publicarla. Reproductor **Media3 1.10.2** y otras librerías al día.

### Notas de episodios (app y web)
- Ya no salen **etiquetas HTML** sueltas (`<span style=…>` con letras raras) en las notas, tampoco en las ya guardadas. Las palabras muy largas no se salen de ancho.

### Mementos (app y web)
- Las **chinchetas** se clavan inclinadas, cabeza y aguja en el mismo eje, cada una hacia un lado.
- La **nota del día** cabe en dos líneas sin barra: hasta 70 letras y un salto de línea. Las notas antiguas más largas se ven enteras.

### Carátulas de playlist (app, web y Navidrome)
- Las polaroids llevan **canción y artista** escritos a mano (en las miniaturas, sin texto).
- Si una portada falla a la primera, se **vuelve a pedir** sola; ya no quedan huecos hasta refrescar.

## 0.38.0 — 2026-12-26

### Series y Películas (app y web)
- El botón **Sincronizar** lo hace todo de una vez: trae de **Jellyfin** y de **Trakt** y sube a Trakt lo que falte (vistos, notas, pendientes y dejadas), sin borrar nada. En la app, además, sincroniza con la web antes y después.

### Mementos (app y web)
- Mientras se preparan los resúmenes, abajo, el muñeco **saca cosas del baúl y las clava en el corcho**, sin tapar la pantalla.
- La **Agenda** enseña siempre todo: los tipos se eligen solo en el Resumen.
- La **nota del día** se manda a la web en cuanto la escribes, y la pantalla se relee al volver a ella.
- Fuera el rótulo «Mi nota del día».

### Web
- El botón **«Cap. N»** del reproductor cabe en una línea.

## 0.37.0 — 2026-12-26

### Android Auto
- **Dos colas**: una pestaña para la de pódcast y otra para la de música, suene lo que suene. Tocar en una la pone a sonar por donde toques y guarda la otra.
- Fuera el botón **«Episodio siguiente»**, que despistaba.
- En su hueco, un botón para **pasar de los pódcast a la música y al revés**, cada uno por donde se quedó. El icono es el de la sección a la que vas; si allí no hay nada, no sale.

### Música del móvil (app)
- Una canción **borrada del móvil** que siga en una cola, playlist o ♥ suena desde el servidor si la tiene. Si no, se salta y se marca **«Ya no está»**.

### Mementos (app y web)
- El menú Agenda · Álbum · Resumen y el botón del corcho tienen el mismo diseño que los de las demás secciones.

## 0.36.0 — 2026-12-25

### El diario de Mementos (app y web)
- La sección Mementos tiene tres pestañas: **Agenda**, **Álbum** y **Resumen** (lo de siempre).
- **Agenda**: lo que viste, escuchaste y leíste, día a día, con filtros por tipo.
- **Álbum**: las fotos de cada día, que se pegan una a una. Desliza o usa las flechas para cambiar de día. Con el botón del tablero pones o quitas el **corcho**.
- **Mi nota del día**: una nota escrita por ti en cada día. Se sincroniza y entra en la copia de seguridad.
- **El mes**: toca la fecha del Álbum o el calendario de un día de la Agenda. Iconos de lo que hubo cada día, horas del mes, media, racha y barras por tipo.
- Al tocar un elemento se ve y se puede **abrir su ficha**.

### Arreglos
- El calendario enseña las **carátulas de las canciones** (antes salía un hueco gris).
- Web: la ventana de valorar ya no tiene barra de desplazamiento.
- «Añadir a una playlist» rediseñada, con botones de cristal.
- El muñeco que ordena la música es más pequeño y no tiene recuadro.

## 0.35.0 — 2026-12-25

### Música del móvil
- Elige una **carpeta del teléfono** (Ajustes → Música) y Mementos ordena tus canciones, también las de las subcarpetas. Solo las lee: no cambia ni borra nada.
- Mientras ordena, un **muñeco coloca discos en una estantería** abajo a la derecha; puedes seguir usando la app.
- Salen **mezcladas** con las del servidor en Álbumes, Artistas y búsqueda, con el icono del móvil. Si una canción está en los dos sitios sale una vez y suena la del móvil.
- En la búsqueda, **«Solo del móvil»**.
- Funciona sin servidor de música.
- **Playlists del móvil**, con canciones del móvil y del servidor. Entran en la copia de seguridad.

### Cola
- **Música y podcasts ya no se mezclan**: un episodio va a la cola de podcasts aunque esté sonando música, y al revés (app y web).

### Corazón
- En las canciones ya funciona: corazón = nota 8 (favorita); quitarlo = sin nota.

### Android Auto
- Fila **«Añadir a la cola»** en cada álbum y playlist; tocar una canción la añade a la cola.
- Icono de Mementos en la tarjeta del panel.
- Diagnóstico apunta si el coche pide «Para ti».

### Arreglo
- **Barra de progreso** en música convertida al vuelo (pendiente de confirmar en tu móvil).

## 0.34.0 — 2026-12-25

### Android Auto
- Con una canción, los botones son **anterior y siguiente** (los de −10 y +30 s quedan para los podcasts).
- «Para ti», en la tarjeta del panel, enseña **lo que viene en la cola** de lo que estés escuchando: podcasts o música.

### Música
- La **barra de progreso** usa la duración de la ficha cuando el audio no la trae (app y coche).

## 0.33.1 — 25-dic-2026
- **Cola**: un episodio ya marcado como escuchado, al oírlo otra vez, volvía siempre al principio. Ahora sigue por donde lo dejaste (app, coche y web). Los últimos 30 segundos cuentan como terminado.
- Ajustes → General → Diagnóstico muestra los **puntos de escucha** (lo que se deja y lo que se recupera).

## 0.33.0 — 25-dic-2026
- Mientras se preparan los Mementos o el vídeo, **alguien rebusca en un baúl** y van saliendo fotos, películas, libros y discos (app y web).
- **Fichero para Trakt** (Ajustes → General → Sincronización → Exportar, app y web): un CSV con visto, capítulos, notas y pendientes para subirlo tú en app.trakt.tv/settings/data. No lleva las series dejadas (Trakt no las admite por fichero).
- **Series dejadas y Trakt**: «Subir todo a Trakt» ya las incluye; en Ajustes se ve lo que Trakt contesta al mandarlas (y los fallos), y «Comprobar una serie» (web) dice si está en su lista de dejadas.
- **Exportar** pasa a Ajustes → General → Sincronización.
- Web: cabecera de temporada sin el borde redondeado y con el título pegado a la carátula.

## 0.32.1 — 25-dic-2026
- App: el reproductor grande baja entero pegado al dedo, sin que la carátula encoja ni dé saltos; detrás se ve la pantalla, ya quieta.
- App: al quitar la barra pequeña con el dedo ya no vuelve a subir para repetir la animación.
- Servidor: la instalación de la 0.32 fallaba al construir la imagen (una prueba necesitaba un programa que no está en ella).

## 0.32.0 — 25-dic-2026
- **Exportar** (Ajustes → General → Varios, app y web): películas para Letterboxd, libros para StoryGraph o Goodreads, podcasts en OPML con tus listas como carpetas, playlists en M3U, todo en hojas para Excel o Sheets y **subir todo a Trakt**.
- **Ajustes → General** se divide en Apariencia, Sincronización y Varios.
- Mementos: dos fichas nuevas, **páginas de libros** y **temas de tus podcasts**.
- Vídeo de Mementos: la invitación ya no tapa la parte de abajo; es una **tarjeta al final** y las fichas salen más grandes.
- El panel del vídeo (app) ya no se corta, con los dos botones en una línea y miniatura propia.
- **Enlaces de las notas** de los podcasts: se pueden pulsar, también los de «www.» y los correos. En la web no se pierden los que van detrás de un texto (se ven tras actualizar cada podcast).
- App: el reproductor sube y baja **deslizando**. La barra pequeña se puede quitar deslizándola hacia abajo; aparece un play en Podcasts o Música para recuperarla.

## 0.31.0 — 24-dic-2026
- **Cola de música compartida** entre móvil y web (hay que actualizar los dos). Gana el último cambio y nunca corta lo que suena.
- **Deslizar hacia abajo** en el reproductor lo baja y la música sigue. Se desactiva en Ajustes → Gestos.
- **Historial de Navidrome** (Ajustes → Música, app y web): trae al calendario y a los Mementos lo que escuchaste antes. Necesita Navidrome 0.64 o posterior.
- Arreglado: en la app, el botón de **vídeo** de Mementos no hacía nada.

## 0.30.1 — 24-dic-2026
- Vídeo de Mementos: en el ordenador algunas fichas salían corridas a la izquierda; ahora van centradas y enteras.
- Vídeo de Mementos: nueva firma con el logo y «Muy pronto podrás crear tus propios mementos. Visita dagarin.es/mementos».
- Web en el móvil: el panel de exportar el vídeo ya no se sale de la pantalla, y el calendario se ve en una sola columna.
- Web: al pasar el ratón por las estrellas se marca la que señalas, con su número debajo (ya no sale el cuadro negro).
- Web: el texto «vas por …» es más pequeño.

## 0.30.0 — 24-dic-2026
- La sección **Rebobina** vuelve a llamarse **Mementos**.
- App: los Mementos se ven a **pantalla completa**, solo con su cabecera; al cerrarlos vuelven los menús. El título ahora se lee bien sobre el fondo oscuro.
- **Jellyfin**: lo que está a medias (series y películas) pasa a «Viendo» y muestra por dónde vas, con barra, en la lista y en la ficha. Solo lectura.
- **Historial de Spotify** (Ajustes → Música, app y web): importa el «historial de reproducción ampliado», con el tutorial dentro. Las escuchas van al calendario y a los Mementos.
- Web: el icono de «cargando» ya no se queda girando cuando no suena nada.
- Web: ya se puede subir la carátula de una playlist al servidor de música (daba «Formato no admitido»).

## 0.29.0 — 24 dic 2026
**Rebobina** (antes «Mementos»)
- La sección se llama **Rebobina**.
- Formato de historias: una ficha por pantalla. Se pasa tocando, deslizando (arriba, abajo o a los lados) o, en el ordenador, con las flechas.
- Portada nueva y **10 fichas nuevas**: racha, día récord, máquina del tiempo, caras conocidas, géneros, el crítico, recién salido, caras nuevas, antes y ahora y verdad o mentira. Ya son **50**.
- Arriba, cuatro botones siempre a mano: elegir, otra versión, foto y vídeo. La **foto** es ahora de la pantalla que estás viendo.
- Para elegir qué recordar, solo iconos y en una línea; preguntas con otra tipografía.

**En todas las secciones**
- **«Ordenar»** es un botón de solo icono junto a las pestañas, a la derecha de la lupa (app y web).
- Música se puede ordenar: álbumes por título, artista, año o añadidos recientemente; artistas y playlists por nombre.

## 0.28.0 — 24 dic 2026
**Mementos**
- Animaciones al ir bajando por las fichas.
- Arriba a la derecha, dos botones: **foto** (imagen larga) y **vídeo**. Sustituyen al botón del final.
- **Vídeo vertical** (9:16) con las fichas, hecho en el propio dispositivo: **Compartir en Instagram** o **Guardar vídeo** (en la web, compartir o descargar).
- Música opcional, solo la de tu biblioteca: salen las más escuchadas del periodo o puedes buscar otra. Las fichas cambian al ritmo. Antes de crearlo avisa de los derechos de autor. También sin sonido.
- La ficha «Dale la vuelta» ya no sale del revés en la imagen.

**Cola**
- Al pulsar otro de la cola no se pierde ninguno: suena el pulsado y el que sonaba pasa al final. Lo mismo con «siguiente» en un episodio sin terminar.
- **X en «Suena ahora»** para quitar lo que está cargado.
- **La cola de podcasts se sincroniza** entre móvil y web, con su orden y lo que sonaba. La de música, todavía no.

## 0.27.0 — 23 dic 2026
**Mementos**
- 22 fichas nuevas: ahora hay **40**.
- **Anécdotas de la Wikipedia** sobre lo que has visto, leído o escuchado (sin red, salen solo las curiosidades propias).
- Encabezado «Los Mementos de <tu usuario>» (sin servidor, «Mis Mementos»).
- **Compartir como imagen** genera ahora una imagen larga con las fichas que estás viendo, tal como se ven.

**Reproducción**
- Al poner un episodio se **descarga entero**, también con datos móviles (app). Se borra al terminar de escucharlo; las descargas a mano se respetan.
- Ya no vuelve el icono de descarga al moverte por la barra.
- Pulsar algo que no está en la cola ya no borra lo que había: si está sonando, se añade al final; si está en pausa, suena y lo anterior pasa al final.
- En cola: se ve la duración y, si está empezado, lo que queda.
- Android Auto: carátula más arriba y pequeña, para que no la tapen el título y los botones.

**Sincronización**
- Arreglado el punto de escucha entre móvil y web.
- Las portadas de los libros de Calibre-Web se ven en la web.
- Las claves de TMDB y Google Books viajan entre app y web (contraseñas y sesiones, no).

**Libros**
- La búsqueda avisa si Google Books falla y busca también por título e ISBN.
- Tutorial en Ajustes → Libros para sacar la clave de Google Books.

## 0.26.0 — 22 dic 2026
**Mementos** (nueva pantalla, app y web)
- Eliges qué recordar (series, películas, podcasts, música, libros) y de cuándo (semana, mes, año o fechas a medida; por defecto el mes anterior y, en diciembre, el año).
- 18 plantillas tipo polaroid que se encadenan 4–5 cada vez, con botón «Otra versión» y **Compartir como imagen**.
- Lo marcado con la fecha de estreno (una serie vista de golpe) no cuenta como visto ese día. Los podcasts solo cuentan desde el 17 de diciembre de 2026.

**Sincronización app ↔ servidor** (nueva, opcional)
- Ajustes → General → Sincronización: dirección, usuario y contraseña de tu servidor Mementos. La primera vez manda la app; después gana el cambio más reciente. Contraseñas y ajustes no se sincronizan.
- Sincroniza al abrir y cerrar la app, al pausar y con «Sincronizar ahora».

**Música: certificado propio**
- Ya no se acepta cualquier certificado: «Probar conexión» enseña su huella, la confirmas y solo se admite ese. **Si usabas «certificado propio», hay que aceptarlo de nuevo.**

**Otros**
- Media3 1.9.5.

## 0.25.2 — 22 dic 2026
**En cola (Novedades)**
- **La cola ya no quita nada sola** (app y web). Antes borraba lo que salía de Novedades (quitar, «Vaciar» o escuchar) y «Vaciar» podía dejar la cola vacía. Ahora Novedades solo añade: lo nuevo va al final de la cola, o la empieza si está vacía, en el orden de Novedades.
- Arreglo: lo que quedaba «en espera» (llegado con la app cerrada o con la cola aún sin cargar) no entraba nunca. Ahora entra al abrir la app o a los 4 s si no hay nada cargado.

**Android Auto**
- La carátula del episodio que suena lleva solo la imagen compuesta (portada entera sobre fondo difuminado), sin la dirección de la original, para que el coche no use la cuadrada. Los demás elementos recuperan la suya.

**Ventanas y diario**
- Las ventanas de la app ya no se descuadran con el teclado: respetan barras y teclado y el panel se encoge.
- Ficha del diario: el comentario tiene tecla «Hecho» y botón «Guardar comentario».

**Ajustes → General → Diagnóstico** (nuevo): lo último que decidió la cola automática y la carátula del coche, para saber por qué algo no ocurre.

## 0.25.1 — 21 dic 2026
**Jellyfin**
- Arreglo: con las últimas versiones de Jellyfin la clave de API se rechazaba («no acepta la clave»). Ahora se envía por la cabecera oficial (`Authorization: MediaBrowser`) además de la antigua, con un reintento por parámetro de la dirección.
- El error dice qué dirección respondió y con qué código, para distinguir Jellyfin de un proxy con acceso delante.

## 0.25.0 — 21 dic 2026
**Jellyfin** (nuevo)
- Ajustes → Series y películas → **Jellyfin**: direcciones en casa y fuera, clave de API, usuario y bibliotecas a sincronizar. Solo lee: nunca escribe en Jellyfin. App y web (en la web lo hace el servidor).
- **Lo visto** entra con su fecha solo si aquí no lo tenías (nunca pisa fechas; series con sus capítulos). **Lo que hay sin ver** en las bibliotecas elegidas entra como «Pendiente». Se cruza por el id de TMDB; los que no lo tienen se saltan con aviso.
- **Volver a ver**: la primera sincronización solo recuerda la última fecha de cada título; después, si Jellyfin da una fecha más reciente (de otro día) en algo ya visto, se anota «La he vuelto a ver».
- Se sincroniza solo cada 6 horas (se puede apagar) y con «Sincronizar ahora».
**Gestos y listas**
- **Deshacer** tras deslizar: escuchado/no escuchado, corazón, quitar de Novedades, pasar a continuación y quitar de la cola, y «Vista/Leído», «Dejar» y «La he vuelto a ver» en el diario (con Trakt conectado, «Vista» y «La he vuelto a ver» no se pueden deshacer).
- **Libros**: deslizar a «Leído» pregunta la fecha (Hoy, otra o «No me acuerdo») en vez de poner hoy.
- **En cola**: al tocar otro episodio, el que sonaba no desaparece: queda el primero de lo que viene, en su punto.
**Avisos de estreno**
- Ahora se comprueban una vez al día a la **hora que elijas** (por defecto 09:00), en vez de cada 6 horas.
**Libros**
- La búsqueda también mira Google Books sin filtro de idioma: «Palacios en el aire» no salía por estar sin idioma catalogado.
**Android Auto y widget**
- Nueva pestaña/carpeta **«En cola»**: lo que suena y lo que viene; al tocar uno salta a él.
- Iconos de carpetas y pestañas con estilo cristal.
- Título del episodio sin el nombre del podcast delante y, debajo, «Podcast · fecha». Carátula compuesta (portada entera sobre un fondo difuminado) para que el coche no recorte los lados.
- Widget En cola: al arrancar rearma la última cola en pausa, así que ya no se queda con lo último sin responder; se redibuja al salir de la app y al actualizar feeds.
**Dependencias**: Vite 8.4.5.

## 0.24.1 — 21 dic 2026
**Android Auto** (primera prueba en un coche real)
- **Pestañas Podcasts | Música**: salían como un cuadrado blanco porque el coche tiñe el icono; ahora llevan solo la silueta (micrófono y nota). Las pestañas funcionan.
- **Música en el coche**: Playlists, Álbumes y Artistas salían con un triángulo de error por no tener icono; cada una lleva ya el suyo (lista, disco y persona).
- Pendiente de ver en el coche: que carguen las carátulas de álbumes y playlists, y qué botones propios deja ver el coche.

## 0.24.0 — 20 dic 2026
**Reproductor**
- **No se pierde el punto de un episodio a medias**: al entrar por la cola arranca donde lo dejaste (antes empezaba en 0 y lo pisaba), no se pisa un punto guardado con una posición recién cargada, y al cambiar de episodio se apunta el punto exacto del que dejas.
- **En cola**: lo que suena va el primero, en una tarjeta destacada con carátula grande («Suena ahora» / «En pausa»), y debajo lo que viene. App y web.
**Widget**
- Solo queda el widget **En cola** (el de «Seguir escuchando» se ha quitado): carátula más grande y sin «resetearse» entre pista y pista.
**Calendario y series**
- Las series nuevas que seguías no salían en el calendario si tenías muchas en el diario: ahora se mira primero lo pendiente y lo que estás viendo. Si TMDB da el capítulo sin día, se usa la fecha de la temporada o de la serie (app y servidor).
**Libros**
- Filtros «Quiero» y «Dejados» (antes «Quiero leer» y «Abandonados»); «Dejado» también en fichas y calendario.
**Mosaico**
- El texto bajo la carátula (por ejemplo «Leído») ya no se corta por la esquina.

## 0.23.0 — 20 dic 2026
**Libros**
- **Carátulas de Calibre-Web**: sus imágenes piden usuario y contraseña, así que ahora la importación las baja con tus credenciales y las guarda (app y servidor). Al importar de nuevo, los libros que ya tenías solo ganan la carátula; notas, fechas y comentarios no se tocan.
**Calendario (app y web)**
- Rehecho: cabecera con **+ Seguir, Mes, Agenda y Hoy** (sin «volver»); sin Vistos/Próximos (sale todo); filtros Series, Pelis, Libros, Podcasts y Música en una línea; pulsar el mes vuelve a hoy; día e iconos más grandes.
- Series nuevas sin «próximo capítulo» en TMDB salen con el estreno de su temporada o de la serie; al añadir una con «Seguir» se actualiza al momento.
**Series y películas**
- Las **dejadas** admiten comentario.
- Pulsar una **temporada** abre su ficha (carátula, estreno, sinopsis, progreso, marcar entera, Cerrar); pulsar un **capítulo** abre la suya. App y web.
**Gestos y descargas (app)**
- Ajustes → Gestos con píldoras de color y flechas grandes (como Agendario). La banda de color al deslizar ocupa toda la altura de la fila.
- Descargas de música: «Descargando…» con wifi; sin wifi, «se descargará cuando te conectes».

## 0.22.0 — 20 dic 2026
**Libros (app y web)**
- Nueva sección **Libros**, como Series y Películas: Quiero leer / Leyendo / Leído / Abandonado, corazón, nota entera 0–10, comentario, fecha de lectura (puede quedar **sin fecha**; nunca se pone «hoy» sola), mosaico o lista, calendario y copia de seguridad.
- **Importar de Calibre-Web** (OPDS): dirección en casa y fuera de casa, usuario y contraseña (cifrada, sin sincronizar y fuera de la copia). Manual o automático (semanal o mensual). Los leídos entran sin fecha, los no leídos como «Quiero leer»; solo añade lo que falta y no pisa notas, fechas ni comentarios.
- Buscar libros en castellano: Google Books (clave opcional en Ajustes) y Open Library.
**Búsqueda general: «Mi contenido» / «Fuera» (app y web)**
- «Fuera» busca en TMDB (series y películas, con «Seguir»), Google Books y Open Library (libros, «Quiero leer») y MusicBrainz (discos, solo información), según el ámbito desde el que se abrió. La web usa el servidor como puente.
**Episodios (app y web)**
- **Vista previa**: pulsar un episodio (podcast, Novedades, Corazones, búsqueda) abre su ficha sin reproducirlo ni tocar lo que suena. **Reproducir** lo pone a sonar y, si había otro, este queda justo detrás en su punto con su cola. Tocar un capítulo reproduce desde ahí. Si pulsas el que ya suena, se abre el reproductor.
- Botón **«Cap. N»** en el reproductor (solo si hay capítulos): baja hasta el índice.
- **Novedades → En cola**: los episodios nuevos entran solos al final de En cola; si salen de Novedades (X o escuchados) salen también, salvo los añadidos a mano.
**Series (app y servidor)**
- **Trakt como segunda fuente de fechas de estreno**: manda TMDB; Trakt solo rellena si TMDB no da fecha. Sale como «prevista (Trakt)», con hora de España.
**Widget (app)**
- El widget de Novedades muestra la **cola de reproducción** (música y podcasts): arriba lo que suena, con carátula, play/pausa y barra de progreso a lo ancho, y los 3 siguientes tocables. Sin nada cargado, sigue enseñando Novedades. La barra se actualiza al pausar, cambiar de pista o de cola.
**Arreglos**
- Al volver al episodio que ya suena ya no se recarga.
- Cabecera del calendario (chips en filas, iconos de la barra de estado) y botón de los diálogos de confirmación en una línea.
- «En cola» sin «Vaciar» y con filas más grandes en la app.

## 0.21.0 — 20 dic 2026
**Gestos (app)**
- Arreglado el dibujado: el color del gesto solo aparece en el hueco que deja la fila al moverse (antes se veía a través de las filas transparentes y se mezclaba con el texto) y cada gesto usa siempre su fila actual (algunos actuaban sobre la fila equivocada o no hacían nada).
- Nuevos: **Álbumes y playlists** en lista (← a continuación · → quitar la descarga), **series y películas ya vistas** (← «La he vuelto a ver») y el **reproductor** (deslizar la carátula: ← siguiente o capítulo siguiente · → anterior). Cada uno con su interruptor en Ajustes → General → Gestos.
**Descargas de música (app)**
- Las canciones descargadas llevan un icono en álbumes, playlists y listas, y su menú ofrece **«Borrar descarga»** en lugar de «Descargar».
- Pantalla de Descargas: cuadro de resumen más visible (canciones, tamaño y número de descargas), tamaño por grupo y por canción, **detalle de las canciones** al abrir un grupo (descargada o pendiente), filas de cristal, sin el menú suelto y **«Reintentar» solo si falta algo**.
- **Selección múltiple**: pulsación larga en canciones de un álbum o playlist (Descargar / Borrar descarga, a continuación, a una playlist) y en grupos de Descargas (borrar, reintentar).
**Calendario (app y web)**
- **Pantalla completa**, con «Vistos» y «Próximos» escritos, vista **Mes o Agenda** (la agenda se coloca en hoy: lo antiguo arriba, lo reciente abajo), días más bajos, «Hoy» en la cabecera del mes y el total entre paréntesis junto al mes.
- **Estrenos**: si TMDB no pone día al capítulo se usa el de estreno previsto de su temporada (caso «Silo»), marcado como «prevista»; lo que no tiene fecha sale en **«Sin fecha todavía»**.
- Botón **«Seguir»**: busca en TMDB una serie o película y la apunta como pendiente (en la app, con la campana puesta).
**Avisos de estreno (app)**
- Campana en cada estreno del calendario (apagada por defecto) e interruptor general en Ajustes → Series y películas. Avisa el día del estreno y cuando TMDB pone o cambia la fecha. Comprueba cada 6 horas, solo en el móvil.
**Copia de seguridad (app y servidor)**
- Una sola tarjeta: **Nunca / Cada día / Cada semana**, **hora** a elegir y, si es semanal, **día de la semana**. Junto a «Hacer ahora» está «Importar copia» (abre el selector de archivos). Quitadas las opciones de 12 horas y 3 días y la tarjeta de copia manual.
**Series (app y web)**
- Cada temporada muestra su **propia carátula** (TMDB), con la de la serie como respaldo.
**Web**
- El botón de **ordenar** va a la derecha de la píldora de pestañas, tras la lupa.

## 0.20.0 — 20 dic 2026
**Botones con relieve (app y web)**
- Lo que no está marcado va **hundido** (carril más oscuro que el fondo) y lo marcado sale como una **pieza elevada**: en modo claro, blanca con sombra; en modo oscuro, con el color de acento y un brillo suave. Vale para el selector de modo, las pestañas internas, los chips del calendario y los iconos Vistas / Próximos estrenos.
**Gestos de deslizar (solo en la app)**
- **Izquierda = lo positivo, derecha = lo negativo**, siempre. Hay que llegar a un tercio del ancho; si sueltas antes, la fila vuelve y no pasa nada.
- Novedades: ← escuchado · → quitar de la lista. Episodios de un podcast: ← escuchado · → borrar la descarga. Corazones: ← escuchado · → quitar el corazón. En cola: ← a continuación · → quitar. Canciones: ← a continuación · → quitar de la playlist. Descargas de música: → borrar (pide confirmación). Series y películas (lista): ← vista hoy · → dejar (solo en pendientes o viendo). Capítulos de una serie: ← visto · → desmarcar.
- **Ajustes → General → Gestos**: la guía y un interruptor por cada gesto.

## 0.19.2 — 20 dic 2026
- **Calendario**: se cambia de mes **deslizando** a izquierda o derecha; cada día muestra un **icono por tipo** (serie, película, podcast, música) con el color de su estado; el ojo (Vistas) y el calendario (Próximos estrenos) van sueltos, sin píldora.
- **Podcasts**: quitado el menú ⋮. «Vaciar» (Novedades) está justo a la derecha de «Todas»; al elegir una lista sale «Editar lista» (elegir podcasts, renombrar, borrar) al final de la barra.
- **Ajustes**: seis pestañas en dos líneas a todo el ancho (General, Podcasts, Música / Series y pelis, Libros, Mementos); Libros y Mementos, de momento vacías.
- **Menú inferior**: Mementos pasa al final.
- Quitado el deslizar entre secciones (solo funcionaba con la pantalla vacía).

## 0.19.1 — 20 dic 2026
**Cabecera y menú (app y web)**
- **Una sola píldora de cristal** con las acciones de cada sección: el título ya no se corta en Podcasts ni en Películas.
- **Ajustes está en el logo de Mementos** (arriba a la izquierda): al pulsarlo salen Ajustes, la versión y «Cambios de la versión». En pantallas con «volver», el logo sigue volviendo.
- **Nuevo icono «Mementos» en el menú inferior** (entre Música y Series): de momento una pantalla de «próximamente»; será el diario unido de todo lo visto y escuchado. Se puede ocultar en Ajustes → General.
- **Quitado «Buscar» del menú inferior**: la lupa de cada sección abre la búsqueda global ya filtrada por esa sección (Música también; su pestaña lupa lleva a la global).
- Arreglado: el segmento «Novedades» se veía como una barra morada (se quita el contador del segmento).
**Calendario**
- «Vistas» y «Próximos estrenos» pasan a la cabecera, junto al título, como dos iconos en una píldora de cristal.
- Series / Películas / Podcasts / Música son chips de cristal: pulsados se tiñen del color de acento y llevan borde; sin pulsar se ven apagados.

## 0.19.0 — 20 dic 2026
**Series y películas**
- **Calendario único** (app y web): lo visto y lo escuchado, y los próximos estrenos. Filtros «Vistas» y «Próximos estrenos» (uno o los dos) y Series / Películas / Podcasts / Música (cualquier combinación; se abre con el tipo de la pestaña desde la que lo pulsas). Título grande con icono, días con algo bien marcados, lista del día destacada, icono por tipo y **leyenda** debajo: verde = terminada, rojo = dejada, azul = en curso, ámbar = próximo estreno. Arreglado: no se marcaban las series ni películas **dejadas** que solo tenían una fecha.
- **Próximos estrenos**: de las series que sigues (no dejadas) con próximo capítulo, y de lo pendiente con fecha futura (TMDB).
- **Serie dejada con temporadas completas**: sale también en «Visto» (con «T1, T2 completas») y sigue en «Dejadas»; nunca en pendiente.
- **Películas**: al marcar como vista ya sale siempre «día de estreno / hoy / otra fecha» (si la ficha no tenía el estreno, se pide a TMDB).
- **Orden** de la lista (visto hace poco / hace mucho, A→Z, Z→A), **búsqueda** y enlaces **Ver en TMDB / Ver en Trakt** en la ficha.
- **Volver a ver**: varias fechas por película o serie sin pisar la primera; van a la copia de seguridad y al calendario.
- **Ventana por capítulo** (botón ⓘ en la ficha de la serie): sinopsis, fecha, duración, imagen y nota de TMDB.
- **Dónde verla (España)**, de TMDB/JustWatch: al elegir una serie o película para añadirla (con botón «Añadir como pendiente») y en la ficha.
- «Tu nota (N)»: al poner estrellas aparece el número entre paréntesis (app y web).

**Cabeceras y navegación (app y web)**
- Título con su icono a la derecha del logo; a la derecha, lista/mosaico, actualizar, añadir, calendario y ⋮. En Podcasts, «+» abre «pegar feed o buscar por título» y desaparece la barra de añadir; OPML pasa a Ajustes → Podcasts.
- **Podcasts**: segunda barra con las listas y el número de episodios **sin escuchar** de cada una (en Novedades, los nuevos); el total sin escuchar sale en el icono de Podcasts del menú inferior.
- **Búsqueda global** (icono nuevo en el menú inferior): podcasts, episodios, música, series y películas. La lupa de cada sección la abre ya acotada.
- Ajustes: nueva pestaña **Series y películas** con TMDB y Trakt.

**Copias y datos**
- **Copia automática** (app y servidor, cada uno por su cuenta): frecuencia a elegir y carpeta (en la app, con el selector de Android, que puede ser de Google Drive; en el servidor, una carpeta que puede ser la de Drive sincronizada). Guarda las últimas 14; siempre incluye el diario.
- **Cada escucha de música se guarda con su fecha** (Room v11, servidor migración 17) para el calendario y futuros resúmenes. Lo anterior no se puede reconstruir.
- La copia de seguridad ahora conserva las series **dejadas** (la app las descartaba al importar), las fechas de «volver a ver» y las escuchas de música.
- Dependencias sin cambios (Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1); `npm audit` sin vulnerabilidades.
- **No incluido**: aviso de estreno (opcional) — queda pendiente.

## 0.18.8 — 20 dic 2026
- **Series: «Visto» marca cada capítulo en su fecha de estreno.** Antes, al marcar como vista una serie con varias temporadas solo salía una fecha. Ahora la opción «Día de estreno de cada capítulo» (o la fecha que elijas) marca todos los capítulos ya emitidos, cada uno con su fecha; los que ya tenían fecha la conservan. Si quedan capítulos sin emitir, la serie sigue en «Viendo» y se avisa.
- **Nuevo estado «Dejada»** (Series y Películas, con su pestaña «Dejadas»): no vista y no pendiente. Conserva los capítulos vistos con sus fechas. En Trakt se marca como oculta (dejada) y, al importar, las series dejadas en Trakt entran como «Dejada». *(La orden para ocultar en Trakt está sin confirmar contra Trakt real.)*
- **Trakt: importación completa.** Trakt pagina ahora sus listas (100 por página): se leen todas las páginas de vistos, notas y pendientes, y se reintenta si Trakt pide esperar (429). El progreso por serie se pide para todas las series que vengan sin capítulos.
- **Ficha rediseñada** (app y web): más ancha y con menos margen; la fecha debajo de la carátula, el corazón a la altura del título y los botones de estado a la derecha, centrados con carátula y fecha.
- **Botón «Sincronizar con Trakt»** junto al calendario (app y web).
- **Vista de lista de series con más datos a la derecha**: temporadas y capítulos, última fecha vista, nota, corazón y fecha de la próxima emisión (datos de TMDB, en memoria 12 h).
- Web: el óvalo al pasar el ratón por los mosaicos ya no tapa la carátula; arreglados mosaicos sin carátula.
- Dependencias sin cambios (Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1).

## 0.18.7 — 19 dic 2026
- **Trakt: series vistas que no traían capítulos** (caso «Los años nuevos»: Trakt la daba con 14 reproducciones y nota 8 pero sin lista de capítulos, y quedaba en «Viendo» con 0/10). Ahora, si una serie viene como vista pero sin capítulos, se piden aparte a Trakt por el progreso de esa serie y se importan con sus fechas (app y servidor).
- El diagnóstico de Trakt (web) enseña además el progreso de la serie y las claves que manda Trakt.
- Dependencias sin cambios (Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1).

## 0.18.6 — 19 dic 2026
- **Diagnóstico de Trakt (web, Ajustes → Trakt)**: «Comprobar una serie» ahora cruza también por el id de TMDB que tiene la serie en Mementos, porque Trakt guarda el título original o en inglés y no salía.
- Dependencias sin cambios (Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1).

## 0.18.5 — 19 dic 2026
- **Web, Ajustes → Trakt: «Comprobar una serie (diagnóstico)»**: escribes un título y enseña lo que dice Trakt (id de TMDB, capítulos emitidos y vistos, nota) junto a lo que hay en Mementos (estado, capítulos, id de TMDB), para ver por qué una serie no cuadra.
- Dependencias sin cambios (Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1).

## 0.18.4 — 19 dic 2026
- **Sincronización con Trakt: línea de diagnóstico** (app y web, Ajustes → Trakt): tras sincronizar, dice cuántas películas y series trae Trakt, cuántas series están completas según Trakt, cuántas entran en el plan y, si alguna ficha falla, cuántas y la primera con su error. Antes los fallos de una ficha se tragaban sin avisar.
- Dependencias sin cambios (Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1).

## 0.18.3 — 19 dic 2026
- **Importación de Trakt arreglada**: las series que en Trakt están completas (todos los capítulos emitidos vistos) ya entran como **Vistas**, con la fecha del último capítulo; antes quedaban en «Viendo» cuando el total de TMDB no coincidía. Al volver a sincronizar, las que se importaron mal como «Viendo» pasan a «Vista» (tus notas y lo que hayas marcado a mano no se tocan).
- **Sincronización automática con Trakt cada 6 horas** (app, mientras está abierta o en segundo plano activo, y servidor). El botón de Ajustes ahora es **«Sincronizar ahora»** y enseña la fecha de la última sincronización.
- Botones **Pendiente / Viendo / Visto** rehechos: tres botones sueltos, sin el óvalo. App y web.
- Dependencias sin cambios (Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1).

## 0.18.2 — 19 dic 2026
- **Conectar con Trakt, más cómodo** (app y web): botón **Copiar código**, botón **Abrir Trakt** (lleva a la página donde se escribe), botón **Comprobar ya** (pregunta a Trakt al momento si has autorizado, sin esperar) y, en la web, **Pedir otro código** si caduca.
- Dependencias sin cambios (Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1).

## 0.18.1 — 19 dic 2026
- **Trakt sin «Client Secret»**: las apps nuevas de Trakt ya no lo tienen (usan PKCE). Mementos conecta solo con el Client ID: el código de dispositivo lleva PKCE y no se manda ningún secreto. El campo Client Secret queda opcional, por si una app antigua lo tiene. App, web y servidor.
- Dependencias sin cambios (Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1).

## 0.18.0 — 19 dic 2026
- **Corazón en Series y Películas**: marca tus favoritas (ficha) y mira solo esas con la pestaña ♥; el corazón sale en mosaico y en lista. Entra en la copia de seguridad.
- **Al marcar «Visto» se pregunta la fecha**: día de estreno (de TMDB), hoy u otra. En series, **cada capítulo pregunta su fecha** (y «Marcar la temporada entera» pregunta una vez, o usa el estreno de cada capítulo); al completar la serie, su fecha de fin es la del último capítulo. La **nota y el comentario solo salen al estar en Visto**. Los estados Pendiente / Viendo / Visto van **en vertical**.
- **Mosaico o lista** en Series y Películas (se recuerda) y **calendario** en la barra de cada sección: mes a mes, con los días en que viste algo; al tocar un día ves qué fue y abres su ficha.
- **Trakt por su API** (app, web y servidor): se conecta con un código de dispositivo (Ajustes → General), trae lo visto con su **fecha**, las **notas de 1 a 10** y lo pendiente (watchlist), y manda a Trakt lo nuevo que marques o puntúes aquí. Nunca borra nada de Trakt salvo una nota que quites. Necesitas tu propia aplicación de Trakt (Client ID y Secret, que se guardan cifrados en cada sitio y no van en la copia ni en el zip). Para títulos y carátulas en español hace falta la clave de TMDB; los títulos sin id de TMDB y los especiales no se traen.
- Arreglos web: el engranaje de la cabecera ya se ve en Ajustes; el aro de enfoque de los cuadros de texto de las fichas ya no sale recortado.
- Servidor: migración 16 (`liked`, `estreno`, `eps_fechas`); app: base de datos v10.
- Dependencias revisadas: Media3 1.9.4 y Compose BOM 2026.06.01 se quedan (lo nuevo pide AGP 9.1); Glance 1.1.1.

## 0.17.0 — 19 dic 2026
- **Series y Películas**: diario propio con **TMDB** (títulos, sinopsis y carátulas en español). Buscas por título y lo añades; estados Pendiente / Viendo / Visto; **nota de 1 a 10 estrellas enteras** y comentario; en las series, **progreso por capítulo** agrupado por temporadas (la serie pasa sola a «Viendo» y a «Visto»). **«Añadir a mano»** como último recurso. App, web y servidor; la app funciona sola sin servidor. Entra en la copia de seguridad (`diario`); servidor: migración 15; app: base de datos v9.
- **Clave de TMDB**: se pega en Ajustes → General (con los pasos para conseguirla gratis). Se guarda cifrada en cada sitio (móvil y servidor), no se sincroniza ni va en la copia.
- **Ajustes → General → Pestañas**: elige qué secciones ves (Podcasts, Música, Series, Películas, Libros). El menú inferior y el deslizar entre secciones usan solo las activas; si las quitas todas, queda el menú ⋮ con Ajustes y un botón para volver. App y web.
- **Widgets**: se quita el widget «Música y Podcasts». Quedan Seguir escuchando y Novedades.
- Trakt queda para otra fase.
- Dependencias revisadas: Media3 1.9.4 y Compose BOM 2026.06.01 se quedan (lo nuevo pide AGP 9.1); Glance 1.1.1.

## 0.16.0 — 19 dic 2026
- **Valoración de 1 a 10 estrellas enteras** (sin medias, como en Trakt y Navidrome), opcional: en el **reproductor** y en la **ficha ⓘ** de episodios y canciones (app y web). Se ve en las listas (episodios, canciones) y cada podcast enseña la **media** de sus episodios valorados. Entra en la copia de seguridad. En música se manda también a **Navidrome** (`setRating`) convirtiendo de 10 a 5 estrellas; la nota de 10 se guarda en Mementos. Servidor: migración 14.
- **Música**: pestaña **♥ de favoritas** (canciones con 8 estrellas o más) y **«En cola» como icono**, igual que en Podcasts (la lupa sigue al final). App y web.
- **Música recordada al cerrar**: canción, cola y punto en que ibas; al volver a abrir (app y web) queda lista en pausa, sin arrancar sola.
- **Libros** en el menú inferior (app y web), tras Películas; de momento «próximamente».
- **App: deslizar a izquierda o derecha** en una pantalla principal cambia de sección. No estorba a las listas horizontales ni al arrastre con asa.
- **Menú ⋮**: arriba «Mementos 0.16.0» y debajo, más pequeño, «Cambios de la versión».
- **Widgets**: **Seguir escuchando** pasa a 2×1 con carátula grande y un botón de play/pausa translúcido encima (sin barra); **Novedades** con carátulas más grandes, tocar un episodio lo pone o lo pausa sin abrir la app y barra de progreso bajo el que suena; **nuevo widget «Música y Podcasts»** con dos botones que abren la app en esa sección. Se quitan **Ahora suena** y **Música rápida**.
- **Web**: el minirreproductor flotante se adapta al tamaño (al agrandarlo enseña la cola «a continuación»; al reducirlo se ajustan carátula, textos y botones). Las pestañas de Música caben en móvil.
- Dependencias revisadas: Media3 1.9.4 y Compose BOM 2026.06.01 se quedan (lo nuevo pide AGP 9.1); Glance 1.1.1.

## 0.15.0 — 19 dic 2026
- **Widgets de Android** (con Jetpack Glance, colores del sistema y el ámbar de Mementos): **Ahora suena** (carátula, título, anterior, play/pausa y siguiente), **Seguir escuchando** (último episodio a medias con su progreso y un play), **Novedades** (los 4 primeros episodios nuevos; tocar uno lo reproduce con el resto como cola) y **Música rápida** (Aleatorio y tus dos primeras playlists). Se añaden desde la pantalla de inicio del móvil (mantener pulsado → Widgets → Mementos).
- **Minirreproductor flotante en la web** (Chrome y Edge de escritorio): botón en el reproductor que saca una ventana flotante (Picture-in-Picture) con carátula, título, progreso y controles, siempre encima mientras usas otras pestañas o aplicaciones. Con el mismo tema claro u oscuro. Las teclas multimedia y la pantalla de bloqueo ya funcionaban (Media Session).
- **En cola** (antes «Cola») en **cada sección**: Podcasts tiene su botón de cola (icono) y Música su pestaña «En cola». Cada una enseña solo lo suyo: si suena un podcast, la cola de música no la muestra, y al revés. App y web.
- **Búsqueda de música** con **lupa** en el menú (Álbumes, Artistas, Playlists, En cola): al pulsarla se despliega el cuadro de búsqueda debajo. **Ya no se busca por año.** App y web.
- **Versión y «Cambios de la versión»** en el menú ⋮ de **todas** las secciones. Los cambios se ven en una **ventana propia** de la app (y de la web), sin abrir ningún enlace; el CHANGELOG va dentro de la app y de la web.
- **Carátulas de playlist subidas a Navidrome**: la imagen es ahora **transparente** (antes llevaba un fondo lila que se veía como un recuadro raro). Se quita de Ajustes → Música (app y web) el bloque «Carátulas de playlist en el servidor»: se sube desde cada playlist, o con la selección múltiple.
- Web móvil: el reproductor cabe en tres filas sin tapar el título, y los botones de cada episodio bajan debajo del título.
- Dependencias: se añade Glance 1.1.1 (widgets). Media3 1.9.4 y Compose BOM 2026.06.01 se quedan (lo nuevo pide AGP 9.1).

## 0.14.0 — 19 dic 2026
- **Importar una copia en la web** con listas ya no da «cannot start a transaction within a transaction» (servidor: transacciones anidadas).
- **Fuera la edición de etiquetas y la carpeta de música**: se quitan de la 0.13 las etiquetas en los archivos, MusicBrainz, «Deshacer», `ffmpeg` del Docker, el volumen `/musica` y `MEMENTOS_USUARIO` del compose. Se mantienen letras y subida de carátulas.
- **Cola** como pestaña en Música (junto a Álbumes, Artistas y Playlists): ver, reordenar con el **asa**, quitar y aleatorio (app y web). La ventana de la cola en el reproductor es de cristal y con asa en cada elemento.
- **Playlists**: «Borrar playlist» también en el ⋮ (con confirmación); en vista lista se reordenan con el asa; **«Carátula al servidor»** en el ⋮ y **selección múltiple** («Carátulas al servidor…» → marcar → «Subir las marcadas»).
- **Pulsar la carátula** de una canción (reproductor y listas) lleva al **disco**.
- **Letras**: icono en la lista de canciones (fuerte si tiene letra, difuminado si no), **caché** de letras (app: archivos; «sin letra» se recuerda 7 días; web: caché en memoria), texto más grande y **pantalla completa** con letra aún mayor.
- **Ajustes** abre la pestaña de la sección en la que estás (Música, Podcasts o General). El menú ⋮ muestra el **número de versión** y un enlace a los **cambios** (changelog).
- **Más cristal 3D** (app y web, reproductor de podcasts y música): luz arriba, sombra abajo, filo y sombra más marcados, sobre todo en modo claro; botón de play con volumen; botones de acción de las playlists con cristal.
- **Seguir escuchando** (solo web; la app no tiene esa lista): botón **X** para quitar el episodio de la lista conservando su punto de escucha y como pendiente, y **✓** para marcarlo como escuchado y quitarlo. Servidor: migración 13 (`cont_oculto`).
- Dependencias revisadas: Media3 1.9.4 y Compose BOM 2026.06.01 se quedan (lo nuevo pide AGP 9.1).

## 0.13.0 — 19 dic 2026
- **Letras** (app y web): al sonar una canción, el botón **CC** lleva a su **Letra**, que sale en el reproductor con la línea que suena resaltada (si es sincronizada; tocar una línea salta ahí) o sin tiempos. La app la pide a tu servidor de música (OpenSubsonic `getLyricsBySongId`) y, si no hay, a **LRCLIB** (sin clave) directamente, **sin necesitar el servidor de Mementos**; la web usa `/api/musica/letra`.
- **Editar etiquetas escribiendo en los archivos** (solo web, necesita el servidor de Mementos): en un álbum o playlist, **«Seleccionar canciones» → «Editar etiquetas»** (título, artista, álbum, artista del álbum, año, género, pista y disco; lo vacío no se toca). Antes de modificar se avisa, se guarda una **copia** (últimos 10 lotes) y en **Ajustes → Música → «Etiquetas en los archivos»** se puede **deshacer** un lote. Al terminar se pide a Navidrome un escaneo. Hace falta montar la carpeta de música con escritura: ver WEB.md («Etiquetas de la música»). El contenedor ahora incluye `ffmpeg`.
- **Búsqueda de metadatos** con **MusicBrainz** (portadas de Cover Art Archive), sin clave, con User-Agent propio y una petición por segundo: en el diálogo de etiquetas, «Buscar datos en MusicBrainz» rellena álbum, artista del álbum, año y género y empareja título y pista.
- **Carátulas de playlist**: **arreglado** que las polaroids salían **en blanco en la app**. Nueva opción para **subir a Navidrome las carátulas que dibuja Mementos**: botón «Carátula al servidor» en una playlist y, en Ajustes → Música (app y web), **«Subir esta / todas»** (ya no hace falta la prueba oculta). Sin confirmar que Navidrome 0.65 acepte la ruta; el resultado se enseña tal cual.
- **Temporizador**: icono de «zzz» en vez de la luna (app y web).
- **Servidor**: endpoints de letra, etiquetas (listar, aplicar, deshacer), metadatos y subida de carátula; `compose.yaml` con volumen `/musica` y `MEMENTOS_USUARIO`. Pruebas: 38 del servidor y las de letras de la app.
- Dependencias revisadas: sin cambios (Media3 1.10/Compose 2026.08 siguen pidiendo AGP 9.1); `npm audit` sin avisos.

## 0.12.0 — 18 dic 2026
- **Editar playlists** (app y web): en una playlist, «Editar playlist» permite **subir y bajar** canciones, **quitar**, **renombrar** y **borrar** la playlist. En cualquier canción, álbum o playlist, ⋮ → **«Añadir a una playlist…»** (a una existente o a una nueva). Los cambios se hacen en el servidor de música (Subsonic).
- **Descargas de música** (app): ⋮ → **«Descargar al móvil»** en una canción, un álbum o una playlist. Bajan **solo con wifi**, el archivo original, y suenan sin conexión. Nueva pantalla **Descargas de música** (icono de descarga en Música): lo pedido, cuántas canciones están ya bajadas, espacio ocupado, reproducir desde ahí, **Reintentar** y **borrar** una descarga (se quitan las canciones que no estén en otra).
- **Estadísticas de música**: por canción, ⋮ → **Información** (veces reproducida, última vez, tiempo escuchado y **en qué playlists está**). Cuenta como reproducción al pasar de 30 s o la mitad de la canción. Resumen en Ajustes → Música (reproducciones, tiempo y las 10 más oídas). **Por dispositivo**: la app cuenta lo del móvil y la web lo de su servidor de Mementos; no se mezclan. Si el **scrobble** está activo, también se avisa al servidor de música.
- **Android Auto**: la raíz son ahora **dos pestañas, Podcasts | Música** (si hay música configurada); Novedades, Corazones, listas y podcasts pasan dentro de Podcasts. Sin música, todo igual que antes. Icono nuevo para Podcasts.
- **Carátula de playlist**: nuevo ajuste (Ajustes → Música, app y web) **«Carátulas de playlist del servidor»**: apagado = el montón de polaroids de Mementos (como hasta ahora); encendido = la que da el servidor (la propia, si la has subido en Navidrome). Navidrome no deja distinguir por la API Subsonic si una carátula es propia o generada, por eso es un ajuste y no automático.
- **Prueba oculta de carátulas** (app): en Ajustes → Música, tocar 7 veces el título «Música» muestra una prueba que intenta **subir a Navidrome** el montón de polaroids como carátula de una playlist que elijas, por su API propia (≥ 0.61), y enseña lo que contesta el servidor. Experimental: la ruta de esa API no está documentada.
- **Web**: **aleatorio real** (botón «Aleatorio: sí/no» en la cola: al acabar una canción suena otra al azar de las que quedan) y estadísticas de música en el servidor (tabla nueva, sin tocar nada de lo anterior).
- **Servidor**: el puente de música admite ahora `createPlaylist`, `updatePlaylist`, `deletePlaylist` y `scrobble` (parámetros repetidos para varias canciones), `POST /api/musica/escucha` y `GET /api/musica/estadisticas`. Migración 12 (`music_stats`). Pruebas nuevas (29 en total).
- **App**: base de datos v7 (tablas `music_songs` y `music_dl_groups`, migración que conserva todo).
- Dependencias (revisión de cada versión): **TypeScript 7.0.2 → 7.1.2**. Media3 1.10.1 y Compose BOM 2026.08 existen, pero piden un AGP/compileSdk más nuevo (AGP 9.1): se quedan Media3 1.9.4 y BOM 2026.06.01.

## 0.11.0 — 18 dic 2026
- **Música: la biblioteca** (app y web). Sección Música con **Álbumes, Artistas y Playlists**, cada una en **mosaico o en lista** (botón de vista, como en los podcasts), y **búsqueda** por canción, álbum, artista, playlist o año (escribir «1994» encuentra los álbumes de ese año). Detalle de álbum, artista y playlist con **Reproducir**, **Aleatorio** y menú de cola. Se leen las playlists que ya tengas en el servidor (la edición va en la 0.12).
- **Carátula de playlist: «Montón» (opción A)**: cuatro polaroids con las portadas de sus discos, en ángulos distintos, dentro de un marco de cristal. Se dibuja siempre (también si Navidrome ya genera la suya); si la playlist no tiene portadas, se ve la del servidor. Subirla a Navidrome queda pendiente de comprobar.
- **Mismo reproductor** que los podcasts (carátula, barra de cristal, cápsula, cola…); en una canción se ocultan lo que no aplica (corazón, Info, CC, capítulos, notas).
- **Cola** (app y web): menú ⋮ en cada canción, álbum o playlist con **Reproducir ahora** (se coloca tras la que suena y salta a ella sin perder la cola), **Reproducir a continuación**, **Añadir al final** y **Entremezclar** (se reparte a intervalos regulares por la cola). App: interruptor **Aleatorio** en la cola (modo aleatorio real; la cola muestra el orden en que sonará). Web: botón **Mezclar** (mezcla una vez lo que queda).
- **Android Auto**: carpeta **Música** (después de Corazones) con Playlists, Álbumes y Artistas; tocar una canción sigue con el resto del álbum o la playlist. La línea bajo el título es «artista» y el álbum va en el texto secundario; no hay todavía pestañas Podcasts | Música ni etiqueta de modo (el coche muestra la raíz como carpetas): pendiente de ver en un coche real.
- **Calidad y red**: el audio se pide con el formato y la tasa de Ajustes → Música (wifi o datos, según la red); la dirección «en casa» se usa con wifi si responde en 3 s, y si no, la de fuera. El «certificado propio» también vale para el audio y las carátulas (solo para ese servidor; el resto de la red sigue con la comprobación normal).
- **Reproductor, más sitio para la carátula** (pedido por Daniel): play, anterior y siguiente del tamaño del corazón (48 dp), cápsula más baja, fila de cristal más delgada, subtítulos y notas con letra más pequeña y menos espacio entre líneas (app y web).
- **Servidor**: `GET /api/musica/rest/:metodo` hace de puente (solo lectura: álbumes, artistas, playlists, búsqueda, carátulas y audio con `Range`); la web nunca ve la dirección ni la contraseña del servidor de música. Pruebas nuevas (27 en total).
- Dependencias (revisión de cada versión): **Media3 1.6.1 → 1.9.4** y **Compose BOM 2025.02.00 → 2026.06.01** (compilan con el AGP actual; Media3 1.11 y BOM 2026.12 siguen pidiendo AGP 9.1). Nueva: `media3-datasource-okhttp`.
- Sin cambios en la base de datos.

## 0.10.1 — 18 dic 2026
- **Reproductor, carátula más pequeña** (app y web): se ajusta al alto de la pantalla para que se vean siempre el título, la barra y todos los botones (corazón, cápsula, dormir y la fila de cristal).
- **Subtítulos dentro del reproductor** (app y web): debajo de los botones y antes de las notas y los capítulos, con la línea que suena resaltada y sincronizada con el audio; tocar una línea salta a ese punto. El botón CC baja hasta ellos (ya no abre un diálogo). Se mueve solo la caja de subtítulos, no toda la pantalla.
- **Menú inferior** (app): pulsar una sección lleva siempre a su página principal y cierra lo que hubiera abierto dentro (ficha de podcast…), en vez de volver a donde estabas.
- **Menú de 3 puntos arriba a la derecha** (app): ahora en todas las pantallas con cabecera (Podcasts, ficha del podcast, reproductor, Música…), con «Ajustes» como mínimo. En la web el acceso a Ajustes sigue siendo el engranaje de la barra de arriba.
- **Ajustes por pestañas** (app y web), una por sección del menú inferior: **General** (apariencia, icono, copia de seguridad, estadísticas, y en la web sesión y contraseña), **Podcasts** (novedades y descargas, espacio) y **Música** (el servidor).
- **Sección Música** (app y web): si no hay servidor configurado, avisa de que hay que configurarlo en Ajustes → Música y de que, si no sabes cómo, pronto lo explicaremos; con botón directo a esos ajustes. Con servidor configurado lo dice y enlaza a sus ajustes.
- Elegida la carátula **A (montón de polaroids)** para las playlists sin imagen; se hará con la biblioteca de música.
- Sin cambios en la base de datos ni en el servidor.

## 0.10.0 — 18 dic 2026
- **Música: servidor Subsonic / OpenSubsonic (solo conexión)**. Ajustes → Música, en la app y en la web: dirección en casa (wifi) y fuera de casa, usuario y contraseña, **calidad de streaming** (formato original/MP3/Opus/AAC y tasa máxima, por separado con wifi y con datos), certificado propio (autofirmado), tiempo de espera y scrobble. Botón **Probar conexión**: prueba cada dirección y dice servidor, versión de la API, si es OpenSubsonic y cuánto tarda. La sección Música sigue en «próximamente»; biblioteca y reproducción vienen en las siguientes versiones.
- Cada sitio guarda lo suyo, sin sincronizar: la app en el móvil (contraseña cifrada con el Keystore de Android, fuera de la copia de seguridad) y el servidor de Mementos para la web (contraseña cifrada con AES-256-GCM; la clave se crea sola en `DATA_DIR/secreto.key`). La contraseña nunca viaja: se usa el token de Subsonic (md5 con sal).
- **App, reproductor con más cristal** (maqueta C): carátula con marco de cristal, barra de progreso de cristal con relleno del acento y tirador, corazón y dormir en círculos de cristal, cápsula de cristal con anterior / play / siguiente y fila de cristal con velocidad, Info, CC y Cola. Con capítulos, anterior/siguiente saltan de capítulo (el episodio anterior/siguiente se alcanza desde el primer/último capítulo).
- **Descargando dentro del play** (app y web): mientras se espera, un anillo gira y una flecha de descarga baja y sube; luego pasa a pausa. La web respeta «reducir movimiento».
- **CC**: recuadro «CC» en los episodios con subtítulos (listas, Novedades, Corazones y reproductor; en el reproductor sale atenuado si no los trae).
- **Notas del episodio** en el reproductor (app y web), con enlaces pulsables.
- **Arreglo, ⓘ del reproductor**: en la app el diálogo se cerraba solo al abrirlo; ahora enseña la información del episodio.
- **Arreglo, volver al punto de la lista**: la posición se restauraba contra datos aún sin cargar y caía en otra lista; ahora espera a que estén cargados (Podcasts en mosaico y en lista).
- **Web**: marco de cristal en la carátula del reproductor, tarjeta Música en Ajustes.
- Dependencias: Media3 1.5.1 → 1.6.1 y Compose BOM 2024.12.01 → 2025.02.00. Las últimas (Media3 1.11, Compose 2026.12) exigen Android Gradle Plugin 9.1: queda para una versión propia.
- `.gitignore`: `server/data/` (base de datos y clave local) nunca va al repo ni al zip.
- Servidor: migración automática (tabla `settings`) y rutas `GET/PUT /api/musica` y `POST /api/musica/probar`. Pruebas nuevas: token Subsonic, direcciones, lectura del ping, calidad, validación y contraseña cifrada (app y servidor).

## 0.9.0 — 18 dic 2026
- **Información (ⓘ)** de cada podcast y episodio, en app y web: arriba **«Tags 2.0»** con todas las etiquetas `podcast:` del feed (también las que no conocemos, tal cual), y debajo lo de interés: notas con **enlaces pulsables**, personas con su rol y foto, temporada y número, ubicación, licencia, apoyo, tráiler, soundbites, idioma, categorías, formato y tamaño del audio, y los enlaces de los capítulos. Solo sale lo que el feed trae.
- **Subtítulos** (transcripciones `podcast:transcript`: JSON, VTT, SRT, HTML o texto): el botón solo aparece si el episodio la trae. Se descarga y se guarda; la línea que suena va resaltada y tocar una línea salta a ese punto. Se borra al terminar el episodio, al marcarlo como escuchado y al borrar su descarga o el podcast.
- **Cola «Reproducir a continuación»** (app y web): desde el menú de cualquier episodio, de cualquier podcast. Va por delante de la cola automática de Novedades/Corazones; se ve, se reordena, se quita y se vacía. (Android Auto no la enseña; sí suena en el orden.)
- **Copia de seguridad** (Ajustes, app y web): un solo `.json` con podcasts, listas, posiciones, escuchados con su fecha, corazones, «Mi orden», estadísticas y ajustes (en la app). La app te deja elegir dónde se guarda (Descargas, NAS, Nextcloud…). Al importar se vuelven a seguir los podcasts que falten. Es el mismo formato en app y servidor.
- **Fecha de escucha**: se guarda al escucharlo entero, **no** al pulsar «Marcar como escuchado»; las listas enseñan «Escuchado el 18 dic». Al desmarcarlo se borra.
- **Corazones en la app** (tercera pestaña, solo icono) y en la web (solo el corazón, sin texto).
- **«Marcar como no escuchado»** en los menús de Novedades y Corazones de la app (en las fichas de podcast ya estaba); **«Descargar» / «Borrar descarga»** en esos mismos menús.
- **App, cabecera**: el logo de Mementos siempre arriba a la izquierda (también en reproductor y ajustes); los iconos de sección van dentro de las pestañas. Dentro de un podcast: logo › carátula del podcast.
- **App, reproductor**: corazón, anterior, play (más pequeño), siguiente y dormir en una sola fila, solo iconos; barra de tiempo más fina; quitados los saltos de 10/30 s (la web los conserva). Botones de velocidad, información, subtítulos y cola debajo.
- **App, posición de las listas**: al entrar en un podcast y volver, Podcasts, Novedades, Corazones y la ficha del podcast vuelven al punto exacto donde estaban.
- **Icono**: el dibujo vuelve a la escala 0.68 (zona segura), sin recortes en One UI.
- **Web**: título del podcast centrado bajo su carátula; el arrastre en Novedades flota (fila levantada con sombra, las demás se apartan con suavidad); diálogo de dormir con cristal y sin el borde raro.
- Base de datos de la app: versión 6 (migración automática, rellena la fecha de escucha con lo ya terminado). Servidor: migración automática (`tags_json`, `listened_at`, `transcript_json`) y rutas `/api/episodios/:id/info`, `/api/podcasts/:id/info`, `/api/episodios/:id/transcripcion`, `/api/copia` (GET/POST).
- Pruebas nuevas: etiquetas 2.0 y transcripciones (app y servidor), fecha de escucha, borrado de la transcripción y copia.
- Pendiente (siguiente versión): la **sincronización app ↔ servidor** (y con ella las estadísticas unidas con el origen guardado aparte).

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
