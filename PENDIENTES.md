# Pendientes (al 26-dic-2026, tras la 0.39.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.39.0 probada en móvil (26-dic); fallan las notas del podcast en la web. Android Auto probado (28-dic): todo correcto menos pasar de música a pódcast mientras suena.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
(No generar versión hasta que Daniel diga «genera».)

**La próxima es la 1.0 (Daniel, 28-dic):** entra todo lo de «Abierto» y lo de «Antes de publicar en Google Play» (app y lo que se prepara fuera).

- [ ] **Ajustes → General → Varios → sección «Android Auto»** (Daniel, 28-dic; va en la 1.0, solo app).
  - «Carátula en el coche»: **Adaptada** (la actual, `CaratulaCoche.kt`) o **Completa** (la portada original), con una muestra de cada una al lado.
  - **«Al arrancar solo en el coche»** (decidido): lo último / pódcast / música. Es lo que arranca cuando Android Auto tiene activada su reanudación automática. Solo en el coche; si la cola elegida está vacía, lo último.
  - **Saltos de los pódcast** en el coche (decidido): elegir los segundos atrás y adelante (hoy 10 y 30).
  - **Álbumes en mosaico o en lista** (decidido).
- [ ] **Las carátulas de la cola cargan algo lentas** (Daniel, 28-dic). Solo pasa en el coche (en el móvil bien). Causa probable en el coche: las filas llevan la dirección de la imagen original, a tamaño completo; servir miniaturas guardadas.
- [ ] **Android Auto: pasar de música a pódcast con la música sonando** (Daniel, 28-dic). Con la música en pausa sí va. Dos cosas:
  - El botón de alternar (micrófono) sale pero no hace nada. Causa sin encontrar leyendo el código: reproducirlo y apuntarlo en Diagnóstico.
  - Elegir un pódcast no hace nada a la vista. Causa vista: es la regla actual (`onSetMediaItems`, `PlaybackService.kt`): sonando música, el episodio solo se añade a la cola de pódcast. Arreglo **decidido** (Daniel, 28-dic): en el coche, elegir algo del otro tipo suena al momento y la música se guarda en su punto (igual de pódcast a música); dentro del mismo tipo, como ahora.
- [ ] **Tarjeta final del vídeo de Mementos: dirección nueva** (Daniel, 27-dic): donde pone «dagarin.es/mementos» debe poner **«dagalab.es/mementos»** (`web/src/mementos/video.ts`; después `npm run build:app -w web`). Vale para app y web.
- [ ] **Fallo: lo que entra en Novedades tiene que entrar en la cola** (Daniel, 26-dic). Con esto **no quiere el interruptor «A la cola»**: sigue valiendo «todo lo de Novedades va a la cola». Diagnóstico de su móvil (26-dic 20:55): «Novedades 1, nuevas 0, en la cola había 1», o sea, dado por visto sin estar en la cola; causa sin confirmar. Arreglo: apuntar lo nuevo al actualizar los feeds; no darlo por hecho hasta comprobar que está en la cola (también tras restaurarla o recibir la de la web); en la web, sin necesidad de abrir Novedades; lo que él quite de la cola no vuelve; al instalar, meter una vez lo que ya esté en Novedades y falte.
- [ ] **Carátula del episodio → su podcast** (Daniel, 26-dic): al pulsarla en el reproductor o en la vista del episodio. App y web.
- [ ] **Carátulas de lo importado de Spotify** (Daniel, 27-dic): faltan muchas, también de canciones que tiene en su biblioteca (p. ej. «Theme From Shaft - Remastered 2009», Isaac Hayes, disco «Shaft»). Causa vista en el código (`caratulas`/`datos` en `mementos.ts` y `MementosDatos.kt`): se busca solo por disco exacto, solo los 80 discos más oídos del periodo y con tope de consultas a Apple (18 en el resumen, 6 en el calendario); su historial tiene unos 10.000 discos. Arreglo (app y web): cruzar primero **por canción** (artista + título sin «- Remastered…», «(feat. …)») contra un índice de toda su biblioteca (y la música del móvil); luego por disco; Apple solo para lo que se está viendo, a poco ritmo y guardándolo.
- [ ] **Mementos, ficha «Tu estantería»** (Daniel, 27-dic): los títulos de los lomos salen cortados por arriba y por abajo. Si no caben, en dos líneas y con la letra ajustada al hueco (discos, series y el resto de baldas). App y web (`npm run build:app -w web`), y que salga bien en la foto y el vídeo.
- [ ] **Widget «En cola»** (Daniel, 26-dic):
  - Icono de Mementos arriba a la izquierda, en la barra de título; al pulsarlo abre la app en la cola.
  - Barra de título más grande y, en general, todas las letras.
  - A la derecha de la barra, un icono que diga si es el de podcasts o el de música.
  - **Segundo widget igual para la cola de música.**
  - Fallo: el play/pausa sobre la carátula no cambia de icono (sí reproduce y pausa). Causa probable: `provideGlance` lee el estado fuera de `provideContent` y Glance no lo relee; leerlo dentro (observable).
- [ ] **Botón «Copiar» en Ajustes → General → Varios → Diagnóstico** (Daniel, 26-dic).
- [ ] **Notas de «Nadie Sabe Nada» mal solo en la web** (Daniel, 26-dic; en la app bien). **Causa confirmada** con el feed: la SER corta la descripción a unos 5.000 caracteres, a mitad de una etiqueta, y `htmlToText` deja ese trozo sin cerrar. Arreglo: quitar la etiqueta sin terminar del final en `server/src/feed.ts` y en `limpiarNotas` (lo ya guardado). Probado sobre los 525 episodios: de 70 con restos a 0 con `/<\/?[a-z][a-z0-9]{0,11}(?:\s+[a-z-]+\s*=[^<>]*)?$|<\/?$/i`.

**Camino a la 1.0 (Daniel, 25-dic):** falta dar por bueno Android Auto; solo queda el paso de música a pódcast.

**Por comprobar:**
- [x] **0.39.0** probada (26-dic): todo correcto menos las notas del podcast en la web.
- [x] **Android Auto** probado en el coche (28-dic): pestañas, colas, botón de alternar, barra, carátulas y reanudar, correcto. Falla solo lo apuntado en Abierto.
- [x] **Spotify**: importado con el historial real (27-dic); faltan carátulas (ver Abierto).

## Aparcado / descartado
- Descartado el 26-dic-2026 todo lo que estaba «sin fecha»: estadísticas unidas con el origen de cada escucha, minirreproductor web en ventana propia y «Tu año en Mementos». No volver a proponerlo.
- **App de Windows** propia: descartada (25-dic); la web se instala como app desde Edge o Chrome (también en Mac).
- **Alexa** (skill para pedir música y podcasts): olvidada por Daniel (25-dic).
- Descartados el 20-dic-2026: botón «+1 capítulo» en la lista de series (no se ven series en Mementos); notificaciones de episodios nuevos (se usa Novedades + contador de nuevos).
- Episodio «Exceso en la cadena de subcontratación» de «Están locos estos romanos» que no suena en la web (en la app sí): aparcado por Daniel.
- Descartados: nivelar volumen, saltar silencios, velocidad por podcast, capítulos incrustados en MP3, escribir etiquetas en archivos de música / carpeta de música / MusicBrainz (no volver a proponerlo).
- Música suelta del móvil **como fondo del vídeo** de Mementos: descartada (24-dic).
- Contacto de la landing: `mementos@dagalab.es`.

## Antes de publicar en Google Play (revisado el 28-dic-2026; Daniel: 1.0 con lo de Android Auto y enviarla)
Hecho: `targetSdk`/`compileSdk` 36, certificado propio por huella, librerías nativas alineadas a 16 KB, sin cuentas en la app.

**En la app (para la 1.0):**
- [ ] **Órdenes de voz en el coche** (requisito VC-1 de Android Auto; no hay nada hecho): «pon X en Mementos» (`searchQuery` en `onSetMediaItems`, «pon Mementos» a secas reanuda, `MEDIA_PLAY_FROM_SEARCH`) y búsqueda (`onSearch`/`onGetSearchResult`).
- [ ] Atribución de TMDB (logo y aviso).
- [ ] Enlace a la política de privacidad dentro de la app.
- [ ] Generar `.aab` en GitHub Actions además de la APK.

**Fuera de la app (lo preparo yo):**
- [ ] Política de privacidad en dagalab.es/mementos y respuestas de «Seguridad de los datos» (incluye que se permite HTTP sin cifrar).
- [ ] Ficha de la tienda: textos, icono 512, gráfico 1024x500 y capturas de móvil con datos inventados.
- [ ] Textos y guion del vídeo de los servicios en primer plano (`mediaPlayback` y `dataSync`).

**Daniel en Play Console:**
- [ ] Cuenta de desarrollador verificada. Si es personal y nueva: prueba cerrada con 12 personas durante 14 días.
- [ ] Al subir la primera vez, elegir **usar la clave de firma actual** (no la que genera Google), para que la app instalada se pueda actualizar encima.
- [ ] Declarar servicios en primer plano (con vídeo), clasificación de contenido, público objetivo, anuncios (no) y activar Android Auto en «Factores de forma».
- App gratis y sin anuncios (si no, acuerdo comercial con TMDB). Recomendar HTTPS para los servidores propios.
