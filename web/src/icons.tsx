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
export const Mic = () => <I d="M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3zM19 10v2a7 7 0 0 1-14 0v-2M12 19v3" />;
export const Music = () => <I d="M9 18V5l12-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM21 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z" />;
export const Tv = () => <I d="M4 7h16a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1zM17 2l-5 5-5-5" />;
export const Film = () => <I d="M4 3h16a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM7 3v18M17 3v18M3 7.5h4M3 12h18M3 16.5h4M17 7.5h4M17 16.5h4" />;
export const Gear = () => <I d="M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z" />;
export const DoneAll = () => <I d="M18 6 7 17l-5-5M22 10l-7.5 7.5L13 16" />;
export const Sparkle = () => <I d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9zM19 15l.8 2.2L22 18l-2.2.8L19 21l-.8-2.2L16 18l2.2-.8z" />;
export const Eye = () => <I d="M2 12s3-8 10-8 10 8 10 8-3 8-10 8S2 12 2 12zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z" />;
export const EyeOff = () => <I d="M9.9 4.2A9.8 9.8 0 0 1 12 4c7 0 10 8 10 8a17.6 17.6 0 0 1-2.2 3.2M6.6 6.6A17.5 17.5 0 0 0 2 12s3 8 10 8a9.7 9.7 0 0 0 5.4-1.6M9.9 9.9a3 3 0 0 0 4.2 4.2M2 2l20 20" />;
export const ListPlus = () => <I d="M3 6h12M3 12h12M3 18h7M18 15v6M15 18h6" />;
export const Trash = () => <I d="M3 6h18M8 6V4a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v2M19 6l-1 14a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1L5 6M10 11v6M14 11v6" />;
export const ChevronDown = () => <I size={14} d="m6 9 6 6 6-6" />;
export const Back = () => <I d="M19 12H5M12 19l-7-7 7-7" />;
export const Grid = () => <I d="M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z" />;
export const Rows = () => <I d="M4 5h4v4H4zM11 7h9M4 15h4v4H4zM11 17h9" />;
export const Grip = () => <I fill d="M9 5a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0zM9 12a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0zM9 19a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0zM18 5a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0zM18 12a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0zM18 19a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0z" />;
export const SortIcon = () => <I d="M3 6h13M3 12h9M3 18h5M17 8v11m0 0 3-3m-3 3-3-3" />;
export const Zzz = () => <I d="M3 11h6l-6 7h6M12 5h5l-5 6h5M17 15h4l-4 5h4" />;
export const Search = () => <I d="M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM21 21l-4.3-4.3" />;
export const Heart = ({ on = false, size }: { on?: boolean; size?: number }) => (
  <I size={size} fill={on} d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1-1.1a5.5 5.5 0 0 0-7.8 7.8l1 1.1L12 21l7.8-7.5 1-1.1a5.5 5.5 0 0 0 0-7.8z" />
);
export const Calendar = () => <I d="M5 4h14a1 1 0 0 1 1 1v15a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM4 9h16M8 2v4M16 2v4" />;
export const Sync = () => <I d="M20 11a8 8 0 0 0-14.5-4.5L4 8M4 4v4h4M4 13a8 8 0 0 0 14.5 4.5L20 16M20 20v-4h-4" />;
export const Today = () => <I d="M5 4h14a1 1 0 0 1 1 1v15a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM4 9h16M8 2v4M16 2v4M10.5 13.5h3v3h-3z" />;
export const Plus = () => <I d="M12 5v14M5 12h14" />;
export const InfoIcon = () => <I d="M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 11v6M12 7.5h.01" />;
export const Subtitles = () => <I d="M4 5h16a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1zM7 11h4M13 11h4M7 15h2M12 15h5" />;
export const QueueNext = () => <I d="M3 6h13M3 12h9M3 18h7M16 14l5 3.5-5 3.5z" />;
export const Up = () => <I size={18} d="m6 15 6-6 6 6" />;
export const Down = () => <I size={18} d="m6 9 6 6 6-6" />;

/** Dentro del botón de reproducir mientras se espera: anillo que gira y flecha de descarga que baja y sube. */
export const Descargando = ({ size = 26 }: { size?: number }) => (
  <span className="descargando" style={{ width: size + 14, height: size + 14 }} role="img" aria-label="Descargando el episodio">
    <span className="descargando-anillo" aria-hidden="true" />
    <svg className="descargando-flecha" width={size * .8} height={size * .8} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M12 4v11M7 10.5l5 5 5-5M6 20h12" />
    </svg>
  </span>
);
export const PipIcon = () => <I d="M3 5h18v14H3zM12 12h7v5h-7z" />;
export const Memento = () => <I d="M5 4h11a3 3 0 0 1 3 3v13H8a3 3 0 0 1-3-3V4zM5 17a3 3 0 0 1 3-3h11M9 8h6" />;
export const Book = () => <I d="M4 19.5V5a2 2 0 0 1 2-2h13v15H6a2 2 0 0 0-2 2zM4 19.5A2 2 0 0 0 6 21.5h13M9 7h6M9 11h6" />;
export const Star = ({ on = false, size }: { on?: boolean; size?: number }) => (
  <I size={size} fill={on} d="M12 2.6l2.9 6 6.6.9-4.8 4.6 1.2 6.5L12 17.4l-5.9 3.2 1.2-6.5L2.5 9.5l6.6-.9z" />
);
