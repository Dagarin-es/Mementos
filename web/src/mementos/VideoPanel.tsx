// El panel del vídeo: elegir canción (o silencio), avisar de los derechos, montarlo y compartirlo o guardarlo.
import { useEffect, useRef, useState, type CSSProperties, type RefObject } from "react";
import { createPortal } from "react-dom";
import { hacerVideo, type Hecho } from "./video";
import { Baul } from "./Baul";
import { enTuBiblioteca } from "./buscarCancion";

export interface CancionV { id: string; titulo: string; artista: string; caratula: string | null; veces?: number; audio?: string }
export interface PuertoVideo {
  /** Hay música configurada en Mementos. */
  hayMusica: boolean;
  buscar: (q: string) => Promise<CancionV[]>;
  audio: (id: string) => Promise<ArrayBuffer>;
  acciones: { id: string; nombre: string }[];
  /** Devuelve un texto que enseñar (o nada). */
  entregar: (video: Blob, accion: string) => Promise<string | void>;
}

export function VideoPanel({ puerto, hojas, titulo, periodo, acento, tinta, recuerdos, escuchadas, traer, cerrar }: {
  puerto: PuertoVideo; hojas: RefObject<HTMLDivElement | null>; titulo: string; periodo: string; acento: string; tinta: string;
  recuerdos: { imagen: string; nombre: string }[];
  escuchadas: CancionV[]; traer?: (url: string) => Promise<string | false>; cerrar: () => void;
}) {
  const [elegida, setElegida] = useState<CancionV | null>(null);
  const [avisado, setAvisado] = useState(false);
  const [q, setQ] = useState("");
  const [halladas, setHalladas] = useState<CancionV[] | null>(null);
  const [marcha, setMarcha] = useState<{ parte: number; que: string } | null>(null);
  const [hecho, setHecho] = useState<(Hecho & { url: string }) | null>(null);
  const [nota, setNota] = useState("");
  const cancelado = useRef(false);
  const pedida = useRef("");
  // Lo apuntado desde Spotify no se puede reproducir tal cual: se busca la misma canción en tu música
  const elegir = async (c: CancionV) => {
    pedida.current = c.id;
    setAvisado(false); setNota("");
    if (!c.id.startsWith("sp:")) { setElegida(c); return; }
    setElegida(null); setNota("Buscando en tu música…");
    const mia = await enTuBiblioteca(c, puerto.buscar).catch(() => null);
    if (pedida.current !== c.id) return;
    setNota(mia === null ? `«${c.titulo}» no está en tu música: elige otra.` : "");
    // Se conserva el id de la lista para que se vea marcada
    if (mia) setElegida({ ...c, caratula: mia.caratula ?? c.caratula, audio: mia.id });
  };
  useEffect(() => () => { cancelado.current = true; }, []);
  useEffect(() => () => { if (hecho) URL.revokeObjectURL(hecho.url); }, [hecho]);
  useEffect(() => {
    if (!q.trim()) { setHalladas(null); return; }
    let vale = true;
    const id = setTimeout(() => puerto.buscar(q.trim()).then((l) => vale && setHalladas(l), () => vale && setHalladas([])), 450);
    return () => { vale = false; clearTimeout(id); };
  }, [q, puerto]);

  const crear = async () => {
    if (!hojas.current) return;
    cancelado.current = false;
    setNota(""); setMarcha({ parte: 0, que: elegida ? "Trayendo la canción…" : "Preparando…" });
    try {
      const cancion = elegida ? await puerto.audio(elegida.audio ?? elegida.id).catch(() => { throw new Error("No se ha podido traer la canción del servidor de música."); }) : undefined;
      const r = await hacerVideo({ hojas: hojas.current, titulo, periodo, acento, cancion, traer, recuerdos, cancelado: () => cancelado.current, avance: (parte, que) => setMarcha({ parte, que }) });
      setHecho({ ...r, url: URL.createObjectURL(r.video) });
    } catch (e) {
      if ((e as Error).name !== "AbortError") setNota((e as Error).message || "No se ha podido crear el vídeo.");
    } finally {
      setMarcha(null);
    }
  };
  const entregar = async (accion: string) => {
    if (!hecho) return;
    setNota("Un momento…");
    try { setNota((await puerto.entregar(hecho.video, accion)) ?? ""); } catch (e) { setNota((e as Error).message || "No se ha podido."); }
  };

  const lista = halladas ?? escuchadas;
  return createPortal(
    <div className="mementos m-panel-fondo" style={{ "--a": acento, "--tinta": tinta } as CSSProperties}>
      <div className={`m-panel${hecho && !marcha ? " con-video" : ""}`} role="dialog" aria-modal="true" aria-label="Vídeo de tus mementos">
        <div className="m-panel-cab">
          <b>Vídeo para compartir</b>
          <button type="button" className="m-chip" onClick={cerrar} aria-label="Cerrar">✕</button>
        </div>
        {marcha ? (
          <div className="m-progreso" role="status">
            <Baul />
            <p>{marcha.que}</p>
            <div className="m-barra"><i style={{ width: `${Math.round(marcha.parte * 100)}%` }} /></div>
            <p className="m-aviso">No cierres ni apagues la pantalla.</p>
            <button type="button" className="m-chip" onClick={() => { cancelado.current = true; }}>Cancelar</button>
          </div>
        ) : hecho ? (
          <>
            <video className="m-previa" src={hecho.url} poster={hecho.miniatura} controls playsInline autoPlay loop />
            {hecho.aviso && <p className="m-aviso">{hecho.aviso}</p>}
            <div className="m-dos">{puerto.acciones.map((a) => <button key={a.id} type="button" className="m-boton" onClick={() => entregar(a.id)}>{a.nombre}</button>)}</div>
            <button type="button" className="m-chip m-otra" onClick={() => { setHecho(null); setNota(""); }}>Cambiar la música</button>
          </>
        ) : (
          <>
            <button type="button" className={`m-silencio${elegida ? "" : " is-on"}`} aria-pressed={!elegida} onClick={() => { pedida.current = ""; setElegida(null); setAvisado(false); setNota(""); }}>🔇 Sin sonido</button>
            {puerto.hayMusica ? (
              <>
                <input type="search" className="m-busca" placeholder="Buscar otra canción en tu música" value={q} onChange={(e) => setQ(e.target.value)} />
                <p className="m-aviso">{halladas ? (halladas.length ? "Resultados" : "No encuentro esa canción.") : escuchadas.length ? "Lo que más has escuchado en este periodo" : "En este periodo no hay canciones apuntadas: búscala arriba."}</p>
                <div className="m-canciones">
                  {lista.map((c) => (
                    <button key={c.id} type="button" className={elegida?.id === c.id ? "is-on" : ""} aria-pressed={elegida?.id === c.id} onClick={() => void elegir(c)}>
                      <span className="m-tapa">{c.caratula && <img src={c.caratula} alt="" loading="lazy" onError={(e) => (e.currentTarget.style.display = "none")} />}♪</span>
                      <b>{c.titulo}</b><small>{c.artista}{c.veces && c.veces > 1 ? ` · ${c.veces} veces` : ""}</small>
                    </button>
                  ))}
                </div>
              </>
            ) : <p className="m-aviso">Para ponerle música, configura tu servidor de música en Ajustes → Música.</p>}
            {elegida && !avisado ? (
              <div className="m-derechos">
                <b>Ojo con los derechos de autor</b>
                <p>«{elegida.titulo}», de {elegida.artista || "su autor"}, es música con derechos. Si publicas el vídeo, Instagram u otra red puede silenciarlo, bloquearlo o avisarte. La responsabilidad es de quien lo publica.</p>
                <button type="button" className="m-boton" onClick={() => setAvisado(true)}>Entendido</button>
              </div>
            ) : <button type="button" className="m-boton" onClick={crear}>{elegida ? "Crear el vídeo con esta canción" : "Crear el vídeo sin sonido"}</button>}
          </>
        )}
        {nota && <p className="m-aviso" role="status">{nota}</p>}
      </div>
    </div>,
    document.body,
  );
}
