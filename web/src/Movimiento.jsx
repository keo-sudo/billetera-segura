import { fecha, iniciales, soles } from './formato.js';

const AVISOS = {
  EN_ESPERA: 'En camino',
  RETENIDA: 'En revisión',
  DESHECHA: 'Deshecho',
  RECHAZADA: 'Rechazado',
};

export default function Movimiento({ movimiento, alAbrir }) {
  const recibido = movimiento.tipo === 'RECIBIDA';

  function abrir() {
    alAbrir({
      id: movimiento.transferenciaId,
      nombre: movimiento.contraparte,
      monto: movimiento.monto,
      concepto: movimiento.concepto,
      creadaEn: movimiento.fecha,
      estado: movimiento.estado,
      llegaEn: movimiento.llegaEn,
      recibido,
    });
  }

  return (
    <li>
      <button className="fila" onClick={abrir}>
        <span className={`avatar ${recibido ? 'claro' : ''}`} aria-hidden="true">
          {iniciales(movimiento.contraparte)}
        </span>
        <span className="texto">
          <strong>{movimiento.contraparte}</strong>
          <small>
            {AVISOS[movimiento.estado] && <em>{AVISOS[movimiento.estado]} · </em>}
            {fecha(movimiento.fecha)}
          </small>
        </span>
        <b className={recibido ? 'entra' : ''}>{recibido ? '+' : '−'} {soles(movimiento.monto)}</b>
      </button>
    </li>
  );
}