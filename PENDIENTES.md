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

## Versión web (aprobada el 17-dic-2026; se hace al decir «genera»)
- Carpetas `server/` y `web/` en este repo, junto a la app. Node 26 LTS + TypeScript + Vite (como Agendario). Base de datos SQLite en un fichero (volumen Docker `data/`).
- Contenido: pegar feeds, importar/exportar OPML, listas, episodios con su carátula, capítulos con imagen y salto entre ellos; reproductor en el navegador (±10/30 s, velocidad, posición guardada, teclas multimedia con Media Session). Sin descargas (streaming).
- El servidor descarga y lee los feeds (los navegadores no pueden por CORS), guarda los datos y sirve la web. Acceso con usuario y contraseña.
- Alojamiento: contenedor Docker en el Proxmox de casa, donde está Agendario, publicado con Nginx Proxy Manager (HTTPS).
- Entrega en cada «genera»: código a main → GitHub compila la APK; además `mementos-X.Y.Z.zip` (servidor + web, mismo número que la APK, sin `.git`, `node_modules`, `dist`, claves ni `.env`) y script `actualizar-mementos.sh` que reconstruye el contenedor sin tocar los datos.
- Sincronización con la app Android (suscripciones, listas, posiciones, escuchados): decidido hacerla en la versión siguiente a la web. Requiere en la app una pantalla en Ajustes con dirección del servidor y clave; la app sigue funcionando sin servidor. Mientras, los podcasts se pasan por OPML.
- Windows: más adelante, la misma web instalable como PWA.

## Fases grandes
1. **Servidor + web** (Docker, estilo Agendario): sincroniza suscripciones y posiciones; proxy de feeds; reproductor web.
2. **Música**: biblioteca Subsonic/OpenSubsonic en la app y en la web.
3. **Diario de escuchas**: historial, puntuaciones, y quizá series/películas.
4. **Windows**: la web empaquetada (o PWA instalable).
