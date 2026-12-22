// La imagen para compartir: se dibuja a mano en un lienzo (1080×1920), igual en la web y en la app.
import { cifras, horas, nombrePeriodo, type Resumen, type Top } from "./calculo";

const cargar = (src: string) => new Promise<HTMLImageElement | null>((ok) => {
  const i = new Image();
  const fin = setTimeout(() => ok(null), 4000);
  i.crossOrigin = "anonymous"; // sin permiso del servidor de la imagen se queda el color de fondo
  i.onload = () => { clearTimeout(fin); ok(i); };
  i.onerror = () => { clearTimeout(fin); ok(null); };
  i.src = src;
});

export async function imagenResumen(r: Resumen, acento: string): Promise<string> {
  await Promise.all([document.fonts.load("700 60px Caveat"), document.fonts.load("600 60px Caveat")]).catch(() => undefined);
  const c = document.createElement("canvas");
  c.width = 1080; c.height = 1920;
  const g = c.getContext("2d")!;
  const fondo = g.createLinearGradient(0, 0, 0, 1920);
  fondo.addColorStop(0, "#14100d"); fondo.addColorStop(1, "#14100d");
  g.fillStyle = fondo; g.fillRect(0, 0, 1080, 1920);
  const luz = g.createRadialGradient(900, 100, 50, 900, 100, 1300);
  luz.addColorStop(0, acento); luz.addColorStop(1, "rgba(0,0,0,0)");
  g.globalAlpha = 0.55; g.fillStyle = luz; g.fillRect(0, 0, 1080, 1920); g.globalAlpha = 1;
  const corta = (s: string, max: number) => { if (g.measureText(s).width <= max) return s; while (s.length > 1 && g.measureText(s + "…").width > max) s = s.slice(0, -1); return s + "…"; };
  g.fillStyle = "#F8F1E4";
  g.font = "900 96px Roboto, system-ui, sans-serif"; g.fillText("mementos", 80, 170);
  g.font = "600 60px Caveat, cursive"; g.fillText(nombrePeriodo(r.periodo), 84, 250);

  const d = [r.topArtistas[0], r.pelisVistas[0], r.topSeries[0], r.topPodcasts[0], r.librosLeidos[0]].filter(Boolean).slice(0, 4) as Top[];
  for (let i = 0; i < d.length; i++) {
    const x = d[i];
    g.save();
    g.translate(290 + (i % 2) * 500, 540 + Math.floor(i / 2) * 520);
    g.rotate(([-3, 3, 2, -2][i] * Math.PI) / 180);
    g.shadowColor = "rgba(0,0,0,.5)"; g.shadowBlur = 40; g.shadowOffsetY = 18;
    g.fillStyle = "#FBF8F1"; g.fillRect(-225, -245, 450, 490);
    g.shadowColor = "transparent";
    g.fillStyle = acento; g.fillRect(-201, -221, 402, 350);
    const img = x.imagen ? await cargar(x.imagen) : null;
    if (!img) { // sin carátula: la inicial en grande
      g.fillStyle = "rgba(255,255,255,.85)"; g.font = "700 220px Caveat, cursive"; g.textAlign = "center"; g.textBaseline = "middle";
      g.fillText(x.nombre.charAt(0).toUpperCase(), 0, -40);
      g.textAlign = "left"; g.textBaseline = "alphabetic";
    } else {
      const e = Math.max(402 / img.width, 350 / img.height);
      g.drawImage(img, (img.width - 402 / e) / 2, (img.height - 350 / e) / 2, 402 / e, 350 / e, -201, -221, 402, 350);
    }
    g.fillStyle = "#1D1B16"; g.font = "700 46px Caveat, cursive"; g.fillText(corta(x.nombre, 402), -201, 182);
    g.fillStyle = "#5B564C"; g.font = "28px Roboto, system-ui, sans-serif"; g.fillText(corta(x.detalle, 402), -201, 224);
    g.restore();
  }
  let y = d.length > 2 ? 1400 : d.length ? 900 : 500;
  for (const x of cifras(r)) {
    g.fillStyle = "#F8F1E4"; g.font = "900 76px Roboto, system-ui, sans-serif"; g.fillText(x.n, 80, y);
    const w = g.measureText(x.n).width;
    g.font = "500 40px Roboto, system-ui, sans-serif"; g.fillText(corta(x.texto + (x.detalle ? ` · ${x.detalle}` : ""), 900 - w), 110 + w, y);
    y += 90;
  }
  if (r.minutos >= 60) { g.font = "700 56px Caveat, cursive"; g.fillText(`${horas(r.minutos)} en total`, 84, Math.min(y + 30, 1870)); }
  return c.toDataURL("image/png");
}
