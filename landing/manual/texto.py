toc=TableOfContents(); toc.levelStyles=[ParagraphStyle("i",parent=txt,fontSize=13,leading=22)]
idx=Paragraph("Índice",h1); idx.toc=False
historia=[NextPageTemplate("normal"),PageBreak(),idx,toc,Spacer(1,10*mm),
 T("Las capturas de este manual están hechas con la versión web, con un móvil como medida de pantalla y <b>datos inventados</b>. En la app de Android las pantallas se parecen mucho, pero no son idénticas.")]

historia+=capitulo("1. Primeros pasos")+[
 T("Mementos reúne en un sitio lo que escuchas, ves y lees: pódcast, música, series, películas y libros. Con todo ello monta tu diario y tus <b>Mementos</b>, los recuerdos de tu semana, tu mes o tu año."),
 dos([S("El menú de abajo"),T("Cada sección tiene su pestaña: Podcasts, Música, Series, Películas, Libros y Mementos. En <b>Ajustes → General → Apariencia</b> eliges cuáles quieres ver."),
  S("Ajustes"),T("Se abren tocando el <b>logo de Mementos</b>, arriba a la izquierda. Se abre directamente la pestaña de la sección en la que estás."),
  S("Las cabeceras"),T("Arriba a la derecha están las acciones de cada pantalla: cambiar entre lista y mosaico, actualizar, añadir o abrir el calendario. Junto a las pestañas están la lupa y el botón de ordenar."),
  S("Para empezar"),*L("Añade tus pódcast o importa un fichero OPML.","Conecta tu servidor de música o elige la carpeta de música del móvil.","Pega tu clave gratuita de TMDB para series y películas.","Añade tus libros.")],
  "ajustes","Ajustes: apariencia y pestañas"),
 S("La app y la web"),T("La app de Android funciona sola. La versión web es opcional, sirve para usar Mementos en el ordenador y se sincroniza con la app (capítulo 11).")]

historia+=capitulo("2. Pódcast")+[
 dos([S("Añadir un pódcast"),T("Toca <b>Añadir</b> (+). Puedes pegar la dirección del feed RSS o buscar por título (en Apple Podcasts y fyyd, sin cuentas). Para traer los que ya tienes en otra aplicación, usa <b>Ajustes → Podcasts → Importar OPML</b>."),
  S("La pantalla principal"),T("Arriba aparece <b>Seguir escuchando</b>, con lo que tienes a medias: la X lo quita de ahí y la marca lo da por escuchado. Debajo, tus pódcast, con el número de episodios sin escuchar."),
  S("Listas"),T("Agrupa tus pódcast (por ejemplo «Para el coche») y filtra por lista. Cada lista se puede exportar a OPML."),
  S("Las pestañas"),*L("<b>Novedades</b>: lo recién publicado.","<b>Podcasts</b> y <b>Listas</b>.","<b>Corazón</b>: los episodios que marcas como favoritos.","<b>En cola</b>: lo que va a sonar.","<b>Lupa</b>: buscar.")],
  "podcasts","Pódcast"),
 CondPageBreak(120*mm),
 dos([S("Novedades y En cola"),T("Lo que entra en Novedades se añade al final de la cola. La cola nunca se vacía sola."),
  T("Si tocas un episodio de la cola, suena ese y el que estaba sonando pasa al final, sin perder su punto. Los pódcast y la música tienen cada uno su cola."),
  S("La ficha del pódcast"),T("Desde ella puedes actualizar, marcar todo como escuchado, meterlo en listas, ver su información, quitarlo y decidir si sus episodios salen en Novedades. La nota del pódcast es la media de las de sus episodios."),
  S("Descargas"),T("En la app, el episodio que reproduces se descarga entero y se borra al terminarlo. Lo que descargas a mano se conserva.")],
  "novedades","Novedades"),
 Spacer(1,4*mm),fila(("programa","Ficha de un pódcast"),ancho=55*mm)]

historia+=capitulo("3. El reproductor")+[
 dos([T("Toca la barra pequeña de abajo para abrir el reproductor grande."),
  S("Capítulos"),T("Si el episodio trae capítulos, verás su nombre y su imagen, y podrás saltar de uno a otro."),
  S("Lo que puedes hacer"),*L("Ponerle <b>nota</b> de 1 a 10 estrellas.","Marcarlo con el <b>corazón</b>.","Cambiar la <b>velocidad</b> de reproducción.","Activar el <b>temporizador</b> de apagado (zzz).","Leer las <b>notas</b> del episodio, con sus enlaces.","Ver la <b>transcripción</b>, si el pódcast la publica."),
  S("Tu punto de escucha"),T("Mementos guarda por dónde vas en cada episodio y sigue desde ahí, aunque ya lo hubieras escuchado antes."),
  S("Diferencias con la web"),T("La web añade saltos de 10 y 30 segundos y un minirreproductor flotante (Chrome y Edge de ordenador). La app no los tiene.")],
  "reproductor","El reproductor en la web")]

historia+=capitulo("4. Gestos (solo en la app)")+[
 T("Desliza una fila o una carátula. La norma general: <b>hacia la izquierda, lo positivo; hacia la derecha, lo negativo</b>. Hay que pasar más o menos un tercio del ancho. En <b>Ajustes → General</b> puedes apagar cada gesto. En muchos casos aparece un aviso para deshacer."),
 tabla([["<b>Dónde</b>","<b>Hacia la izquierda</b>","<b>Hacia la derecha</b>"],
  ["Novedades","Marcar como escuchado","Quitar de la lista"],["Episodios","Marcar como escuchado","Borrar la descarga"],["Corazones","Marcar como escuchado","Quitar el corazón"],
  ["En cola","Sonar a continuación","Quitar de la cola"],["Canciones","Sonar a continuación","Quitar de la playlist"],["Álbumes","Sonar a continuación","Quitar la descarga"],
  ["Descargas","—","Borrar"],["Carátula del reproductor","Siguiente","Anterior"],["Series, películas y libros","Visto o leído (o «la he vuelto a ver»)","Dejar"],["Capítulos de una serie","Marcar como visto","Desmarcar"]],[50*mm,70*mm,AN-120*mm]),
 Spacer(1,4*mm),T("Además: deslizar hacia abajo en el reproductor grande vuelve atrás (sigue sonando), y hacia abajo en la barra pequeña la quita.")]

historia+=capitulo("5. Música")+[
 dos([S("De dónde sale tu música"),*L("De un servidor <b>Subsonic u OpenSubsonic</b> (Navidrome, Gonic…): <b>Ajustes → Música</b>. Escribe la dirección de casa, la de fuera, tu usuario y tu contraseña, y pulsa «Probar conexión».","Solo en la app: de una <b>carpeta del móvil</b>. Mementos la lee, pero no cambia ni borra nada. Lo que solo está en el móvil no viaja a la web."),
  S("Explorar"),T("Álbumes, artistas, playlists, favoritas, la cola y la búsqueda."),
  S("Favoritas y notas"),T("Las canciones se puntúan de 1 a 10. Son favoritas las de 8 o más; tocar el corazón equivale a un 8."),
  S("Letras"),T("Con una canción sonando, el botón de subtítulos muestra la letra, a pantalla completa si quieres.")],
  "musica","Álbumes"),
 CondPageBreak(125*mm),
 dos([S("Playlists"),T("Puedes crearlas, cambiarles el nombre, reordenarlas y borrarlas. Su carátula es un montón de fotos con las portadas de sus discos."),
  S("Descargas (app)"),T("Canciones, álbumes y playlists se pueden guardar para escucharlos sin conexión. Se descargan solo con wifi."),
  S("Calidad"),T("En Ajustes → Música eliges formato y calidad, por separado para wifi y para datos."),
  S("Tu historial de antes"),*L("<b>Spotify</b>: pide en tu cuenta el «historial de reproducción ampliado» (puede tardar hasta 30 días) e importa el .zip.","<b>Navidrome</b> (0.64 o posterior): trae las escuchas que tenga apuntadas. Cada una cuenta la canción entera.")],
  "playlists","Playlists"),
 Spacer(1,4*mm),fila(("disco","Un álbum"),ancho=55*mm)]

historia+=capitulo("6. Series y películas")+[
 S("La clave de TMDB"),T("Los títulos, sinopsis y carátulas salen de TMDB (The Movie Database). Hace falta una clave gratuita:"),
 *L("Crea una cuenta en themoviedb.org y confírmala por correo.","En los ajustes de tu cuenta, apartado API, pide una clave para uso personal.","Cópiala y pégala en <b>Ajustes → Series y pelis</b>."),
 Spacer(1,3*mm),fila(("series","Series"),("ficha","Ficha de una serie"),("peliculas","Películas")),
 CondPageBreak(80*mm),
 S("Estados"),T("Cada título está Pendiente, Viendo, Vista o Dejada. Al marcar un capítulo, la serie pasa a «Viendo»; con todos, a «Visto»."),
 S("Fechas"),T("Al marcar algo como visto eliges la fecha: el día del estreno, hoy u otra. Si lo vuelves a ver, se apunta sin pisar la primera. Estas fechas son las que alimentan tu diario."),
 S("Nota, corazón y comentario"),T("Los tienes en la ficha. La nota, de 1 a 10, se pone cuando el título está visto; el comentario, cuando está visto o dejado."),
 S("Dónde verla y estrenos"),T("La ficha dice en qué plataformas está disponible en España. En la app puedes activar <b>avisos de estreno</b> por serie o película (vienen apagados)."),
 CondPageBreak(30*mm),
 S("Trakt"),T("En Ajustes → Series y pelis puedes conectar tu cuenta: trae lo visto, las notas y la lista de pendientes, y manda lo nuevo. No borra nada en Trakt, salvo quitar una nota que hayas quitado tú."),
 S("Jellyfin"),T("Si tienes Jellyfin, con su dirección y una clave de API Mementos lee lo que has visto. Solo lee: nunca escribe en él.")]

historia+=capitulo("7. Libros")+[
 dos([S("Añadir libros"),T("Toca <b>Añadir</b> y búscalos (Google Books y Open Library), o impórtalos de tu biblioteca."),
  S("Estados"),T("Quiero leer, Leyendo, Leído y Abandonado, con nota, corazón, comentario y fecha. Si no recuerdas cuándo lo leíste, puedes dejarlo sin fecha."),
  S("Calibre-Web"),T("En <b>Ajustes → Libros</b>, pon la dirección (en casa y fuera), tu usuario y tu contraseña. La importación solo añade los libros que faltan, con su portada: no toca tus notas, fechas ni comentarios. Puede ser a mano, semanal o mensual.")],
  "libros","Libros")]

historia+=capitulo("8. Calendario y búsqueda")+[
 dos([S("Calendario"),T("El botón del calendario está en la cabecera de cada sección. Enseña lo que has visto, leído y escuchado y los próximos estrenos, en vista de mes o de agenda. Filtra por series, películas, libros, podcasts o música."),
  T("Colores: verde, terminado; azul, en curso; rojo, dejado; ámbar, próximo estreno."),
  T("Con <b>+</b> puedes seguir un estreno: se apunta como pendiente."),
  S("Búsqueda"),T("La lupa de cada sección abre la búsqueda filtrada por ella. «Mi contenido» busca en lo tuyo; «Fuera» busca series y películas nuevas, libros y discos.")],
  "calendario","Calendario, vista de agenda")]

historia+=capitulo("9. Mementos")+[
 T("Aquí se junta todo, en tres pestañas."),
 S("Agenda"),T("Día a día, lo que viste, escuchaste y leíste. Puedes escribir una <b>nota del día</b> corta."),
 S("Álbum"),T("Cada día, como un tablero de corcho con fotos clavadas. Tocando la fecha pasas a la vista del mes."),
 Spacer(1,3*mm),fila(("agenda","Agenda"),("album","Álbum"),ancho=58*mm),
 CondPageBreak(150*mm),
 S("Resumen"),T("Elige qué quieres recordar y de cuándo (semana, mes, año o a medida) y pulsa <b>Ver mis mementos</b>. Se cuentan en pantallas, como una historia: toca o desliza para avanzar."),
 T("Arriba puedes pedir otra versión, hacer una <b>foto</b> de la pantalla o montar un <b>vídeo</b> vertical para compartir. Para el vídeo puedes usar música tuya o dejarlo en silencio; ten en cuenta los derechos de la música si lo publicas."),
 Spacer(1,3*mm),fila(("portada","La portada de tus Mementos"),("numeros","El año en números"),ancho=55*mm)]

historia+=capitulo("10. En el móvil: widget y coche")+[
 S("Widgets «Cola pódcast» y «Cola música»"),T("Añádelos desde los widgets de tu pantalla de inicio. Cada uno enseña su cola: lo que suena, con su barra de progreso y el botón de pausa, y lo que viene después."),
 S("Android Auto"),T("Mementos aparece en la pantalla del coche con estas pestañas:"),
 *L("<b>Podcasts</b>: Novedades, Corazones, tus listas y tus pódcast.","<b>Música</b>: playlists, álbumes y artistas.","<b>Cola pódcast</b> y <b>Cola música</b>."),
 T("En el reproductor del coche, un botón cambia entre pódcast y música. Con capítulos, ves en cuál vas."),
 S("Temporizador"),T("El botón «zzz» del reproductor para la reproducción pasado el tiempo que elijas.")]

historia+=capitulo("11. La web y la sincronización")+[
 T("La versión web se usa desde el navegador del ordenador o del móvil, y se puede instalar como aplicación desde Edge o Chrome."),
 S("Conectar la app con la web"),T("En la app, ve a <b>Ajustes → General → Sincronización</b> y escribe la dirección de tu web, tu usuario y tu contraseña."),
 *L("La <b>primera vez</b> manda lo que hay en la app.","Después, en cada cosa gana el cambio más reciente.","Las contraseñas no se sincronizan: se escriben en cada sitio."),
 S("Diferencias"),T("Los gestos, las descargas, el widget, Android Auto, la música de la carpeta del móvil y los avisos de estreno son solo de la app.")]

historia+=capitulo("12. Tus datos")+[
 S("Copia de seguridad"),T("En <b>Ajustes → General → Varios</b>. Puede hacerse sola cada día o cada semana, en la carpeta que elijas (en el móvil, también una de Google Drive). Se guardan las 14 últimas. Con «Importar copia» la recuperas."),
 T("Las contraseñas y la sesión de Trakt no van en la copia: habrá que volver a escribirlas."),
 S("Exportar"),T("En <b>Ajustes → General → Sincronización</b> puedes sacar tus datos en ficheros para otros servicios: pódcast (OPML), playlists (M3U), películas y libros para otras webs de seguimiento, un fichero para Trakt y hojas de cálculo."),
 S("Los cambios de cada versión"),T("Toca el logo y después «Cambios de la versión»."),
 S("Si algo no va"),*L("<b>No conecta con el servidor de música o de libros</b>: revisa las direcciones y pulsa «Probar conexión».","<b>No salen series ni películas</b>: comprueba la clave de TMDB.","<b>Un pódcast no se actualiza</b>: usa «Actualizar» en su ficha."),
 S("Contacto"),T(f'Para dudas, fallos o ideas: <a href="mailto:{CORREO}" color="#8A5A00"><b>{CORREO}</b></a>. Si es un fallo, cuenta qué hacías, en qué pantalla y qué versión tienes (se ve tocando el logo).')]
