const TRAZOS = {
  flecha: 'M5 12h14M13 6l6 6-6 6',
  atras: 'M19 12H5M11 6l-6 6 6 6',
  inicio: 'M4 11l8-7 8 7v9h-5v-6H9v6H4z',
  historial: 'M4 8h15l-4-4M20 16H5l4 4',
  perfil: 'M8 8a4 4 0 1 0 8 0a4 4 0 1 0-8 0M4 21c0-4.5 3.5-7 8-7s8 2.5 8 7',
  borrar: 'M9 5h11v14H9l-6-7zM12 9l5 6M17 9l-5 6',
};

export default function Icono({ nombre, tamano = 20 }) {
  return (
    <svg
      width={tamano}
      height={tamano}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d={TRAZOS[nombre]} />
    </svg>
  );
}