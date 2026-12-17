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

## Versión 0.6 (pedida 17-dic-2026, sin generar)
- [ ] Lista de podcasts: que se vea en cada uno el número de episodios **sin escuchar** (ahora el contador solo cuenta los de Novedades, por eso casi nunca sale).
- [ ] Dentro de un podcast: botón «Atrás» que vuelva a donde estaba antes de entrar (misma pestaña/lista y posición).
- [ ] Además del mosaico, vista en **lista** de podcasts: carátula pequeña, nombre, descripción, nº de episodios, nº sin escuchar, fecha del último, botón «Marcar como escuchado» y botón «Borrar».
- [ ] Ajustes → estadística: espacio ocupado por las descargas de episodios sin escuchar (por podcast y total).
- [ ] Descargas (revisado en el código de la 0.5):
  - Solo se descargan solos los de Novedades (bien). El botón de descarga manual sigue existiendo.
  - Al escuchar entero o «Marcar como escuchado», se borra la descarga (bien; el que suena se borra en la siguiente actualización).
  - **Fallo**: si un episodio sale de Novedades sin escucharlo («Quitar de Novedades», «Quitar todo», o apagar «En Novedades» del podcast), su descarga se queda para siempre. Hay que borrarla también.
  - **Fallo**: las descargas pendientes (esperando wifi) no se cancelan al marcar escuchado o quitar de Novedades; se bajan después y quedan hasta la siguiente limpieza (o para siempre en el caso anterior).
  - Revisar en la web el mismo comportamiento.
- [ ] App: Daniel no ve «Ocultar escuchados». En el código de la 0.5 está en la ficha del podcast, debajo de los botones (junto a «En Novedades»). Comprobar que tiene la 0.5.0 instalada; si la tiene, revisar que el interruptor se vea bien.
- [ ] Efecto cristal más marcado en las carátulas de los podcasts (mosaico y ficha).
- [ ] Ficha del podcast: además de la lista de episodios, vista en mosaico (carátula de cada episodio), con botón para cambiar.
- [ ] Guardar estadísticas de escucha (base del diario): tiempo escuchado (por día, podcast y episodio) y episodios escuchados enteros. **No cuentan** los marcados como escuchados con el botón.

## Siguiente versión: sincronizar app ↔ servidor (decidido)
- [ ] En la app: Ajustes → servidor (dirección, usuario, contraseña). Sin servidor, todo sigue igual.
- [ ] Sincronizar suscripciones, listas, posición y escuchados (gana el cambio más reciente).
- [ ] En el servidor: API de sincronización y token para la app.
- [ ] Datos por usuario en el servidor (suscripciones, listas, posiciones, Novedades), para que cada usuario tenga lo suyo.

## Fases grandes
1. ~~Servidor + web~~ (0.3, hecho) · sincronización con la app (siguiente).
2. **Música**: biblioteca Subsonic/OpenSubsonic en la app y en la web.
3. **Diario de escuchas**: historial, puntuaciones, y quizá series/películas.
4. **Windows**: la web empaquetada (o PWA instalable).
