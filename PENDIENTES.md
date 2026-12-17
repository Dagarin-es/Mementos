# Pendientes

## Borrador 0.1 (hecho)
- Feeds RSS, episodios con carátula propia, capítulos JSON con imagen, descargas, reproductor, Android Auto, 5 iconos.

## Probar en el móvil y en el coche (lo primero)
- [ ] Instalar la APK, añadir 2-3 feeds reales, comprobar carátulas por episodio y capítulos.
- [ ] Android Auto (modo desarrollador → orígenes desconocidos): árbol de podcasts/episodios y carátulas.
- [ ] Cambio de icono en Ajustes (cada lanzador lo refresca a su ritmo).

## Siguiente (propuestas, orden por decidir)
- [ ] Capítulos incrustados en el MP3 (ID3 CHAP) con su imagen, además de los de JSON.
- [ ] La carátula del capítulo también en la notificación y en Android Auto al cambiar de capítulo.
- [ ] Descarga automática de los episodios nuevos (por podcast) y limpieza de los ya escuchados.
- [ ] Importar suscripciones desde un archivo OPML (p. ej. el que exporta Pocket Casts: Perfil → Ajustes → Importar y exportar) y exportarlas también a OPML. **Pedido por Daniel, prioritario.**
- [ ] Varias listas de podcasts con nombre: crear y borrar listas, y añadir o quitar podcasts de cada una. **Pedido por Daniel.**
- [ ] Temporizador de apagado, saltar silencios, velocidad por podcast.
- [ ] Marcar escuchado/no escuchado a mano, cola propia, orden de reproducción configurable.
- [ ] Icono monocromo (iconos temáticos de Android 13+) y tema claro/oscuro a elegir.

## Fases grandes
1. **Servidor + web** (Docker, estilo Agendario): sincroniza suscripciones y posiciones; proxy de feeds; reproductor web.
2. **Música**: biblioteca Subsonic/OpenSubsonic en la app y en la web.
3. **Diario de escuchas**: historial, puntuaciones, y quizá series/películas.
4. **Windows**: la web empaquetada (o PWA instalable).
