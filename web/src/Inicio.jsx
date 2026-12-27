import { useState } from 'react';
import Avisos from './Avisos.jsx';
import { iniciales, soles } from './formato.js';
import Movimiento from './Movimiento.jsx';
import { Dibujo, Flecha } from './Piezas.jsx';
import { AccesoRetos } from './Retos.jsx';
import usePedir from './usePedir.js';

const SERVICIOS = [
  { vista: 'enviar', titulo: ['Enviar', 'dinero'], detalle: 'Con un minuto para deshacer' },
  { vista: 'recibir', titulo: ['Recibir', 'con QR'], detalle: 'Muestra tu código y cobra', oscura: true },
  { vista: 'verificar', titulo: ['Verificar', 'un pago'], detalle: 'Que no te engañen con capturas', oscura: true },
  { vista: 'contactos', titulo: ['Tus', 'contactos'], detalle: 'Envíales con un toque' },
];

export default function Inicio({ cuenta, ir }) {
  const [visible, setVisible] = useState(true);
  const { datos: movimientos, error } = usePedir(`/cuentas/${cuenta.id}/movimientos?tamano=5`);

  return (
    <main className="pantalla">
      <header className="saludo">
        <div>
          <p>Hola de nuevo,</p>
          <h1>{cuenta.titular}</h1>
        </div>
        <span className="avatar claro" aria-hidden="true">{iniciales(cuenta.titular)}</span>
      </header>
      <AccesoRetos ir={ir} />
      <Avisos ir={ir} />

      <section className="saldo" aria-label="Saldo">
        <Dibujo nombre="saldo" />
        <div className="saldo-fila">
          <span>Saldo disponible</span>
          <button className="ojo" onClick={() => setVisible(!visible)}>{visible ? 'Ocultar' : 'Mostrar'}</button>
        </div>
        <p className="saldo-monto">{visible ? soles(cuenta.saldo) : 'S/ ••••••'}</p>
        <span className="etiqueta">Dinero ficticio</span>
      </section>

      <div className="encabezado">
        <h2 className="marcador">Servicios</h2>
        <p>Todo lo que necesitas,<br />sin salir de la app</p>
      </div>
      <section className="servicios">
        {SERVICIOS.map((servicio) => (
          <Servicio key={servicio.vista} {...servicio} alTocar={() => ir(servicio.vista)} />
        ))}
      </section>

      <section>
        <div className="encabezado"><h2 className="marcador suave">Movimientos</h2></div>
        {error && <p className="error" role="alert">{error}</p>}
        {movimientos?.length === 0 && <p className="vacio">Aquí aparecerán tus envíos y lo que recibas.</p>}
        <ul className="movimientos">
          {movimientos?.map((m) => (
            <Movimiento key={m.transferenciaId} movimiento={m} alAbrir={(envio) => ir('comprobante', { envio })} />
          ))}
        </ul>
      </section>
    </main>
  );
}

function Servicio({ vista, titulo, detalle, oscura, alTocar }) {
  return (
    <button className={`servicio ${oscura ? 'oscura' : ''}`} onClick={alTocar}>
      <Dibujo nombre={`servicio-${vista}`} />
      <strong>{titulo.map((linea) => <span key={linea}>{linea} </span>)}</strong>
      <small>{detalle}</small>
      <Flecha />
    </button>
  );
}
