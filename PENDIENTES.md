# Pendientes (al 26-dic-2026, tras la 0.37.0)

Lo ya hecho está en `CHANGELOG.md` y las decisiones en `CLAUDE.md`. Aquí solo lo abierto.

## Estado
- 0.37.0 generada e instalada (26-dic). Daniel ha dado por bueno todo lo del móvil (0.36.0 y 0.37.0) y Android Auto de la 0.35.0, salvo lo de abajo. **Android Auto de la 0.37.0, sin probar.**
- Al empezar el chat: clonar `main`, leer `CLAUDE.md`, este fichero y `CONTEXTO-Mementos.md`, y avisar si hay Pull Request pendiente.

## Abierto (para la siguiente versión; no generar hasta que Daniel diga «genera»)
- [ ] **Animación mientras se preparan los resúmenes (Daniel, 26-dic):** abajo, el muñeco que saca cosas del baúl y las va poniendo en un corcho colgado en la pared (la carga a veces tarda). **Fondo transparente.** Parte de `web/src/mementos/Baul.tsx`.
- [ ] **Agenda sin selección de tipo (Daniel, 26-dic):** fuera los botones Todo / podcast / música / series / películas / libros; sale siempre todo. La selección se queda solo en el Resumen («¿qué quieres recordar?»).
- [ ] **La nota del día no llega a la web (Daniel, 26-dic):** posible causa, sin confirmar: al escribirla, la app no lanza ninguna sincronización y la nota espera a la siguiente.
- [ ] **Nota del día sin rótulo (Daniel, 26-dic):** quitar «Mi nota del día» y dejar solo «Apunta algo de este día…».
- [ ] **Web, botón «Cap. N» del reproductor (Daniel, 26-dic):** el texto se parte en dos líneas («Cap.» / «9») y se sale del círculo. Tiene que caber en una.
- [ ] **Botón Sincronizar de Series y Películas (Daniel, 26-dic), app y web:** que lo haga todo de una vez: sincronizar app ↔ web, traer de Jellyfin, traer de Trakt y subir a Trakt lo que falte (lógica de «Subir todo»: vistos, notas, pendientes y dejadas; nunca borra). Lo que no esté configurado se salta sin error. En la web, el botón usa las conexiones del servidor y no puede lanzar la sincronización desde el móvil. En Libros sigue importando de Calibre-Web.

**Camino a la 1.0 (Daniel, 25-dic):** el diario unificado ya está (0.36.0). Falta Android Auto y lo de arriba.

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

