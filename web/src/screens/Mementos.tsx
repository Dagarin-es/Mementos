import { useEffect, useMemo, useState } from "react";
import { api } from "../api";
import type { PuertoVideo } from "../mementos/VideoPanel";
import { PantallaMementos, acentoDeIcono } from "../mementos/Pantalla";
import { useTema } from "../theme";
import type { PuertoDiario } from "../mementos/Diario";
import { abrirReproductor, avisar, cancionAEpisodio, sonarAhora } from "../player";
import { enTuBiblioteca } from "../mementos/buscarCancion";
import { cancion } from "./Music";

/** Comparte la imagen si el navegador sabe; si no, la descarga. */
async function compartir(png: string) {
  // Sin fetch(): la política de seguridad del servidor no deja pedir direcciones data:
  const bytes = Uint8Array.from(atob(png.slice(png.indexOf(",") + 1)), (c) => c.charCodeAt(0));
  const fichero = new File([bytes], "mementos.png", { type: "image/png" });
  // En el móvil, el menú de compartir; en el ordenador (o si falla), se descarga
  if (matchMedia("(pointer: coarse)").matches && navigator.canShare?.({ files: [fichero] })) {
    try { await navigator.share({ files: [fichero] }); return; }
    catch (e) { if ((e as Error).name === "AbortError") return; }
  }
  const a = document.createElement("a");
  a.href = png; a.download = fichero.name; a.click();
}

/** Las carátulas de otros sitios se piden al servidor, que sí puede leerlas. */
async function traer(url: string): Promise<string | false> {
  if (url.startsWith("data:") || new URL(url, location.href).origin === location.origin) return false;
  const r = await fetch("/api/imagen?u=" + encodeURIComponent(url));
  if (!r.ok) return false;
  const blob = await r.blob();
  return new Promise((ok) => { const l = new FileReader(); l.onload = () => ok(String(l.result)); l.onerror = () => ok(false); l.readAsDataURL(blob); });
}

async function entregarVideo(video: Blob, accion: string): Promise<string | void> {
  const fichero = new File([video], "mementos.mp4", { type: "video/mp4" });
  if (accion === "compartir") {
    try { await navigator.share({ files: [fichero] }); return; }
    catch (e) { if ((e as Error).name === "AbortError") return; return "Este navegador no deja compartirlo: usa «Descargar»."; }
  }
  const a = document.createElement("a");
  a.href = URL.createObjectURL(video); a.download = fichero.name; a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 60_000);
  return "Descargado.";
}

export function Mementos({ user }: { user: string }) {
  const tema = useTema();
  const [hayMusica, setHayMusica] = useState(false);
  useEffect(() => { api.musica().then((c) => setHayMusica(!!c.usuario && !!(c.urlLocal || c.urlExterna) && c.tienePassword), () => setHayMusica(false)); }, []);
  const video = useMemo<PuertoVideo>(() => ({
    hayMusica,
    buscar: async (q) => {
      const r = await api.sub("search3", { query: q, songCount: 24, albumCount: 0, artistCount: 0 });
      return ((r as any).searchResult3?.song ?? []).map((c: any) => ({ id: String(c.id), titulo: String(c.title ?? ""), artista: String(c.artist ?? ""),
        caratula: c.coverArt ? `/api/musica/rest/getCoverArt?id=${encodeURIComponent(c.coverArt)}&size=300` : null }));
    },
    audio: async (id) => {
      const r = await fetch(`/api/musica/rest/stream?id=${encodeURIComponent(id)}`);
      if (!r.ok) throw new Error("sin canción");
      return r.arrayBuffer();
    },
    acciones: [
      ...(typeof navigator.canShare === "function" && navigator.canShare({ files: [new File([], "m.mp4", { type: "video/mp4" })] }) ? [{ id: "compartir", nombre: "Compartir" }] : []),
      { id: "descargar", nombre: "Descargar" },
    ],
    entregar: entregarVideo,
  }), [hayMusica]);
  const diario = useMemo<PuertoDiario>(() => ({
    guardarNota: (dia, texto) => { void api.ponerNota(dia, texto).catch(() => {}); },
    abrir: (d) => {
      if (d.tipo === "episodio") void api.episodio(d.id).then((e) => { sonarAhora(e); abrirReproductor(); }).catch(() => {});
      else if (d.tipo === "podcast") location.hash = `#/podcast/${d.id}`;
      else {
        try { sessionStorage.setItem("abrirDiario", String(d.id)); } catch { /* sin almacenamiento */ }
        location.hash = d.clase === "s" ? "#/series" : d.clase === "l" ? "#/libros" : "#/peliculas";
      }
    },
    sonar: (c) => {
      void (async () => {
        // Lo de Spotify se busca por título y artista en tu música
        const pedir = async (id?: string) => (id ? ((await api.sub("getSong", { id })) as any).song : null);
        let s = c.id && !c.id.startsWith("sp:") ? await pedir(c.id).catch(() => null) : null;
        // Sin identificador o ya no vale: la misma canción, por título y artista
        s ??= await pedir((await enTuBiblioteca(c, video.buscar))?.id);
        if (!s) throw new Error("no está");
        sonarAhora(cancionAEpisodio(cancion(s)));
        abrirReproductor();
      })().catch(() => avisar(`«${c.titulo}» no está en tu música`));
    },
  }), [video]);
  return <PantallaMementos diario={diario} fuente={api.mementos} acento={acentoDeIcono(tema.icono)} compartir={compartir} nombre={user} traer={traer} video={video} />;
}
