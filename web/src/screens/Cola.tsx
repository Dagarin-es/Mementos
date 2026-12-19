import { ColaVista } from "./Music";

/** Podcasts → En cola: la cola de episodios (la de música está en Música). */
export function ColaPage() {
  return (
    <div>
      <div className="toolbar"><h1 className="large-title">En cola</h1></div>
      <ColaVista musica={false} />
    </div>
  );
}
