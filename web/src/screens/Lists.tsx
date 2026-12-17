import { useEffect, useState } from "react";
import { api, type Lista, type Podcast } from "../api";
import { notify } from "../App";
import { confirmar, Cover, Modal } from "../ui";
import { useCounters } from "../counters";

export function ListsPage() {
  const [listas, setListas] = useState<Lista[] | null>(null);
  const [podcasts, setPodcasts] = useState<Podcast[]>([]);
  const [nombre, setNombre] = useState("");
  const [edit, setEdit] = useState<{ lista: Lista; sel: number[] } | null>(null);
  const [renombrar, setRenombrar] = useState<{ id: number; nombre: string } | null>(null);
  const counters = useCounters();

  const load = () => {
    api.listas().then(setListas, (e) => notify(e.message));
    api.podcasts().then(setPodcasts, () => {});
  };
  useEffect(load, []);

  const create = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!nombre.trim()) return;
    const { id } = await api.crearLista(nombre.trim());
    setNombre("");
    load();
    const l = { id, name: nombre.trim(), podcasts: [] };
    setEdit({ lista: l, sel: [] });
  };
  const remove = async (l: Lista) => {
    if (!(await confirmar({ titulo: `¿Borrar la lista «${l.name}»?`, texto: "Los podcasts no se quitan.", aceptar: "Borrar", peligro: true }))) return;
    await api.borrarLista(l.id);
    load();
  };
  const saveEdit = async () => {
    if (!edit) return;
    await api.podcastsDeLista(edit.lista.id, edit.sel);
    setEdit(null);
    load();
  };
  const saveName = async () => {
    if (!renombrar?.nombre.trim()) return;
    await api.renombrarLista(renombrar.id, renombrar.nombre.trim());
    setRenombrar(null);
    load();
  };

  return (
    <div>
      <h1 className="large-title">Listas</h1>
      <p className="muted">Agrupa tus podcasts (por ejemplo «Coche» o «Noticias»). En la pantalla de podcasts puedes filtrar por lista y exportarla a OPML.</p>
      <form onSubmit={create} className="addfeed">
        <input placeholder="Nombre de la lista nueva" value={nombre} onChange={(e) => setNombre(e.target.value)} maxLength={100} aria-label="Nombre de la lista nueva" />
        <button className="primary">Crear</button>
      </form>
      {listas === null ? <p className="muted">Cargando…</p> : listas.length === 0 ? <p className="empty">Aún no hay listas.</p> : (
        <ul className="lists">
          {listas.map((l) => (
            <li key={l.id}>
              <div className="list-covers">
                {l.podcasts.slice(0, 4).map((pid) => {
                  const p = podcasts.find((x) => x.id === pid);
                  return p ? <Cover key={pid} src={p.image_url} alt={p.title} size={40} /> : null;
                })}
              </div>
              <div className="list-name">
                <strong>{l.name}</strong>
                <span className="muted small">{l.podcasts.length} podcasts
                  {counters.listas[l.id] ? <> · <a href="#/novedades" onClick={() => localStorage.setItem("listaNovedades", String(l.id))}>
                    {counters.listas[l.id]} {counters.listas[l.id] === 1 ? "nuevo" : "nuevos"}</a></> : null}</span>
              </div>
              <div className="row">
                <button onClick={() => setEdit({ lista: l, sel: [...l.podcasts] })}>Podcasts…</button>
                <button onClick={() => setRenombrar({ id: l.id, nombre: l.name })}>Renombrar</button>
                <a className="button" href={`/api/opml?lista=${l.id}`} download>OPML</a>
                <button className="danger" onClick={() => remove(l)}>Borrar</button>
              </div>
            </li>
          ))}
        </ul>
      )}

      {edit && (
        <Modal title={`Podcasts de «${edit.lista.name}»`} onClose={() => setEdit(null)} actions={<>
          <button onClick={() => setEdit(null)}>Cancelar</button>
          <button className="primary" onClick={saveEdit}>Guardar</button>
        </>}>
          {podcasts.length === 0 ? <p className="muted">Aún no tienes podcasts.</p> : podcasts.map((p) => (
            <label key={p.id} className="check block">
              <input type="checkbox" checked={edit.sel.includes(p.id)}
                onChange={(e) => setEdit({ ...edit, sel: e.target.checked ? [...edit.sel, p.id] : edit.sel.filter((x) => x !== p.id) })} />
              <Cover src={p.image_url} alt={p.title} size={32} /> {p.title}
            </label>
          ))}
        </Modal>
      )}
      {renombrar && (
        <Modal title="Renombrar lista" onClose={() => setRenombrar(null)} actions={<>
          <button onClick={() => setRenombrar(null)}>Cancelar</button>
          <button className="primary" onClick={saveName}>Guardar</button>
        </>}>
          <input value={renombrar.nombre} onChange={(e) => setRenombrar({ ...renombrar, nombre: e.target.value })} maxLength={100} autoFocus aria-label="Nombre" />
        </Modal>
      )}
    </div>
  );
}
