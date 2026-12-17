// Iconos sencillos (trazos de 24×24).
const I = ({ d, size = 22, fill = false }: { d: string; size?: number; fill?: boolean }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true"
    fill={fill ? "currentColor" : "none"} stroke={fill ? "none" : "currentColor"} strokeWidth={2} strokeLinecap="round" strokeLinejoin="round">
    <path d={d} />
  </svg>
);
export const Play = (p: { size?: number }) => <I fill {...p} d="M7 4.5v15a1 1 0 0 0 1.5.86l12-7.5a1 1 0 0 0 0-1.72l-12-7.5A1 1 0 0 0 7 4.5z" />;
export const Pause = (p: { size?: number }) => <I fill {...p} d="M6 4h4v16H6zM14 4h4v16h-4z" />;
export const Back10 = () => <I d="M3 12a9 9 0 1 0 3-6.7L3 8M3 3v5h5M10 15V9l-2 1.5M13.5 9h2a1.5 1.5 0 0 1 0 6h-2z" />;
export const Fwd30 = () => <I d="M21 12a9 9 0 1 1-3-6.7L21 8m0-5v5h-5M8 9.5c.5-.4 1-.5 1.5-.5a1.5 1.5 0 0 1 0 3 1.5 1.5 0 0 1 0 3c-.6 0-1.1-.2-1.5-.5M13.5 9h2.5v6h-2.5z" />;
export const Prev = () => <I d="M19 20 9 12l10-8zM5 19V5" />;
export const Next = () => <I d="m5 4 10 8-10 8zM19 5v14" />;
export const Chapters = () => <I d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01" />;
export const Check = () => <I d="M20 6 9 17l-5-5" />;
export const Refresh = () => <I d="M21 12a9 9 0 0 1-15.5 6.2L3 16m0 5v-5h5M3 12a9 9 0 0 1 15.5-6.2L21 8m0-5v5h-5" />;
export const Close = () => <I d="M18 6 6 18M6 6l12 12" />;
export const Warn = () => <I d="M12 9v4m0 4h.01M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z" />;
