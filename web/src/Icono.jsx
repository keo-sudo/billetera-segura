const TRAZOS = {
  inicio: 'M4 11l8-7 8 7v9h-5v-6H9v6H4z',
  historial: 'M4 8h15l-4-4M20 16H5l4 4',
  perfil: 'M8 8a4 4 0 1 0 8 0a4 4 0 1 0-8 0M4 21c0-4.5 3.5-7 8-7s8 2.5 8 7',
  contactos: 'M5 8a4 4 0 1 0 8 0a4 4 0 1 0-8 0M2 20c0-4 3-6 7-6s7 2 7 6M17 4.500a4 4 0 0 1 0 7M19 14.600c2 .8 3 2.600 3 5.400',
  recibos: 'M5 3h14v18l-3-2-2 2-2-2-2 2-2-2-3 2zM9 8h6M9 12h6',
  enviar: 'M7 17 17 7M8 7h9v9',
  borrar: 'M9 5h11v14H9l-6-7zM12 9l5 6M17 9l-5 6',
  qr: 'M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h2v2M20 14v2M14 20h2M20 20h-1',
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