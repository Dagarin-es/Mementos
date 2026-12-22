# Pendientes (al 22-dic-2026, tras la 0.25.2)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.25.2 generada (cola que no quita nada, carátula del coche, teclado; zip). 0.25.1 (arreglo de Jellyfin; zip). 0.25.0 generada (zip + PDF). La 0.24.2 no existió: lo acumulado entró en la 0.25.0 junto con Jellyfin. Antes: 0.24.1 (zip + PDF de Android Auto). Daniel debe revisar la 0.24.0 en el móvil. **Android Auto: primera prueba hecha el 21-dic** (pestañas y carpetas de música); falta ver el resto.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
- [ ] **Probar la 0.25.2 en el móvil**: cola (Novedades solo añade; nada se borra; ver Ajustes → General → Diagnóstico si falla), carátula estrecha del coche, ventana de la ficha con teclado y «Guardar comentario»; y de la 0.25.1: Jellyfin (conectar, elegir usuario y bibliotecas, sincronizar; ver que lo visto entra con fecha, lo no visto como pendiente y que una segunda sincronización no inventa repeticiones), deshacer tras gestos, fecha al deslizar un libro a leído, hora de los avisos, En cola al tocar otro episodio, búsqueda de «Palacios en el aire», widget y Android Auto (En cola, iconos, título y carátula del coche). **Jellyfin sin probar contra un servidor real.**
- [ ] Bajar en el reproductor = cerrar (parte de «Deshacer», sin hacer). Android Auto «En cola» salta sin reordenar (la app y la web sí dejan lo anterior el primero).
- [ ] **Android Auto, tras la 0.24.1**: comprobar en el coche los iconos nuevos de las pestañas (siluetas) y de Playlists/Álbumes/Artistas; que carguen las carátulas de álbumes y playlists; y el resto del PDF de Android Auto (Novedades, Corazones, reproducción, capítulos, botones propios), que aún no se ha visto.
- [ ] **Revisar la 0.21.0 a la 0.24.0 en el móvil** (gestos, avisos de estreno, copia automática, descargas, calendario; y de la 0.22: Libros, Calibre-Web, vista previa, Capítulos, Novedades→En cola, búsqueda Fuera, widget de cola).
- [ ] **Sincronización app ↔ servidor** (va ANTES de la pantalla Mementos, para que app y web den las mismas cifras; Daniel: «ya mismo», 22-dic-2026). Reglas en CLAUDE.md: la primera vez manda la app, después gana el cambio más reciente. Las escuchas de música se suman sin duplicar.
- [ ] **Pantalla «Mementos»** (app y web; diseño decidido el 22-dic-2026, no generar hasta que Daniel diga «genera»). Todo en `diseno/mementos/README.md`: 14 maquetas guardadas, 4–5 encadenadas cada vez, compartir como imagen, y cómo resolver cada dato que falta.
- [ ] «Tu año en Mementos»: queda dentro de la pantalla Mementos (periodo = año).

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

## Antes de publicar en Google Play (Daniel quiere publicarla; revisado el 22-dic-2026)
- [ ] **«Certificado propio»** (`data/Subsonic.kt`): acepta cualquier certificado y Google rechaza eso. Cambiar por: mostrar la huella la primera vez, guardarla y aceptar solo esa. La sincronización no debe copiar el código actual.
- [ ] `targetSdk`/`compileSdk` 36 (ahora 35); probablemente haya que subir AGP.
- [ ] Generar `.aab` además de la APK.
- [ ] Política de privacidad en una web pública y formulario de «Seguridad de los datos».
- [ ] Atribución de TMDB en la app (logo y aviso); app gratis y sin anuncios (si no, acuerdo comercial con TMDB).
- [ ] Cuenta de desarrollador: si es personal y nueva, prueba cerrada con 12 personas durante 14 días antes de publicar.
- Sincronización: sin registro de cuentas en la app (así no se exige borrado de cuenta); recomendar HTTPS.

