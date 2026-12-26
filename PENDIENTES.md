# Pendientes (al 26-dic-2026, tras la 0.39.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.39.0 generada (26-dic): **sin probar en el móvil**. La 0.38.0, comprobada en móvil y web; Android Auto, sin confirmar.
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto
(No generar versión hasta que Daniel diga «genera».)

- [ ] **Ficha de podcast: «A la cola»** (Daniel, 26-dic). Interruptor junto a «Ocultar escuchados» y «En Novedades»: los episodios nuevos de ese podcast entran solos al final de la cola. App y web. Debe sincronizarse y entrar en la copia como «En Novedades». **Decidido:** va aparte de «En Novedades» (sustituye a «todo lo de Novedades entra en la cola»), apagado al empezar.
- [ ] **Fallo: lo nuevo sale en Novedades pero no entra en la cola** (Daniel, 26-dic). Causa sin confirmar. Visto en el código: la web solo lo añade al abrir Novedades; la app depende de que el reproductor esté listo. Al hacer «A la cola», apuntar lo nuevo al actualizar los feeds, sin depender de pantallas ni del reproductor.
- [ ] **Carátula del episodio → su podcast** (Daniel, 26-dic): al pulsarla en el reproductor o en la vista del episodio. App y web.

**Camino a la 1.0 (Daniel, 25-dic):** falta dar por bueno Android Auto.

**Por comprobar:**
- [ ] **0.39.0:** la app entera en Android 16 (abrir, reproducir, notificación, widget, descargas, «atrás»); notas de «Nadie Sabe Nada» 14x17; chinchetas; nota del día en dos líneas; polaroids con texto y su subida a Navidrome.
- [ ] **Android Auto (0.37.0)**: cuatro pestañas y sus iconos; la cola que no suena se ve; tocar en ella la pone y guarda la otra; no sale «Episodio siguiente»; botón con nota o micrófono; al pasar de una a otra sigue en su punto; sin nada en la otra cola no sale el botón.
- [ ] Spotify: probar con el fichero real de Daniel. **Esperar a que él avise; no recordárselo.**

## Aparcado / descartado
- Descartado el 26-dic-2026 todo lo que estaba «sin fecha»: estadísticas unidas con el origen de cada escucha, minirreproductor web en ventana propia y «Tu año en Mementos». No volver a proponerlo.
- **App de Windows** propia: descartada (25-dic); la web se instala como app desde Edge o Chrome (también en Mac).
- **Alexa** (skill para pedir música y podcasts): olvidada por Daniel (25-dic).
- Descartados el 20-dic-2026: botón «+1 capítulo» en la lista de series (no se ven series en Mementos); notificaciones de episodios nuevos (se usa Novedades + contador de nuevos).
- Episodio «Exceso en la cadena de subcontratación» de «Están locos estos romanos» que no suena en la web (en la app sí): aparcado por Daniel.
- Descartados: nivelar volumen, saltar silencios, velocidad por podcast, capítulos incrustados en MP3, escribir etiquetas en archivos de música / carpeta de música / MusicBrainz (no volver a proponerlo).
- Música suelta del móvil **como fondo del vídeo** de Mementos: descartada (24-dic).
- Contacto de la landing: `mementos@dagarin.com`.

## Antes de publicar en Google Play (Daniel quiere publicarla; revisado el 22-dic-2026)
- [x] «Certificado propio» por huella (0.26.0).
- [x] `targetSdk`/`compileSdk` 36 (0.39.0, con AGP 8.13.2).
- [ ] Generar `.aab` además de la APK.
- [ ] Política de privacidad en una web pública y formulario de «Seguridad de los datos».
- [ ] Atribución de TMDB en la app (logo y aviso); app gratis y sin anuncios (si no, acuerdo comercial con TMDB).
- [ ] Cuenta de desarrollador: si es personal y nueva, prueba cerrada con 12 personas durante 14 días antes de publicar.
- Sincronización: sin registro de cuentas en la app (así no se exige borrado de cuenta); recomendar HTTPS.

