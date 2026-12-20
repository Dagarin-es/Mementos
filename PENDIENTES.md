# Pendientes (al 20-dic-2026, tras la 0.21.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.21.0 generada (zip + PDF). Daniel debe revisarla en el móvil (PDF de comprobaciones). **Android Auto no lo ha revisado**; no insistir.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [ ] **Libros (diario) empezando por Calibre-Web** (Daniel, 20-dic-2026; app y web; solo tiene cuenta de Amazon, no de Goodreads ni Hardcover; libros **en castellano**):
  - **Importar desde Calibre-Web** por OPDS (`/opds`, autenticación básica; dirección en casa y fuera de casa + usuario y contraseña cifrados, como en Música/Trakt; sin sincronizar, fuera de la copia). Trae título, autor, serie, ISBN/identificadores, idioma, carátula, sinopsis y etiquetas. **Leídos / no leídos**: Calibre-Web los lleva por usuario y su OPDS tiene feeds de leídos y no leídos (**comprobar contra su instancia**). Leído sin fecha: se guarda **sin fecha** (no inventar «hoy»); luego se puede poner a mano. No leídos → «Quiero leer».
  - **Diario de Libros** como Series y Películas: estados Quiero leer / Leyendo / Leído / Abandonado, corazón, nota entera 0–10, comentario, fecha (única, con día de lectura), páginas leídas, mosaico/lista, calendario, copia de seguridad y avisos como los demás; Room/migración nuevas. Sin duplicados al reimportar (por ISBN o título+autor).
  - **Buscar libros en castellano**: Google Books (`langRestrict=es`, ISBN, carátulas; probar si funciona sin clave, con clave opcional en Ajustes si hay cuota) como fuente principal, Open Library de apoyo, y lo que traiga el propio Calibre. **Hardcover y Goodreads descartados** (Daniel, 20-dic-2026: no merece la pena; no volver a proponerlos).
  - **Importación manual o ocasional** (Daniel lee poco): botón «Importar de Calibre-Web» en Ajustes → Libros, más una sincronización opcional semanal o mensual; Calibre-Web se abre desde fuera de casa. Solo añade lo que falta y no pisa lo que ya hay (notas, fechas, comentarios).
  - Sin sincronización del progreso del Kindle (Amazon no lo ofrece). Importación desde Amazon: no hay forma oficial.
- [ ] **Novedades → En cola automático** (Daniel, 20-dic-2026; app y web): cada episodio nuevo que entra en Novedades se añade también al final de **En cola**. Si se quita de Novedades (X) o se escucha entero, sale también de En cola; lo que Daniel añade a mano a En cola no se toca (hay que distinguir el origen). Decidir al implementar cómo se guarda la cola cuando la app está cerrada (la cola vive en el reproductor de Media3 y la web en `player.ts`).
- [x] **Hecho en `main`, sin versión**: «En cola» sin botón «Vaciar» (app y web) y filas más grandes en la app (carátula 60 dp, más aire). Sin ver en móvil.
- [ ] **Búsqueda general: «Mi contenido» / «Fuera»** (Daniel, 20-dic-2026; app y web): selector encima del buscador. «Fuera» busca información en TMDB (series y películas; ya hay clave), **Open Library** (libros) y **MusicBrainz** (discos y artistas), cada uno sin clave salvo TMDB, filtrado por el ámbito desde el que se abrió (la lupa de cada sección). Cada resultado abre una ficha con la información (carátula, año, sinopsis o datos) y desde ahí se añade o se sigue. Libros y discos de fuera: solo consulta hasta que existan Libros y el diario de música. Web: el servidor hace de proxy. La app busca directo, sin servidor.
- [ ] **Pulsar un episodio no lo pone a sonar; Reproducir con cola** (Daniel, 20-dic-2026; app y web):
  - Pulsar un episodio (lista de un podcast, Novedades, Corazones, búsqueda) abre la **pantalla del reproductor en modo vista previa**: carátula, título, notas, capítulos, Info, corazón, «A continuación» y «Añadir a lista», **sin reproducir** y sin tocar lo que suene (si ya suena otra cosa, sigue sonando). Si el episodio pulsado es el que ya suena, se abre el reproductor normal.
  - En la vista previa, **Reproducir** lo pone a sonar. Si ya sonaba otro episodio, el nuevo suena ya y **el anterior queda justo a continuación, en el punto donde estaba**, con su cola detrás. Con la reproducción parada, simplemente suena el nuevo.
  - Tocar un capítulo en vista previa = reproducir desde ese capítulo (misma regla de cola).
  - Los widgets y Android Auto siguen reproduciendo al pulsar (no tienen vista previa).
  - Decidido con Daniel; no hay ventana nueva de ficha: es el propio reproductor sin reproducir.
- [ ] **Botón «Capítulos» en el reproductor** (Daniel, 20-dic-2026; app y web): en la fila de cristal (junto a Info, CC y En cola), solo si el episodio tiene capítulos, con su número («Capítulos 12»); al pulsarlo la pantalla baja hasta el índice de capítulos existente (carátula, título, minuto; al pulsar uno salta a él), igual que CC con los subtítulos. No se cambia el índice.
- [x] **Arreglado en `main`, sin versión**: botón de los diálogos de confirmación («Dejar de seguir», etc.) con el texto partido y cortado; ahora una sola línea que se ajusta (`ConfirmDialog`). Sin ver en móvil.
- [x] **Arreglado en `main`, sin versión**: cabecera del calendario (los chips se salían y el segmento Mes/Agenda quedaba cortado; ahora se reparten en filas) y los iconos de la barra de estado, que salían blancos sobre fondo claro. Sin ver en móvil.
- [x] **Arreglado en `main`, sin versión** (Daniel, 20-dic-2026): al volver a entrar en el episodio que ya suena, se recargaba (se cortaba y «descargaba» 1-2 s). `PlayerHolder.playEpisode/playQueue` y `player.ts` `play/playQueue` ya no recargan si es el mismo episodio. Sin probar en móvil; sale en la próxima «genera».
- [ ] **Revisar la 0.21.0 en el móvil** (gestos sin ver en dispositivo real; avisos de estreno; copia automática con hora y día; descargas; calendario).
- [ ] **«Deshacer»** tras un gesto (hoy el mismo gesto lo revierte). Bajar en el reproductor = cerrar: no hecho.
- [ ] **Avisos de estreno**: elegir la **hora** del aviso (hoy se comprueba cada 6 h); sin avisos en la web.
- [ ] **Trakt como segunda fuente de fechas de estreno** (Daniel, 20-dic-2026, para la 0.22.0): `/calendars/my/shows`, cruzando por id de TMDB. TMDB sigue mandando; Trakt solo rellena cuando TMDB no da fecha ni de capítulo ni de temporada. Se marca «prevista (Trakt)» y se usa su hora (hora de España). Solo si Trakt está conectado en ese sitio (app y servidor). Sin confirmar contra Trakt real.
- [ ] **Pantalla «Mementos»** (diario unido de la fase 3: línea de tiempo con todo lo visto y escuchado). Hoy solo icono + «próximamente»; Daniel aún no ha definido qué lleva.
- [ ] «Tu año en Mementos»: solo idea futura.

## Sin confirmar contra servicios reales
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

