# Pendientes (al 26-dic-2026, tras la 0.38.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.38.0 instalada y comprobada por Daniel (26-dic): móvil y web, correcto. **Android Auto, sin confirmar.**
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto (para la siguiente versión; no generar hasta que Daniel diga «genera»)
- [ ] **Etiquetas HTML a la vista en las notas (Daniel, 26-dic):** en «Nadie Sabe Nada» 14x17 sale un `<span style=…>` con texto base64 y barra horizontal; los enlaces/notas salen mal. Causa probable (sin confirmar con el feed): HTML escapado dentro de la descripción; `htmlToText` (`server/src/feed.ts`) quita etiquetas y después deshace las entidades. Arreglar en servidor y app, limpiar también las notas ya guardadas y que nada se salga de ancho.
- [ ] **Chinchetas del corcho (Daniel, 26-dic):** la cabeza sale recta y la aguja, inclinada. Inclinar la chincheta entera para que cabeza y aguja vayan en el mismo eje (`Chincheta` en `Diario.tsx`), app y web. Y **no todas igual**: cada chincheta inclinada hacia un lado distinto (fija según su sitio, para que no cambie al redibujar).
- [ ] **Nota del día en dos líneas (Daniel, 26-dic):** sin barra de desplazamiento. Limitar lo que se puede escribir (unas 70 letras, un salto de línea como mucho) y ajustar letra o papel para que quepa en dos líneas en móvil y web. Las notas ya escritas más largas no se recortan: se ven enteras y sin barra.
- [ ] **Polaroids de playlist que salen mal (Daniel, 26-dic):** algunas composiciones no salen bien a la primera; tuvo que volver a entrar y refrescar la página (web). Sin diagnosticar: mirar si se dibuja antes de que carguen las portadas o si falla alguna y no se reintenta. Revisar también la app y la imagen que se sube a Navidrome.
- [ ] **Texto en las polaroids (Daniel, 26-dic), app y web:** aprovechar el margen de abajo con el nombre de la canción y/o el artista. Propuesta: canción y, debajo, artista, escritos a mano (Caveat), recortados si no caben; en las miniaturas de las listas, sin texto (no se leería). También en la imagen que se sube a Navidrome.

**Camino a la 1.0 (Daniel, 25-dic):** falta dar por bueno Android Auto.

**Por comprobar:**
- [ ] **Android Auto (0.37.0)**: cuatro pestañas y sus iconos; la cola que no suena se ve; tocar en ella la pone y guarda la otra; no sale «Episodio siguiente»; botón con nota o micrófono; al pasar de una a otra sigue en su punto; sin nada en la otra cola no sale el botón.
- [ ] **Series dejadas y Trakt** (0.33.0): probar la próxima vez que Daniel deje una serie y mirar en Ajustes → Trakt lo que contesta.
- [ ] Spotify: probar con el fichero real de Daniel. **Esperar a que él avise; no recordárselo.**

## Ideas y futuro (sin fecha, solo cuando Daniel lo pida)
- Estadísticas unidas con el origen de cada escucha.
- Minirreproductor web como ventana propia con el audio (aparcado).
- Subir Media3 y Compose (piden AGP 9.1: versión propia); hoy Media3 1.9.5, BOM 2026.06.01, Glance 1.1.1.

- **Tu año en Mementos** (resumen anual): de podcasts, música, series, películas…, **por separado y todo junto**. Se calcula con las fechas del diario (por eso conviene guardar cada escucha de música con su fecha cuanto antes).

## Aparcado / descartado
- **App de Windows** propia: descartada (25-dic); la web se instala como app desde Edge o Chrome (también en Mac).
- **Alexa** (skill para pedir música y podcasts): olvidada por Daniel (25-dic).
- Descartados el 20-dic-2026: botón «+1 capítulo» en la lista de series (no se ven series en Mementos); notificaciones de episodios nuevos (se usa Novedades + contador de nuevos).
- Episodio «Exceso en la cadena de subcontratación» de «Están locos estos romanos» que no suena en la web (en la app sí): aparcado por Daniel.
- Descartados: nivelar volumen, saltar silencios, velocidad por podcast, capítulos incrustados en MP3, escribir etiquetas en archivos de música / carpeta de música / MusicBrainz (no volver a proponerlo).
- Música suelta del móvil **como fondo del vídeo** de Mementos: descartada (24-dic).
- Contacto de la landing: `mementos@dagarin.com`.

## Antes de publicar en Google Play (Daniel quiere publicarla; revisado el 22-dic-2026)
- [x] «Certificado propio» por huella (0.26.0).
- [ ] `targetSdk`/`compileSdk` 36 (ahora 35); probablemente haya que subir AGP.
- [ ] Generar `.aab` además de la APK.
- [ ] Política de privacidad en una web pública y formulario de «Seguridad de los datos».
- [ ] Atribución de TMDB en la app (logo y aviso); app gratis y sin anuncios (si no, acuerdo comercial con TMDB).
- [ ] Cuenta de desarrollador: si es personal y nueva, prueba cerrada con 12 personas durante 14 días antes de publicar.
- Sincronización: sin registro de cuentas en la app (así no se exige borrado de cuenta); recomendar HTTPS.

