// Editar etiquetas de varias canciones escribiendo en los archivos (por el servidor de Mementos), con búsqueda de datos en MusicBrainz.
import { useEffect, useState } from "react";
import { api, type Cancion, type CamposEtiqueta, type EstadoEtiquetas, type ReleaseDetalleMb, type ReleaseMb } from "../api";
import { Modal } from "../ui";
import { notify } from "../App";

let estadoCache: Promise<EstadoEtiquetas> | null = null;
export const leerEstadoEtiquetas = (renovar = false) => (!renovar && estadoCache) || (estadoCache = api.etiquetas());
/** ¿Se pueden editar etiquetas? (la carpeta de música está montada con escritura en el servidor de Mementos) */
export function useEtiquetasDisponibles(): boolean {
  const [ok, setOk] = useState(false);
  useEffect(() => { leerEstadoEtiquetas().then((e) => setOk(e.disponible), () => setOk(false)); }, []);
  return ok;
}

const norm = (t: string) => t.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, " ").trim();
const igual = (xs: string[]) => (xs.every((x) => x === xs[0]) ? xs[0] : "");

type Extra = { title?: string; track?: string; disc?: string };

/** Empareja cada canción con una pista del disco de MusicBrainz: primero por título y, si no, por número de pista. */
export function emparejar(canciones: Cancion[], r: ReleaseDetalleMb): Record<string, Extra | null> {
  const usadas = new Set<number>();
  const out: Record<string, Extra | null> = {};
  for (const c of canciones) {
    let k = r.pistas.findIndex((p, i) => !usadas.has(i) && norm(p.titulo) === norm(c.titulo));
    if (k < 0 && c.pista > 0) k = r.pistas.findIndex((p, i) => !usadas.has(i) && p.pista === c.pista && (r.pistas.filter((x) => x.pista === c.pista).length === 1 || p.disco === 1));
    if (k < 0) { out[c.id] = null; continue; }
    usadas.add(k);
    const p = r.pistas[k];
    out[c.id] = { title: p.titulo, track: String(p.pista), ...(r.pistas.some((x) => x.disco > 1) ? { disc: String(p.disco) } : {}) };
  }
  return out;
}

export function EditarEtiquetas({ canciones, onClose, onHecho }: { canciones: Cancion[]; onClose: () => void; onHecho: () => void }) {
  const uno = canciones.length === 1;
  const ini = {
    title: uno ? canciones[0].titulo : "", artist: igual(canciones.map((c) => c.artista)), album: igual(canciones.map((c) => c.album)), albumArtist: "",
    year: igual(canciones.map((c) => (c.anio ? String(c.anio) : ""))), genre: "", track: uno && canciones[0].pista ? String(canciones[0].pista) : "", disc: "",
  };
  const [f, setF] = useState({ ...ini });
  const [mbRes, setMbRes] = useState<ReleaseMb[] | null>(null);
  const [mbBusca, setMbBusca] = useState(false);
  const [extra, setExtra] = useState<Record<string, Extra | null> | null>(null);
  const [usarExtra, setUsarExtra] = useState(true);
  const [trabajando, setTrabajando] = useState(false);
  const [aviso, setAviso] = useState<string | null>(null);
  const campo = (k: keyof typeof f, v: string) => setF((x) => ({ ...x, [k]: v }));

  const buscarMb = async () => {
    setMbBusca(true); setAviso(null);
    try { setMbRes(await api.buscarMb(f.artist || canciones[0].artista, f.album || canciones[0].album)); }
    catch (e) { setAviso((e as Error).message); setMbRes(null); }
    setMbBusca(false);
  };
  const elegirMb = async (mbid: string) => {
    setMbBusca(true); setAviso(null);
    try {
      const r = await api.releaseMb(mbid);
      setF((x) => ({ ...x, album: r.album || x.album, albumArtist: r.albumArtista || x.albumArtist, year: r.anio || x.year, genre: r.genero || x.genre }));
      const e = emparejar(canciones, r);
      setExtra(e); setUsarExtra(Object.values(e).every(Boolean));
      setMbRes(null);
    } catch (er) { setAviso((er as Error).message); }
    setMbBusca(false);
  };

  const comunes = (): CamposEtiqueta => {
    const o: CamposEtiqueta = {};
    for (const k of Object.keys(f) as (keyof typeof f)[]) {
      if ((k === "title" || k === "track") && !uno) continue;
      if (f[k].trim() && f[k].trim() !== ini[k]) o[k] = f[k].trim();
    }
    return o;
  };
  const cambios = () => canciones.map((c) => ({ id: c.id, campos: { ...comunes(), ...(usarExtra && extra?.[c.id] ? extra[c.id]! : {}) } as CamposEtiqueta })).filter((c) => Object.keys(c.campos).length > 0);
  const n = cambios().length;

  const aplicar = async () => {
    if (!confirm(`Se van a modificar ${n} ${n === 1 ? "archivo" : "archivos"} de música. Antes se guarda una copia para poder deshacerlo desde Ajustes → Música. ¿Seguir?`)) return;
    setTrabajando(true); setAviso(null);
    try {
      const r = await api.aplicarEtiquetas(cambios());
      if (r.errores.length) setAviso(`${r.cambiadas} cambiadas; ${r.errores.length} con error: ${r.errores[0].error}`);
      if (r.cambiadas) { notify(`${r.cambiadas} ${r.cambiadas === 1 ? "canción cambiada" : "canciones cambiadas"}. Navidrome las verá al terminar su escaneo`); leerEstadoEtiquetas(true); onHecho(); }
      if (!r.errores.length) onClose();
    } catch (e) { setAviso((e as Error).message); }
    setTrabajando(false);
  };

  const input = (k: keyof typeof f, etiqueta: string, soloUna = false) => (
    <label key={k}>{etiqueta}
      <input value={f[k]} disabled={soloUna && !uno} placeholder={soloUna && !uno ? "(solo con una canción)" : uno || f[k] ? "" : "(sin cambios)"} onChange={(e) => campo(k, e.target.value)} />
    </label>
  );
  return (
    <Modal title={uno ? "Editar etiquetas" : `Editar etiquetas de ${canciones.length} canciones`} onClose={onClose} className="etiquetas-dialog" actions={<>
      <button className="glass-btn glass pill" onClick={onClose}>Cancelar</button>
      <button className="primary" disabled={n === 0 || trabajando} onClick={aplicar}>{trabajando ? "Escribiendo…" : `Guardar en ${n} ${n === 1 ? "archivo" : "archivos"}`}</button>
    </>}>
      <p className="muted small">Escribe en los archivos de música. Los campos vacíos no se tocan. Se guarda una copia para deshacer.</p>
      <div className="etiquetas-form">
        {input("title", "Título", true)}
        {input("artist", "Artista")}
        {input("album", "Álbum")}
        {input("albumArtist", "Artista del álbum")}
        {input("year", "Año")}
        {input("genre", "Género")}
        {input("track", "Pista", true)}
        {input("disc", "Disco")}
      </div>
      <div className="etiquetas-mb">
        <button className="glass-btn glass pill" onClick={buscarMb} disabled={mbBusca}>{mbBusca ? "Buscando…" : "Buscar datos en MusicBrainz"}</button>
        {mbRes && (mbRes.length === 0 ? <p className="muted small">No he encontrado ese disco.</p> : (
          <ul className="mb-lista">
            {mbRes.map((r) => (
              <li key={r.mbid}><button onClick={() => elegirMb(r.mbid)}>
                <img src={`/api/musica/metadatos/portada?mbid=${r.mbid}`} alt="" width={44} height={44} loading="lazy" onError={(e) => ((e.target as HTMLImageElement).style.visibility = "hidden")} />
                <span className="musica-textos"><strong>{r.titulo}</strong><span className="muted small">{[r.artista, r.fecha, r.pais, r.pistas ? `${r.pistas} pistas` : ""].filter(Boolean).join(" · ")}</span></span>
              </button></li>
            ))}
          </ul>
        ))}
        {extra && !uno && (
          <div className="mb-extra">
            <label className="check"><input type="checkbox" checked={usarExtra} onChange={(e) => setUsarExtra(e.target.checked)} /> Poner también el título y el número de pista de MusicBrainz</label>
            <ul className="small muted">
              {canciones.map((c) => <li key={c.id}>{c.titulo} → {extra[c.id] ? `${extra[c.id]!.track}. ${extra[c.id]!.title}` : "sin pareja (no se toca)"}</li>)}
            </ul>
          </div>
        )}
        {extra && uno && extra[canciones[0].id] && (
          <label className="check"><input type="checkbox" checked={usarExtra} onChange={(e) => setUsarExtra(e.target.checked)} /> Usar el título y la pista de MusicBrainz: {extra[canciones[0].id]!.track}. {extra[canciones[0].id]!.title}</label>
        )}
        <p className="muted small">Datos de MusicBrainz (sin clave); portadas de Cover Art Archive.</p>
      </div>
      {aviso && <p className="error small">{aviso}</p>}
    </Modal>
  );
}

/** Ajustes → Música: lotes de cambios en archivos, con «Deshacer». */
export function CambiosEnArchivos() {
  const [e, setE] = useState<EstadoEtiquetas | null>(null);
  const [trabajando, setTrabajando] = useState<string | null>(null);
  const cargar = () => leerEstadoEtiquetas(true).then(setE, () => setE(null));
  useEffect(() => { cargar(); }, []);
  if (!e) return null;
  return (
    <>
      <h3>Etiquetas en los archivos</h3>
      {!e.disponible ? <p className="muted small">No disponible: {e.motivo} Mira WEB.md («Etiquetas de la música»).</p> : (
        <p className="muted small">Disponible. Carpeta de música: {e.carpeta}. En un álbum o playlist, «Seleccionar canciones» → «Editar etiquetas».</p>
      )}
      {e.lotes.length > 0 && (
        <ul className="lotes">
          {e.lotes.map((l) => (
            <li key={l.id}>
              <span>{new Date(l.fecha).toLocaleString("es-ES")} · {l.canciones} {l.canciones === 1 ? "canción" : "canciones"}{l.deshecho ? " · deshecho" : ""}</span>
              {!l.deshecho && <button className="glass-btn glass pill" disabled={trabajando !== null} onClick={async () => {
                if (!confirm("Se devuelven esos archivos a como estaban antes de ese cambio. ¿Deshacer?")) return;
                setTrabajando(l.id);
                try { const r = await api.deshacerEtiquetas(l.id); notify(r.errores.length ? `Restauradas ${r.restauradas}; error: ${r.errores[0]}` : `Restauradas ${r.restauradas}`); } catch (er) { notify((er as Error).message); }
                setTrabajando(null); cargar();
              }}>{trabajando === l.id ? "Deshaciendo…" : "Deshacer"}</button>}
            </li>
          ))}
        </ul>
      )}
    </>
  );
}
