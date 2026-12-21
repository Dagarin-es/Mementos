# Pendientes (al 21-dic-2026, tras la 0.24.1)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.24.1 generada (zip + PDF de Android Auto). Daniel debe revisar la 0.24.0 en el móvil. **Android Auto: primera prueba hecha el 21-dic** (pestañas y carpetas de música); falta ver el resto.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [ ] **Búsqueda de libros: «Palacios en el aire» no salía (21-dic-2026)**. **Hecho en main, sin versión**: la búsqueda pedía a Google Books solo libros con idioma «es» (`langRestrict=es`) y Open Library solo entraba si Google daba menos de 8; un libro recién publicado o sin idioma catalogado quedaba fuera. Ahora se hace además una segunda consulta a Google Books sin filtro de idioma y se juntan los resultados sin duplicados (app `Libros.buscar`, servidor `libros.ts`). **Sin probar contra Google real** (desde aquí no se puede llamar): comprobar que sale y que no se cuelan demasiadas ediciones en otros idiomas.
- [ ] **Android Auto, título y línea del coche (21-dic-2026, noche)**. **Hecho en main, sin versión**: el título que ve el coche pierde el nombre del podcast si va delante («Nadie Sabe Nada | 14x16 | …» → «14x16 | …»; `tituloCoche`, con prueba) y la línea bajo el título lleva la fecha («Podcast · 3 nov»; con capítulos sigue «Capítulo n/N · podcast»). La app y el widget usan el título entero. **Carátula para el coche, hecho en main, sin versión** (`playback/CaratulaCoche.kt`, `PlaybackService.ponerCaratulaCoche`): la tarjeta pequeña de Android Auto recortaba los lados de la portada; ahora el elemento que suena lleva una imagen compuesta (portada entera al 76 % sobre un fondo difuminado de sus colores) en `artworkData`, y solo ese (a los demás se les quita). Si falla, queda la carátula normal. La app y el widget usan la original (`EX_ART`). **Sin probar en el coche**: ver que no se corta, y que la notificación y la pantalla de bloqueo (que también la usan) se ven bien.
- [ ] **Segunda prueba en coche y widget (21-dic-2026, tarde)**. **Hecho en main, sin versión**: (1) widget En cola: «se queda con lo último hasta que algo suena» → al arrancar el servicio se rearma la última cola en pausa (`restaurarUltimo`, también al pulsar el widget con el reproductor vacío), el widget se redibuja al salir de la app y al actualizar los feeds. (2) Android Auto: nueva pestaña/carpeta **«En cola»** en la raíz (tras Podcasts y Música; sin música va la primera de la lista plana): lo que suena y lo que viene, en orden; tocar un elemento salta a él sin deshacer la cola y un episodio sigue por su punto (`QUEUE_ID`, `colaDelReproductor`). (3) Iconos de carpetas con estilo cristal (degradado, reflejo, filo, sombra): Novedades, Corazones, listas, Playlists, Álbumes, Artistas, En cola; pestañas (silueta) con más detalle. Sin confirmar en el coche ni en el móvil. Las carátulas de los podcasts son las suyas: no se tocan.
- [ ] **Widget En cola (21-dic-2026, «sigue sin funcionar»)**: causa probable = tras cerrarse la app o reiniciar el móvil el widget enseñaba lo último pero el reproductor estaba vacío y los toques no hacían nada. **Hecho en main, sin versión**: `restaurarUltimo` rearma la última cola (música o podcast, en su punto) al pulsar play o un elemento, y al arrancar el servicio el widget deja de decir «sonando». Falta saber qué hacía exactamente en el móvil de Daniel (no responde, no se actualiza, enseña otra cosa); sin confirmar.
- [ ] **Android Auto, tras la 0.24.1**: comprobar en el coche los iconos nuevos de las pestañas (siluetas) y de Playlists/Álbumes/Artistas; que carguen las carátulas de álbumes y playlists; y el resto del PDF de Android Auto (Novedades, Corazones, reproducción, capítulos, botones propios), que aún no se ha visto.
- [ ] **Revisar la 0.21.0 a la 0.24.0 en el móvil** (gestos, avisos de estreno, copia automática, descargas, calendario; y de la 0.22: Libros, Calibre-Web, vista previa, Capítulos, Novedades→En cola, búsqueda Fuera, widget de cola).
- [ ] **Jellyfin (propuesta aprobada 21-dic-2026, para la 0.25.0, sin empezar)**. Conexión en Ajustes → Series y películas junto a Trakt: dirección de casa y de fuera + **clave de API** (cifrada, sin sincronizar, fuera de la copia). Al conectar se listan las bibliotecas y Daniel marca cuáles sincronizar (series y películas por separado). Se cruza por el id de TMDB (`ProviderIds.Tmdb`); los que no lo tengan se saltan con aviso del número. **Visto**: entra con su fecha solo si aquí no lo había (nunca pisa fechas existentes; series con capítulos vistos). **Pendiente**: lo que hay en las bibliotecas elegidas y no está visto → «Pendiente». **Volver a ver**: la primera sincronización solo guarda la última fecha de visionado de Jellyfin por título; en las siguientes, si es más reciente, se añade a `revistas` con esa fecha. Cada 6 h en automático + «Sincronizar ahora» + «Última vez» (ajustable); app sola (sin servidor) y también en el servidor para la web.
- [ ] **En cola: tocar otro episodio (21-dic-2026)**. **Hecho en main, sin versión**: al tocar un elemento de «En cola», el que sonaba ya no desaparece: queda el primero de lo que viene, en el punto donde iba, y suena cuando termine el nuevo (app `playQueueIndex`, web `playQueueAt`). Android Auto «En cola» sigue saltando sin reordenar. Sin probar en el móvil.
- [ ] **Libro leído deslizando (21-dic-2026)**. **Hecho en main, sin versión**: en la lista de Libros, deslizar «Leído» ya no pone hoy: pregunta la fecha (Hoy / Otra fecha / No me acuerdo), como la ficha (que ya la preguntaba, en la app y la web). Series y películas siguen con «Vista hoy». Sin probar en el móvil.
- [ ] **«Deshacer» tras un gesto (21-dic-2026)**. **Hecho en main, sin versión**: tras deslizar sale un aviso con «Deshacer» (`ui/Deshacer.kt`, `AccionGesto.conDeshacer`; el aviso está en `MainActivity`, encima del menú). Lo cubre: escuchado/no escuchado, quitar corazón y quitar de Novedades (vuelve a como estaba el episodio, `restoreState`), pasar a continuación y quitar de la cola, y en Series/Películas/Libros «Vista/Leído hoy», «Dejar» y «La he vuelto a ver». **Sin deshacer** (a propósito): borrar descargas y quitar de playlist, y marcar capítulos (ya pide la fecha). Con Trakt conectado «Vista hoy» y «La he vuelto a ver» no ofrecen deshacer: ya se mandaron a Trakt y no se quitan de allí. Un episodio marcado escuchado que borró su descarga no la recupera. **Sin probar en el móvil.** **Bajar en el reproductor = cerrar: no hecho** (queda pendiente).
- [ ] **Avisos de estreno, hora (21-dic-2026)**. **Hecho en main, sin versión**: Ajustes → Series y películas → «Hora del aviso» (por defecto 09:00); ya no se comprueba cada 6 h sino una vez al día a esa hora (`Avisos.programar`, trabajo único que se reprograma solo, con prueba `AvisosHoraTest`). Al cambiar a esta versión se cancela el trabajo antiguo. **Sin probar en el móvil.** Sin avisos en la web: pendiente.
- [ ] **Pantalla «Mementos»** (diario unido de la fase 3: línea de tiempo con todo lo visto y escuchado). Hoy solo icono + «próximamente»; Daniel aún no ha definido qué lleva.
- [ ] «Tu año en Mementos»: solo idea futura.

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
- **Sincronización app ↔ servidor** (decidido, sin hacer): ajustes de servidor en la app; la primera vez manda la app, después gana el cambio más reciente; suscripciones, listas, posiciones y escuchados; datos por usuario en el servidor.
- App de Windows (la web empaquetada o PWA instalable).
- Estadísticas unidas con el origen de cada escucha (depende de la sincronización).
- Minirreproductor web como ventana propia con el audio (aparcado).
- Subir Media3 y Compose (piden AGP 9.1: versión propia); hoy Media3 1.9.4, BOM 2026.06.01, Glance 1.1.1.

- **Tu año en Mementos** (resumen anual): de podcasts, música, series, películas…, **por separado y todo junto**. Se calcula con las fechas del diario (por eso conviene guardar cada escucha de música con su fecha cuanto antes).

## Aparcado / descartado
- Descartados el 20-dic-2026: botón «+1 capítulo» en la lista de series (no se ven series en Mementos); notificaciones de episodios nuevos (se usa Novedades + contador de nuevos).
- Episodio «Exceso en la cadena de subcontratación» de «Están locos estos romanos» que no suena en la web (en la app sí): aparcado por Daniel.
- Descartados: nivelar volumen, saltar silencios, velocidad por podcast, capítulos incrustados en MP3, escribir etiquetas en archivos de música / carpeta de música / MusicBrainz (no volver a proponerlo).
- Contacto de la landing: `mementos@dagarin.com`.

