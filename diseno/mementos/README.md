# Pantalla «Mementos»: diseño (decidido el 22-dic-2026, programada en la 0.26.0, ampliada en la 0.27.0)

Resumen tipo «Wrapped» de lo visto, escuchado y leído. En **la app y la web**, con las mismas cifras (con la sincronización activada). Código: `web/src/mementos/`.
Las fichas 51 («páginas») y 52 («temas» de los podcasts) usan las páginas de Google Books u Open Library y la categoría que declara cada feed; solo salen si hay dato.
Maquetas (datos de ejemplo): https://claude.ai/artifact/EhVrqrE96e4npLpBP1TnWc · copia de los fuentes en esta carpeta (`*.dc.html`).

## Elegir
- Casillas: Series, Películas, Podcasts, Música, Libros (`Main`).
- Semana, mes, año o fechas a medida. Por defecto el mes anterior; en diciembre, el año en curso.

## Variedad: se encadenan 4–5 pantallas cada vez
Una plantilla por bloque, en este orden, sin repetir la de la vez anterior. Todas se guardan.

| Bloque | Plantillas |
|---|---|
| Portada | Mesa, Revista, Fotomaton, Cartel, Postal, Corcho, Marquesina |
| Cifras | Cifras, Mosaico (solo año), Estanteria, Podio, Marcador, Anillos, Etiqueta, Carrera, Equivale, Cromos |
| Fechas | Cuerda, Entradas, Cielo, Metro, Calendario, Cuaderno, Negativos, Chat, Extremos |
| Curiosidad | Vuelta, Periodico, Adivina, Fichero, Enciclopedia, Postits, Titular, Duelo |
| Cierre | Cajon, Ticket, Casete, Carta, Diploma, Pasaporte |

- Periodo corto (semana): 3 pantallas (portada, cifras, cierre).
- Si un bloque no tiene datos suficientes, se salta.
- «Compartir como imagen»: imagen larga con las fichas que se están viendo y el encabezado «Los Mementos de <usuario>».
- Anécdotas de la Wikipedia en castellano (sin IA).
- Color: tonos derivados del acento elegido. Con el acento 2A (sin color) hará falta un tono de respaldo.

## Datos: cómo se resuelve cada hueco
- **Géneros y duración de series y películas**: se piden a TMDB por `tmdbId` (una vez) y se guardan en el diario. Reparto, igual.
- **Música anterior a la 0.19.0**: Navidrome guarda cada reproducción desde la 0.59 y desde la 0.64 la da en `GET /api/scrobble` (API propia, con el inicio de sesión `/auth/login`; devuelve id de canción y hora). Se importa y se cruza con `music_listens` sin duplicar. No da minutos escuchados: se usa la duración de la canción. **Sin probar contra su instancia** (0.65).
- **Podcasts**: solo hay datos desde que existe Mementos (17-dic-2026). El resumen de 2026 lo dirá («desde el 17 de diciembre»).
- **Serie marcada entera**: los capítulos cuya fecha es la de estreno **no cuentan** en fechas destacadas ni en los totales del periodo (no es cuando se vieron). En adelante, marcar en el dato que la fecha es «de estreno»; para lo ya guardado, comparar con TMDB.
- **Libros sin fecha** (Calibre-Web): no cuentan en el periodo; una tarjeta dice cuántos hay y permite ponérsela. Nunca se pone sola.
- **Páginas de libros**: Google Books / Open Library; si no hay, no se enseña.
- **Género musical**: campo `genre` de Subsonic. **De podcasts**: categoría del feed.

## Curiosidades
Calculadas con lo propio (récord de un día, rachas, día de la semana, nota media, «hace un año», actor que más se repite), cifras de TMDB y, para anécdotas, Wikipedia citando la fuente. **Sin IA** que las redacte. Si no hay nada fiable de un título, no se enseña.
