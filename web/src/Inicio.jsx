import { useState } from 'react';
import Avisos from './Avisos.jsx';
import { soles } from './formato.js';
import Icono from './Icono.jsx';
import Movimiento from './Movimiento.jsx';
import usePedir from './usePedir.js';

export default function Inicio({ cuenta, ir }) {
  const [visible, setVisible] = useState(true);
  const { datos: movimientos, error } = usePedir(`/cuentas/${cuenta.id}/movimientos?tamano=5`);

  return (
    <main className="pantalla">
      <header className="cabecera">
        <div>
          <p>Hola de nuevo,</p>
          <h1>{cuenta.titular}</h1>
        </div>
      </header>
      <Avisos ir={ir} />

      <section className="saldo" aria-label="Saldo">
        <Orbitas />
        <div className="saldo-fila">
          <span>Saldo disponible</span>
          <button className="ojo" onClick={() => setVisible(!visible)}>{visible ? 'Ocultar' : 'Mostrar'}</button>
        </div>
        <p className="saldo-monto">{visible ? soles(cuenta.saldo) : 'S/ ••••••'}</p>
        <span className="etiqueta">Dinero ficticio</span>
      </section>

      <section className="tarjetas" aria-label="Operaciones">
        <button className="tarjeta verde" onClick={() => ir('enviar')}>
          Enviar<br />dinero
          <span className="circulo"><Icono nombre="enviar" tamano={18} /></span>
        </button>
        <button className="tarjeta" onClick={() => ir('recibir')}>
          Recibir<br />con QR
          <span className="circulo"><Icono nombre="qr" tamano={18} /></span>
        </button>
        <button className="tarjeta chica" onClick={() => ir('contactos')}>
          <Icono nombre="contactos" tamano={22} />Contactos
        </button>
        <button className="tarjeta chica" onClick={() => ir('historial')}>
          <Icono nombre="recibos" tamano={22} />Recibos
        </button>
      </section>

      <section>
        <h2 className="marcador subtitulo">Movimientos</h2>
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

function Orbitas() {
  return (
    <svg className="orbitas" viewBox="0 0 210 190" fill="none" aria-hidden="true">
      <ellipse cx="112" cy="95" rx="92" ry="36" transform="rotate(-24 112 95)" />
      <ellipse cx="112" cy="95" rx="92" ry="36" transform="rotate(32 112 95)" />
      <circle className="sombra" cx="112" cy="95" r="34" />
      <circle className="frente" cx="107" cy="91" r="34" />
      <text x="107" y="100" textAnchor="middle">S/</text>
    </svg>
  );
}