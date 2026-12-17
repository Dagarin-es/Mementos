# Mementos

Reproductor de podcasts para Android (y, más adelante, de música y diario de escuchas), pensado para
quien se suscribe a los feeds que quiere y nada más: sin directorios, sin buscador, sin cuentas.

**Qué hace la versión 0.3:**
- Añades un podcast pegando la dirección de su feed RSS, o importas un OPML (el de Pocket Casts, AntennaPod…); también exporta a OPML.
- Listas de podcasts con nombre (crear, renombrar, borrar, añadir y quitar); en Android Auto salen como carpetas.
- Cada episodio con **su propia carátula** (la del episodio, no solo la del podcast).
- **Capítulos internos** (Podcasting 2.0) con su imagen: la portada cambia con el capítulo y puedes saltar a cualquiera.
- Descarga de episodios para escuchar sin conexión.
- Salto entre episodios, ±10 s / 30 s, velocidad, posición guardada.
- **Android Auto** (navegación podcasts → episodios, con carátulas).
- Cinco iconos a elegir en Ajustes (por defecto, el ámbar).

## Mementos web (desde la 0.3)
Servidor propio en Docker con la web para escuchar en el ordenador (mismos podcasts, listas, OPML, capítulos con imagen).
Instalación, actualización y acceso: [WEB.md](WEB.md). Cambios: [CHANGELOG.md](CHANGELOG.md).

## Puesta en marcha
No hace falta Android Studio: GitHub compila la APK (`.github/workflows/android.yml`).
1. Sube el código a `main`: el job «Android» ejecuta las pruebas y deja la APK como artefacto.
2. Para una versión: sube `versionName` en `app/build.gradle.kts` y súbelo a main → GitHub crea sola la Release `vX.Y.Z` con `Mementos-vX.Y.Z.apk` (también vale subir la etiqueta a mano).
3. Firma con tu clave: secretos `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`.

### Android Auto con una APK fuera de Play Store
En el móvil: Ajustes de Android Auto → tocar 10 veces en «Versión» → menú de desarrollador →
activar **«Orígenes desconocidos»**. Después Mementos aparece entre las apps multimedia del coche.

## Estructura
- `app/src/main/java/es/dagarin/mementos/data` — Room (con migraciones), lector de feeds RSS (`RssParser`), OPML (`Opml`), capítulos, repositorio.
- `.../playback` — `PlaybackService` (Media3 `MediaLibraryService`: app, notificación y Android Auto) y `PlayerHolder`.
- `.../work` — descargas y refresco periódico de feeds (WorkManager).
- `.../ui` — pantallas Compose (inicio, podcast, reproductor, ajustes) e iconos alternativos.
- `server/` y `web/` — Mementos web (servidor Node + SQLite y web React); `Dockerfile`, `compose.yaml`, `actualizar-mementos.sh`.
- `tools/gen_icons.py` — genera los cinco iconos (vectores) desde un solo sitio.

Licencia: por decidir.
