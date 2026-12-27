import { useEffect, useState } from 'react';
import { obtenerCuenta, pedir } from './api.js';
import { fecha, iniciales, soles } from './formato.js';

export default function Inicio({ alSalir, alEnviar }) {
  const [cuenta, setCuenta] = useState(null);
  const [movimientos, setMovimientos] = useState([]);
  const [visible, setVisible] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let vigente = true;
    async function cargar() {
      try {
        const mia = await obtenerCuenta();
        const lista = await pedir(`/cuentas/${mia.id}/movimientos?tamano=5`);
        if (!vigente) return;
        setCuenta(mia);
        setMovimientos(lista);
      } catch (e) {
        if (vigente) setError(e.message);
      }
    }
    cargar();
    return () => {
      vigente = false;
    };
  }, []);

  if (error) {
    return (
      <main className="pantalla">
        <p className="error" role="alert">{error}</p>
        <button className="boton principal" onClick={() => window.location.reload()}>Reintentar</button>
      </main>
    );
  }
  if (!cuenta) return <main className="pantalla"><p role="status">Cargando tu cuenta…</p></main>;

  return (
    <main className="pantalla">
      <header className="cabecera">
        <div>
          <p>Hola de nuevo,</p>
          <h1>{cuenta.titular}</h1>
        </div>
        <button className="borde" onClick={alSalir}>Salir</button>
      </header>

      <section className="saldo" aria-label="Saldo">
        <Orbitas />
        <div className="saldo-fila">
          <span>Saldo disponible</span>
          <button className="ojo" onClick={() => setVisible(!visible)}>{visible ? 'Ocultar' : 'Mostrar'}</button>
        </div>
        <p className="saldo-monto">{visible ? soles(cuenta.saldo) : 'S/ ••••••'}</p>
        <span className="etiqueta">Dinero ficticio</span>
      </section>

      <button className="boton principal con-flecha" onClick={() => alEnviar(cuenta)}>
        Enviar dinero
        <span aria-hidden="true">→</span>
      </button>

      <section>
        <h2 className="marcador subtitulo">Movimientos</h2>
        {movimientos.length === 0
          ? <p className="vacio">Aquí aparecerán tus envíos y lo que recibas.</p>
          : (
            <ul className="movimientos">
              {movimientos.map((m) => <Movimiento key={m.transferenciaId} movimiento={m} />)}
            </ul>
          )}
      </section>
    </main>
  );
}

function Movimiento({ movimiento }) {
  const recibido = movimiento.tipo === 'RECIBIDA';
  return (
    <li>
      <span className={`avatar ${recibido ? 'claro' : ''}`} aria-hidden="true">
        {iniciales(movimiento.contraparte)}
      </span>
      <div>
        <strong>{movimiento.contraparte}</strong>
        <small>{fecha(movimiento.fecha)}</small>
      </div>
      <b className={recibido ? 'entra' : ''}>{recibido ? '+' : '−'} {soles(movimiento.monto)}</b>
    </li>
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