# Pendientes (al 22-dic-2026, tras la 0.25.2)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.26.0 generada: pantalla Mementos, sincronización app ↔ servidor, certificado propio por huella (zip + PDF). Antes: 0.25.2 (cola, carátula del coche), 0.25.1 (Jellyfin). Daniel debe revisar la 0.24.0 en el móvil. **Android Auto: primera prueba hecha el 21-dic**; falta ver el resto.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [ ] **Sincronizar las claves de consulta** (decidido 23-dic): Google Books y TMDB viajan entre app y web. Contraseñas y sesiones (Calibre-Web, música, Jellyfin, Trakt, servidor) siguen sin sincronizar y las claves siguen fuera de la copia de seguridad. En el servidor, guardadas cifradas como ahora; si un lado no tiene clave, no borra la del otro. Actualizar CLAUDE.md (sustituye «ajustes nunca se sincronizan» para estas dos).
- [ ] **Tutorial para sacar la clave de Google Books**, en Ajustes → Libros de la app y de la web (probado por Daniel el 23-dic: con clave funciona). Pasos: (1) entrar en console.cloud.google.com y crear un proyecto; (2) activar «Books API»; (3) Credenciales → Crear credenciales → Clave de API; (4) restricciones de API: «Restringir clave» y marcar solo Books API (si no sale, falta el paso 2); (5) restricciones de aplicaciones: **Ninguna** (con Android o IP deja de buscar); (6) copiar y pegar en la app o en la web (con la sincronización de claves, basta en una); puede tardar unos minutos. Quitar el texto «funciona sin configurar nada».
- [ ] **«Palacios en el aire» no sale en la búsqueda de libros** (23-dic; Rosa Rodríguez, Espasa, ISBN 978-84-670-8369-9). Causa confirmada por Daniel (23-dic): Google Books sin clave rechaza por cupo (429) y el fallo se calla: solo quedan los resultados de Open Library. Arreglo: avisar cuando una fuente falla (con el código), buscar también con `intitle:` y por ISBN; en app y servidor, y en Ajustes → Libros explicar cómo sacar la clave (hoy dice que funciona sin configurar nada).
- [ ] **Descargar el episodio entero al reproducirlo** (23-dic): empieza a sonar ya y a la vez se baja completo; al acabar, se salta por la barra sin esperas y sirve sin cobertura; se borra al terminar de escucharlo (las descargas a mano se respetan). Con wifi; con datos móviles sigue en directo (criterio de Claude; Daniel puede cambiarlo).
- [ ] **El punto de escucha no se sincroniza entre móvil y web** (23-dic, fallo de la 0.26.0; prioritario). Causas vistas en el código: (1) `Sincro.aplicar` salta el episodio cargado en el reproductor (`repo.playingId`), no lo devuelve como no aplicado y la siguiente vez el móvil pisa el punto de la web; (2) aunque se guarde, el reproductor ya cargado no salta al punto nuevo; (3) al pausar solo sincroniza si han pasado 2 min; (4) la web no se refresca y `save(true)` al pausar/cerrar (`pagehide`) reescribe un punto antiguo. Arreglo: aplicar también al cargado si está en pausa (y hacer `seekTo`), devolver como no aplicado lo que se salte, sincronizar siempre al pausar y antes de reanudar; en la web, pedir el punto al volver a la pestaña y antes de reproducir, y no guardar si no se ha escuchado nada desde que se cargó. Con pruebas de ida y vuelta.
- [ ] **Icono de descarga al mover la barra** (23-dic). Sale en cada salto porque el episodio en streaming vuelve a llenar el búfer (`PlayButton(loading)` → `DescargandoIcono`). Lo de antes solo arreglaba la recarga al pulsar el mismo episodio. Arreglo: al saltar, solo el anillo (la flecha solo al cargar); guardar en caché lo ya escuchado (`SimpleCache` + back buffer); si el episodio se descarga estando cargado, pasar a usar el archivo.
- [ ] **Sincronización: portadas de libros que no se ven en la web** (visto el 23-dic, fallo de la 0.26.0). La app baja las carátulas de Calibre-Web al móvil y sincroniza la ruta local, que la web no puede abrir; además, reimportar desde la web no las repone (solo rellena vacías o `http`). Arreglo: la app sube la imagen al sincronizar (servidor → `DATA_DIR/portadas`), el servidor nunca guarda rutas del móvil y limpia las ya guardadas. Revisar también el sentido web → app (hoy la app ignora las `/api/portadas/`).
- [ ] **En cola: duración de cada episodio** (23-dic): mostrar cuánto dura y, si está empezado, lo que le queda. En app y web.
- [ ] **Carátula del coche (visto en el coche el 23-dic)**: la compuesta funciona, pero el título y los botones tapan la parte de abajo. Subirla arriba y reducirla para que se vea entera (`CaratulaCoche.kt`: portada ≈ 58 % del lado, margen superior ≈ 7 %, en vez de 76 % centrada).
- [ ] **Cola: pulsar un episodio que no está en la cola borra lo que había** (23-dic). Debe añadirse al final, sin borrar nada. Causa: en el coche y en el widget siempre se monta una cola nueva (`onSetMediaItems` → `queueFor`; `playEpisode`/`playQueue`), y en app y web también si lo que sonaba está en pausa (`reproducirDesdeVista` / `playKeeping`). **Decidido por Daniel (23-dic)**: si está sonando algo, sigue sonando y el pulsado solo se añade al final (en coche, app, web y widget; también con «Reproducir»), con un aviso «Añadido a la cola». Si lo que hay está en pausa: suena el pulsado y el anterior pasa al final (criterio de Claude). Los que ya están en la cola, como ahora.
- [ ] **Probar la 0.26.0**: sincronización con el servidor real, pantalla Mementos en app y web (compartir incluido), volver a aceptar el certificado de música.
- [ ] Mementos, lo que quedó fuera: anécdotas de Wikipedia, historial antiguo de Navidrome (`GET /api/scrobble`, sin probar), páginas de libros, categoría de podcasts.
- [ ] **Probar la 0.25.2 en el móvil**: cola (Novedades solo añade; nada se borra; ver Ajustes → General → Diagnóstico si falla), carátula estrecha del coche, ventana de la ficha con teclado y «Guardar comentario»; y de la 0.25.1: Jellyfin (conectar, elegir usuario y bibliotecas, sincronizar; ver que lo visto entra con fecha, lo no visto como pendiente y que una segunda sincronización no inventa repeticiones), deshacer tras gestos, fecha al deslizar un libro a leído, hora de los avisos, En cola al tocar otro episodio, búsqueda de «Palacios en el aire», widget y Android Auto (En cola, iconos, título y carátula del coche). **Jellyfin sin probar contra un servidor real.**
- [ ] Bajar en el reproductor = cerrar (parte de «Deshacer», sin hacer). Android Auto «En cola» salta sin reordenar (la app y la web sí dejan lo anterior el primero).
- [ ] **Android Auto, tras la 0.24.1**: comprobar en el coche los iconos nuevos de las pestañas (siluetas) y de Playlists/Álbumes/Artistas; que carguen las carátulas de álbumes y playlists; y el resto del PDF de Android Auto (Novedades, Corazones, reproducción, capítulos, botones propios), que aún no se ha visto.
- [ ] **Revisar la 0.21.0 a la 0.24.0 en el móvil** (gestos, avisos de estreno, copia automática, descargas, calendario; y de la 0.22: Libros, Calibre-Web, vista previa, Capítulos, Novedades→En cola, búsqueda Fuera, widget de cola).

## Sin confirmar contra servicios reales
- 0.23.0/0.24.0: carátulas de Calibre-Web (bajadas con credenciales) sin probar contra su instancia.
- 0.22.0: OPDS de Calibre-Web (`/opds/readbooks`, `/opds/books/letter/00`) contra su instancia; Google Books sin clave; Trakt `next_episode` como respaldo de fechas; widget de cola (la barra solo se actualiza al pausar, cambiar de pista o de cola).
- Trakt: flujo PKCE y progreso por serie a escala (429). Series dejadas (`POST /users/hidden/dropped`): **confirmado por Daniel el 20-dic-2026**.
- Navidrome 0.65: la carátula de playlist transparente sí funciona (confirmado el 19-dic).

## Si algo falla, lo más probable
- Ocultar «dejada» en Trakt; «Traer ahora» con muchas páginas (límite 429); el marcado de estreno por capítulo en series largas (muchas llamadas a TMDB).

## Ideas y futuro (sin fecha, solo cuando Daniel lo pida)
- **Libros**: ver el apartado de Calibre-Web arriba; llevará corazón (`liked`) y vista de corazones como Series y Películas.
- **Diario unido (fase 3)**: línea de tiempo con podcasts, música, series, películas y libros usando las fechas de visionado/escucha; no perderlas ni sobrescribirlas.
- App de Windows (la web empaquetada o PWA instalable).
- Estadísticas unidas con el origen de cada escucha.
- Minirreproductor web como ventana propia con el audio (aparcado).
- Subir Media3 y Compose (piden AGP 9.1: versión propia); hoy Media3 1.9.5, BOM 2026.06.01, Glance 1.1.1.

- **Tu año en Mementos** (resumen anual): de podcasts, música, series, películas…, **por separado y todo junto**. Se calcula con las fechas del diario (por eso conviene guardar cada escucha de música con su fecha cuanto antes).

## Aparcado / descartado
- Descartados el 20-dic-2026: botón «+1 capítulo» en la lista de series (no se ven series en Mementos); notificaciones de episodios nuevos (se usa Novedades + contador de nuevos).
- Episodio «Exceso en la cadena de subcontratación» de «Están locos estos romanos» que no suena en la web (en la app sí): aparcado por Daniel.
- Descartados: nivelar volumen, saltar silencios, velocidad por podcast, capítulos incrustados en MP3, escribir etiquetas en archivos de música / carpeta de música / MusicBrainz (no volver a proponerlo).
- Contacto de la landing: `mementos@dagarin.com`.

## Antes de publicar en Google Play (Daniel quiere publicarla; revisado el 22-dic-2026)
- [x] «Certificado propio» por huella (0.26.0).
- [ ] `targetSdk`/`compileSdk` 36 (ahora 35); probablemente haya que subir AGP.
- [ ] Generar `.aab` además de la APK.
- [ ] Política de privacidad en una web pública y formulario de «Seguridad de los datos».
- [ ] Atribución de TMDB en la app (logo y aviso); app gratis y sin anuncios (si no, acuerdo comercial con TMDB).
- [ ] Cuenta de desarrollador: si es personal y nueva, prueba cerrada con 12 personas durante 14 días antes de publicar.
- Sincronización: sin registro de cuentas en la app (así no se exige borrado de cuenta); recomendar HTTPS.

