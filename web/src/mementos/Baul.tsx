// La espera: alguien saca fotos, películas, libros y discos de un baúl y los va clavando en un corcho de la pared.
// Cada pieza es una capa HTML que solo se mueve con transform/opacity: así sigue fluida aunque el vídeo esté ocupando al navegador.
import type { ReactNode } from "react";

const PIEZAS: ReactNode[] = [
  // polaroid
  <><rect x="6" y="4" width="36" height="42" rx="2" fill="#FBF8F1" /><rect x="10" y="8" width="28" height="27" fill="#8FB7D9" /><circle cx="31" cy="15" r="4" fill="#FFD66B" /><path d="M10 35 20 23l8 8 4-4 6 8Z" fill="#4F7A52" /></>,
  // vídeo
  <><rect x="4" y="14" width="30" height="22" rx="4" fill="#3A3F52" /><path d="M34 21 45 15v20l-11-6Z" fill="#3A3F52" /><path d="M14 19v12l10-6Z" fill="#fff" /></>,
  // libro
  <><rect x="10" y="7" width="30" height="36" rx="3" fill="#B5473C" /><rect x="14" y="9" width="24" height="32" rx="1" fill="#F6E9CF" /><rect x="10" y="7" width="27" height="33" rx="3" fill="#C9584B" /><rect x="16" y="13" width="15" height="4" rx="2" fill="#F6E9CF" /></>,
  // disco
  <><circle cx="25" cy="25" r="20" fill="#1D1B16" /><circle cx="25" cy="25" r="14" fill="none" stroke="#fff3" /><circle cx="25" cy="25" r="8" fill="var(--a, #E0A030)" /><circle cx="25" cy="25" r="2" fill="#1D1B16" /></>,
  // casete
  <><rect x="4" y="12" width="42" height="28" rx="4" fill="#E0A030" /><rect x="10" y="17" width="30" height="13" rx="6" fill="#FBF8F1" /><circle cx="18" cy="23.5" r="4" fill="#1D1B16" /><circle cx="32" cy="23.5" r="4" fill="#1D1B16" /><path d="M14 40l3-7h16l3 7Z" fill="#B57D1E" /></>,
];

const CHINCHETAS = ["#DC2626", "#2563EB", "#16A34A", "#F0B33C", "#DC2626"];

export function Baul() {
  return (
    <div className="m-baul" aria-hidden="true">
      <svg className="m-baul-corcho" viewBox="0 0 196 136">
        <path d="M58 10 98 1l40 9" fill="none" stroke="#8d8578" strokeWidth="1.5" /><circle cx="98" cy="2" r="2.5" fill="#6b6459" />
        <rect x="2" y="9" width="192" height="125" rx="5" fill="#8A5530" /><rect x="8" y="15" width="180" height="113" rx="2" fill="#C49059" />
        {Array.from({ length: 70 }, (_, i) => <circle key={i} cx={12 + ((i * i * 37 + i * 61) % 172)} cy={19 + ((i * i * 53 + i * 31) % 105)} r={i % 3 ? 1 : 1.6} fill={i % 2 ? "#A87442" : "#D9AC78"} />)}
      </svg>
      <svg className="m-baul-tapa" viewBox="0 0 110 50"><path d="M5 48 12 12Q55-6 98 12l7 36Z" fill="#6E4426" /><path d="M14 46 19 17Q55 3 91 17l5 29Z" fill="#4A2C18" /><path d="M30 8v40M80 8v40" stroke="#D9A441" strokeWidth="5" /></svg>
      {PIEZAS.map((p, i) => (
        <span key={i} className={`m-baul-pieza p${i}`}>
          <svg viewBox="0 0 50 50">{p}</svg>
          <i style={{ background: CHINCHETAS[i] }} />
        </span>
      ))}
      <svg className="m-baul-caja" viewBox="0 0 110 62"><rect x="3" y="4" width="104" height="54" rx="7" fill="#8A5530" /><path d="M3 22h104M3 40h104" stroke="#6E4426" strokeWidth="2" /><rect x="1" y="2" width="108" height="9" rx="4" fill="#D9A441" /><rect x="22" y="4" width="8" height="54" fill="#D9A441" /><rect x="80" y="4" width="8" height="54" fill="#D9A441" /><rect x="46" y="9" width="18" height="17" rx="3" fill="#F0C460" /><circle cx="55" cy="16" r="3" fill="#4A2C18" /><path d="M55 17v5" stroke="#4A2C18" strokeWidth="2.5" /></svg>
      <div className="m-baul-nino">
        <svg className="m-baul-cuerpo" viewBox="0 0 70 100"><path d="M30 70 24 96M44 70l8 26" stroke="#3A3F52" strokeWidth="9" strokeLinecap="round" /><path d="M22 44q18-12 30 6l-6 26H26Z" fill="var(--a, #E0A030)" /><circle cx="26" cy="27" r="16" fill="#F2C29B" /><path d="M10 27q-1-19 19-19 15 2 14 17-10-2-15-9-6 9-18 11Z" fill="#4A2C18" /><circle cx="20" cy="30" r="2" fill="#1D1B16" /><path d="M16 36q4 3 8 1" stroke="#1D1B16" strokeWidth="1.6" fill="none" strokeLinecap="round" /></svg>
        <svg className="m-baul-brazo" viewBox="0 0 50 20"><path d="M44 10 12 10" stroke="var(--a, #E0A030)" strokeWidth="9" strokeLinecap="round" /><circle cx="9" cy="10" r="6" fill="#F2C29B" /></svg>
      </div>
    </div>
  );
}
