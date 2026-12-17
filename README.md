# Mementos

Reproductor de podcasts para Android (y, más adelante, de música y diario de escuchas), pensado para
quien se suscribe a los feeds que quiere y nada más: sin directorios, sin buscador, sin cuentas.

**Qué hace el borrador 0.1:**
- Añades un podcast pegando la dirección de su feed RSS.
- Cada episodio con **su propia carátula** (la del episodio, no solo la del podcast).
- **Capítulos internos** (Podcasting 2.0) con su imagen: la portada cambia con el capítulo y puedes saltar a cualquiera.
- Descarga de episodios para escuchar sin conexión.
- Salto entre episodios, ±10 s / 30 s, velocidad, posición guardada.
- **Android Auto** (navegación podcasts → episodios, con carátulas).
- Cinco iconos a elegir en Ajustes (por defecto, el ámbar).

## Puesta en marcha
No hace falta Android Studio: GitHub compila la APK (`.github/workflows/android.yml`).
1. Sube el código a `main`: el job «Android» ejecuta las pruebas y deja la APK como artefacto.
2. Para una versión: `git tag v0.1.0 && git push origin v0.1.0` → Release con `Mementos-v0.1.0.apk`.
3. Firma con tu clave: secretos `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`.

### Android Auto con una APK fuera de Play Store
En el móvil: Ajustes de Android Auto → tocar 10 veces en «Versión» → menú de desarrollador →
activar **«Orígenes desconocidos»**. Después Mementos aparece entre las apps multimedia del coche.

## Estructura
- `app/src/main/java/es/dagarin/mementos/data` — Room, lector de feeds RSS (`RssParser`), capítulos, repositorio.
- `.../playback` — `PlaybackService` (Media3 `MediaLibraryService`: app, notificación y Android Auto) y `PlayerHolder`.
- `.../work` — descargas y refresco periódico de feeds (WorkManager).
- `.../ui` — pantallas Compose (inicio, podcast, reproductor, ajustes) e iconos alternativos.
- `tools/gen_icons.py` — genera los cinco iconos (vectores) desde un solo sitio.

Licencia: por decidir.
