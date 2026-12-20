// Contadores de lo nuevo (Novedades, cada lista, cada podcast). Se refrescan al escuchar, al actualizar y cada 5 minutos.
import { useEffect, useSyncExternalStore } from "react";
import { api, type Contadores } from "./api";
import { onProgressSaved } from "./player";

let snap: Contadores = { novedades: 0, listas: {}, podcasts: {}, sinEscuchar: 0, sinEscucharListas: {} };
const listeners = new Set<() => void>();
let pending: Promise<void> | null = null;

export function refreshCounters(): Promise<void> {
  pending ??= api.contadores().then(
    (c) => { snap = c; listeners.forEach((l) => l()); },
    () => {},
  ).finally(() => { pending = null; });
  return pending;
}
onProgressSaved(() => void refreshCounters());

export function useCounters(): Contadores {
  useEffect(() => {
    refreshCounters();
    const t = setInterval(refreshCounters, 5 * 60_000);
    return () => clearInterval(t);
  }, []);
  return useSyncExternalStore((l) => (listeners.add(l), () => listeners.delete(l)), () => snap);
}
