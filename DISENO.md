# Guía de diseño de Mementos (estilo de Agendario, «Liquid Glass»)

Copiada y adaptada de Agendario (`apps/web/src/glass.css`, `app.css`, `dark.css`) para no tener que leer aquel repo en cada versión.
**Manda este fichero**: si cambia el estilo, se cambia aquí y en el código (web: `web/src/styles.css`; app: `ui/Theme.kt` y `ui/Components.kt`).

## Principios
- **El cristal es solo para los controles**: menú inferior, cabecera, pestañas internas (control segmentado), botones redondos, menús, reproductor mini.
- **Las listas y tarjetas son opacas** (que se lean bien): esquinas de 22 px/dp, sin borde en claro (sombra muy suave), borde fino en oscuro.
- Detrás de todo, un **ambiente de color muy suave** (degradados radiales) para que el cristal tenga algo que reflejar:
  acento arriba a la izquierda (~20 %), rosa `#EC4899` abajo a la derecha (~12 %), ámbar `#FBBF24` abajo a la izquierda (~12 %).
- **Acento = color del icono elegido** (Ajustes → Icono). Va en: botones de reproducir, lo elegido (pestaña, ficha, sección), contadores, barra de progreso.
- Todo redondeado: botones en píldora (radio 999), mínimo táctil 40–44 px; campos de texto de 44–48 px.
- Textos en castellano; títulos grandes de pantalla (34 px web / 32 sp app, negrita, `letter-spacing -0.02em`).

## Letra
`"Google Sans", Roboto, system-ui, sans-serif` (en Android, la del sistema = Roboto). Pesos: 600 en botones y etiquetas, 700 en lo elegido y títulos.

## Colores base
| | Claro | Oscuro |
|---|---|---|
| Fondo | `#F4F6FB` | `#0B1020` |
| Tarjeta (superficie) | `#FFFFFF` | `#151B2E` |
| Superficie 2 | `#EEF1F8` | `#1E2640` |
| Texto | `#0F172A` | `#F1F5F9` |
| Texto suave | `#64748B` | `#94A3B8` |
| Borde | `#E2E8F0` | `#263049` |
| Error | `#DC2626` | `#F87171` |

Modo: **Sistema / Claro / Oscuro** (Ajustes → Apariencia). Web: clase `dark` en `<html>`; app: `Ajustes.modo`.

## Acento por icono
| Icono | Claro (fondo · tinta) | Oscuro (fondo · tinta) |
|---|---|---|
| 2 Ámbar (por defecto) | `#F0B33C` · `#1D1B16` (texto `#8A5A00`) | `#F0B33C` · `#1D1B16` (texto `#F5C563`) |
| 1 Verde | `#1F5F5B` · blanco | `#5FB3AA` · `#04201E` |
| 2A Oscuro | `#1B1B1F` · blanco | `#F3EBDD` · `#1B1B1F` |
| 2B Ciruela | `#7A3E5C` · blanco | `#C77DA0` · `#1B0D14` |
| 2C Índigo | `#4338CA` · blanco | `#818CF8` · `#0B0A2A` |

Web: `html[data-icono="…"]` en `styles.css`. App: `ACENTOS` en `Theme.kt` (por alias del lanzador).

## Cristal (valores de Agendario)
| | Claro | Oscuro |
|---|---|---|
| Tinte | `rgb(255 255 255 / .26–.42)` (app .72, sin desenfoque real) | `rgb(38 42 66 / .38–.45)` (app .82) |
| Canto (borde 1 px) | blanco 100 % | blanco 14 % |
| Brillo interior | blanco 95 % | blanco 30 % |
| Reflejo (degradado 155°) | blanco 70 % → transparente → 30 % | blanco 10 % |
| Línea exterior | `rgb(30 41 59 / .18)` | negro 45 % |
| Sombra | `0 10px 30px rgb(30 27 75 / .18–.26)` | negro 55 % |
| Desenfoque (solo web) | `blur(14px) saturate(2.2) brightness(1.03)` | `blur(18px) saturate(1.9) brightness(1.08)` |
| Elegido dentro del cristal | blanco 85 % | blanco 14 % |

## Piezas
- **Menú inferior** (`.dock` / `Dock`): píldora de cristal de 64 de alto, máx. 520 de ancho, márgenes de 12; secciones Podcasts · Música · Series · Películas;
  icono 24 + etiqueta 11 px; la elegida con fondo acento al 18 % y texto del acento; contador del acento en la esquina del icono.
- **Cabecera**: web, píldora de cristal pegada arriba (`.webbar`) con marca a la izquierda y botón redondo de Ajustes; app, sin barra: solo botones redondos de cristal de 44.
- **Pestañas internas** (`.segmented` / `Segmented`): cristal con 3 px de relleno; cada pestaña de 38–40 de alto; la elegida en «elegido dentro del cristal», negrita y color del acento.
- **Fichas de filtro** (`.chip` / `CountChip`): píldora de 36; elegida = fondo acento y tinta; el contador invierte colores.
- **Contador** (`.count` / `CountBadge`): píldora del acento, 11–12 px negrita, «99+» si pasa de 99.
- **Botón de reproducir** (`.play-sm`, `.player .play` / `PlayButton`): círculo del acento con sombra del acento; 38–40 en listas, 44 en el mini, 54–72 en el reproductor.
- **Ventanas** (`.modal`): esquinas 26, fondo opaco, velo `rgb(12 10 40 / .35)` con desenfoque de 3 px.
- **Listas de episodios**: una tarjeta opaca con filas separadas por línea fina; la que suena, con el acento al 10 %.
- **Diálogos** (`ConfirmHost`/`confirmar()` en web; `AppDialog`/`ConfirmDialog` en la app): nunca el `confirm()` del navegador ni el AlertDialog de Material.
  Tarjeta de esquinas 26–28 con canto de cristal, título centrado, botones en píldora a lo ancho (Cancelar de cristal; aceptar del acento, o rojo si borra).
- **Carátula de cristal** (`GlassCover`): marco de cristal de 8 px/dp, carátula de esquinas 18–20 y reflejo en diagonal; detrás, la carátula muy difuminada como ambiente.
- **Botonera** (`.action-pill` / `ActionPill`): píldora de cristal como el menú de Agendario; en el móvil, icono encima y etiqueta debajo. Lo que borra, en rojo.
- **Interruptores** (`.act.toggle` / `TogglePill`): encendido = «elegido dentro del cristal», color del acento y un punto de luz del acento; apagado, punto gris.
- **Reproductor de cristal** (0.10, `GlassCoverFill`, `GlassSlider`, `GlassCircleButton`; web `.np-frame`): carátula grande con marco de cristal; barra de progreso en píldora de cristal con relleno del acento y tirador blanco; corazón y dormir en círculos de cristal; cápsula de cristal con anterior / play del acento / siguiente; fila segmentada de cristal (velocidad, Info, CC, Cola).
- **CC** (`CcBadge` / `.cc-badge`): recuadro pequeño con el acento junto a la fecha y duración del episodio que trae subtítulos.
- **Play con descarga** (`PlayButton(loading)` / `Descargando`): anillo que gira y flecha de descarga que baja y sube dentro del botón mientras se espera; sin movimiento si el sistema pide reducirlo.
- **Menú ⋮** (`MenuAjustes`): botón de cristal arriba a la derecha en todas las cabeceras, con «Ajustes» como mínimo. **Pestañas de Ajustes** (`Segmented` / `.segmented`): General, Podcasts, Música.
- **Subtítulos del reproductor** (`TranscriptPanel` / `.np-subs`): tarjeta de cristal con altura fija (300), línea que suena con el acento y fondo suave; se desplaza solo la caja.


## Música (0.11)
- **Carátula de playlist «Montón»** (`PortadaLista` en app y web): marco de cristal con reflejo; dentro hasta 4 polaroids (blanco cálido, borde de 6 % y pie de 20 %, sombra suave) de 56 % del lado, giradas −9°, 7°, 4° y −5° y colocadas en esquinas distintas; la primera al fondo y la última encima. Con una sola portada, una polaroid centrada a −4°. Fondo: acento muy suave.
- Álbumes, artistas y playlists: mosaico (`GlassTile` / `.tile`) o lista (miniatura de 56 + título + subtítulo), mismo botón de vista que los podcasts.
- Menú de cola (⋮): Reproducir ahora · a continuación · al final · entremezclar.
- Reproductor: botones de 48 dp (como el corazón); en canciones se ocultan corazón, Info, CC, capítulos y notas.

## Música, 0.12
- Menú ⋮ de canción/álbum/playlist: reproducir ahora / a continuación / al final / entremezclar, añadir a una playlist, descargar al móvil, y en canciones Información.
- Edición de playlist: botón de texto «Editar playlist» bajo los botones de la cabecera; en cada fila flechas ↑ ↓ y ✕ en lugar del menú. Descargas: pantalla de lista simple con papelera por grupo.
- Android Auto: raíz con dos carpetas, «Podcasts» (icono índigo con micrófono) y «Música» (icono verde azulado con nota).
