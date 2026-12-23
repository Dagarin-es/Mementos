// El orden de la cola, en funciones puras (con sus pruebas). La cola es una lista; `i` es lo que está cargado y lo que hay
// por delante de `i` ya pasó. Nada sin terminar se queda por detrás: lo que se deja pasa al final.
export interface ConId { id: number; played?: number }

/** Tocar el de la posición `k` (por detrás de `i`): suena ya, los demás siguen en su orden y el anterior pasa al final. */
export function saltarA<T extends ConId>(cola: T[], i: number, k: number, anterior: T = cola[i]): { cola: T[]; index: number } {
  const tocado = cola[k];
  const resto = cola.slice(i + 1).filter((x) => x.id !== tocado.id);
  return { cola: [...cola.slice(0, i), tocado, ...resto, ...(anterior.played ? [] : [anterior])], index: i };
}
/** Quitar lo cargado: queda cargado el siguiente. `null` = no queda nada. */
export function sinActual<T extends ConId>(cola: T[], i: number): { cola: T[]; index: number } | null {
  if (i + 1 >= cola.length) return null;
  return { cola: [...cola.slice(0, i), ...cola.slice(i + 1)], index: i };
}
