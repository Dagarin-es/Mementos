/** Secciones que llegarán más adelante (Música por Subsonic/OpenSubsonic; Series y Películas para el diario). */
const TEXTO: Record<string, string> = {
  Música: "Tu biblioteca de música por Subsonic/OpenSubsonic (la misma que lees con Symfonium), con su diario de escuchas.",
  Series: "El diario de lo que ves: historial y puntuaciones de series.",
  Películas: "El diario de lo que ves: historial y puntuaciones de películas.",
};
export function Soon({ seccion }: { seccion: string }) {
  return (
    <div className="soon card">
      <h1>{seccion}</h1>
      <p className="muted">Próximamente. {TEXTO[seccion]}</p>
    </div>
  );
}
