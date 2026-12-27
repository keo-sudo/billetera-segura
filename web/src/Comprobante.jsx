import { useState } from 'react';
import { celularConEspacios, fecha, iniciales, soles } from './formato.js';

export default function Comprobante({ envio, alVolver }) {
  const [copiado, setCopiado] = useState(false);
  const { recibido } = envio;
  const operacion = envio.id.slice(0, 8).toUpperCase();

  async function compartir() {
    const accion = recibido ? `Recibí ${soles(envio.monto)} de` : `Envié ${soles(envio.monto)} a`;
    const texto = `${accion} ${envio.nombre} en BilleteraSegura (dinero ficticio). Operación ${operacion}`;
    try {
      if (navigator.share) {
        await navigator.share({ text: texto });
      } else {
        await navigator.clipboard.writeText(texto);
        setCopiado(true);
      }
    } catch {
      // La persona cerro la ventana de compartir.
    }
  }

  return (
    <main className="pantalla alta">
      <section className="exito">
        <svg viewBox="0 0 342 220" fill="none" aria-hidden="true">
          <ellipse cx="171" cy="112" rx="146" ry="46" transform="rotate(-14 171 112)" />
          <ellipse cx="171" cy="112" rx="146" ry="46" transform="rotate(20 171 112)" />
          <circle className="sombra" cx="177" cy="117" r="52" />
          <circle className="frente" cx="170" cy="111" r="52" />
          <path d="M147 112l16 16 31-34" />
        </svg>
        <h1>{recibido ? 'Dinero recibido' : 'Envío listo'}</h1>
        <p>{soles(envio.monto)}</p>
      </section>

      <section className="recibo">
        <div className="persona">
          <span className="avatar claro" aria-hidden="true">{iniciales(envio.nombre)}</span>
          <div>
            <small>{recibido ? 'De' : 'Para'}</small>
            <strong>{envio.nombre}</strong>
          </div>
        </div>
        <dl>
          {envio.celular && <div><dt>Celular</dt><dd>{celularConEspacios(envio.celular)}</dd></div>}
          {envio.concepto && <div><dt>Mensaje</dt><dd>{envio.concepto}</dd></div>}
          <div><dt>Fecha</dt><dd>{fecha(envio.creadaEn)}</dd></div>
          <div><dt>Operación</dt><dd>{operacion}</dd></div>
        </dl>
      </section>

      <p className="nota">Dinero ficticio, sin valor real</p>

      <footer className="pie dos">
        <button className="boton contorno" onClick={compartir}>{copiado ? 'Copiado' : 'Compartir'}</button>
        <button className="boton principal" onClick={alVolver}>Volver</button>
      </footer>
    </main>
  );
}