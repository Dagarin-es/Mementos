# Pendientes (al 20-dic-2026, tras la 0.20.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- Daniel dio por terminados los checklists de las 0.18.8 a 0.20.0 (20-dic-2026). **Android Auto no lo ha revisado**; no insistir.
- 0.20.0 entregada (zip + PDF); antes 0.19.2 y 0.19.1 y 0.19.0 (zip + PDF) y subida a `main`. Daniel confirmó que la importación de series de Trakt funciona (0.18.7).
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
### De la revisión de la 0.20.0 (Daniel, 20-dic-2026; checklist dado por terminado, Android Auto sin revisar)
- [ ] **Gestos mal dibujados**: en episodios, cola, canciones de un álbum y playlists, al deslizar la fila se superpone sobre el texto de abajo; unos gestos funcionan y otros no. Revisar todos (`GestoFila`).
- [ ] **Descargas de música**:
  - Ver el detalle (canciones) de lo descargado al abrir un álbum o playlist descargado.
  - Marcar con un icono las canciones descargadas en álbumes, playlists, etc.; en ellas, en vez de «Descargar» sale «Borrar descarga».
  - Tamaño de cada canción junto a ella; el cuadro de arriba (canciones y MB) más visible.
  - «Reintentar» solo si algo ha fallado.
  - Quitar el ⋮ del cuadro y poner las canciones con cristal (hoy salen planas).
  - Selección múltiple para descargar (el gesto ayuda).
- [ ] **Calendario** (Agenda confirmada por Daniel: una fila por día con algo, con su fecha e iconos; los días vacíos no salen):
  - Pantalla completa (no ventana).
  - Texto «Vistos» y «Próximos» junto a los iconos de cabecera.
  - Vista **Agenda** además de Mes: se coloca en hoy, lo más antiguo hacia arriba y lo más reciente hacia abajo.
  - Calendario menos alto (menos espacio por día) y menos hueco entre mes/año y la cuadrícula.
  - «Hoy» en la cabecera del mes; «x cosas este mes» pasa a un número entre paréntesis junto al mes.
- [ ] **Copia automática** (app y servidor): quitar «cada 12 horas» y «cada 3 días»; elegir la hora y, si es semanal, el día de la semana; quitar la tarjeta «Copia de seguridad» y dejar junto a «Hacer ahora» un botón «Importar copia» que abra el selector de archivos.
- [ ] **Web**: botón de ordenar a la derecha de la píldora de pestañas, tras la lupa, en un cuadro aparte.

- [ ] **Seguimiento y avisos de estreno** (Daniel, 20-dic-2026): el calendario no le marca ningún estreno y hay una serie que quiere que le avise.
  - Hoy solo salen series «viendo»/«vistas» con TMDB y próximo capítulo (y pendientes con fecha); una serie que no está en el diario, o que TMDB aún no fecha, no sale.
  - Botón en el calendario (app y web) para **buscar en TMDB o Trakt y seguir** una serie o película sin ponerla vista ni pendiente.
  - Campana por serie (apagada por defecto, serie a serie) en la ficha y en la lista; interruptor general y hora en Ajustes → Series y películas; comprobación diaria con TMDB en la app (sin servidor; en la web, sin avisos).
  - **Silo (T4)**: TMDB y Trakt sí tienen fecha (TMDB: «prevista» 8-jul-2027 en la temporada; Trakt: 9-jul-2027 03:00, hora de España). El episodio de `next_episode_to_air` viene sin `air_date`; **usar la fecha de la temporada** (`/tv/{id}/season/{n}`) como alternativa y, si tampoco, Trakt. Marcar en el calendario como «prevista».
  - Aun así, series realmente sin fecha: apartado «Sin fecha» y aviso cuando aparezca.
  - **Carátula de cada temporada** (TMDB `seasons[].poster_path`) en la ficha de la serie y en la lista de temporadas, con la de la serie como respaldo. Hoy no se usa.
  - Opcional: Trakt (`/calendars/my/shows`) como segunda fuente de fechas. («Simular» era «similar»: no hay nada que aclarar.)
- [ ] **Gestos que faltan** (Daniel: van en la próxima versión; tabla aprobada): álbumes y playlists en lista (← a continuación · → quitar la descarga), series y películas ya vistas (← «Volver a ver»), reproductor (← siguiente · → anterior; bajar = cerrar), y «Deshacer» tras un gesto (hoy el mismo gesto lo revierte). La fecha de «Vista» por gesto es siempre hoy.
- [ ] **Pantalla «Mementos»** (diario unido de la fase 3: línea de tiempo con todo lo visto y escuchado). Hoy solo icono + «próximamente»; Daniel aún no ha definido qué lleva.
- [ ] «Tu año en Mementos»: solo idea futura.

## Sin confirmar contra servicios reales
- Trakt: flujo PKCE y progreso por serie a escala (429). Series dejadas (`POST /users/hidden/dropped`): **confirmado por Daniel el 20-dic-2026**.
- Navidrome 0.65: la carátula de playlist transparente sí funciona (confirmado el 19-dic).

## Si algo falla, lo más probable
- Ocultar «dejada» en Trakt; «Traer ahora» con muchas páginas (límite 429); el marcado de estreno por capítulo en series largas (muchas llamadas a TMDB).

## Ideas y futuro (sin fecha, solo cuando Daniel lo pida)
- **Libros**: sección aún «próximamente»; llevará corazón (`liked`) y vista de corazones como Series y Películas.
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

