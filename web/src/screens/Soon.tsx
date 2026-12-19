/** Secciones que llegarán más adelante (Música por Subsonic/OpenSubsonic; Series y Películas para el diario). */
const TEXTO: Record<string, string> = {
  Música: "Tu biblioteca de música por Subsonic/OpenSubsonic (la misma que lees con Symfonium), con su diario de escuchas.",
  Series: "El diario de lo que ves: historial y puntuaciones de series.",
  Películas: "El diario de lo que ves: historial y puntuaciones de películas.",
  Libros: "El diario de lo que lees: libros leídos y tus notas.",
};
export function Soon({ seccion, musicaConfigurada }: { seccion: string; musicaConfigurada?: boolean }) {
  if (seccion === "Música" && musicaConfigurada === false) {
    return (
      <div className="soon card">
        <h1>Música</h1>
        <h2>Falta configurar el servidor de música</h2>
        <p className="muted">Para usar la música hay que configurar tu servidor (Subsonic u OpenSubsonic, como Navidrome) en Ajustes → Música. Si no sabes cómo hacerlo, pronto te lo explicaremos.</p>
        <a className="primary pill-strong" href="#/ajustes/musica">Configurar el servidor</a>
      </div>
    );
  }
  if (seccion === "Música" && musicaConfigurada) {
    return (
      <div className="soon card">
        <h1>Música</h1>
        <h2>Servidor configurado</h2>
        <p className="muted">Puedes probar la conexión en Ajustes → Música. </p>
        <a className="glass-btn glass pill" href="#/ajustes/musica">Ajustes de música</a>
      </div>
    );
  }
  return (
    <div className="soon card">
      <h1>{seccion}</h1>
      <p className="muted">Próximamente. {TEXTO[seccion]}</p>
    </div>
  );
}
