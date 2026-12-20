import { ColaVista } from "./Music";

/** Podcasts → En cola: la cola de episodios (la de música está en Música). */
export function ColaPage() {
  return (
    <div>
      <ColaVista musica={false} />
    </div>
  );
}
