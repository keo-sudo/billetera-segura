import { useState } from 'react';
import { pedir } from './api.js';
import { fecha, soles } from './formato.js';

/** El guardian decide sobre un envio retenido. Ve los motivos, pero nunca el saldo de la persona. */
export default function Revisar({ envio, alVolver }) {
  const [error, setError] = useState('');
  const [cargando, setCargando] = useState(false);

  async function decidir(accion) {
    setCargando(true);
    setError('');
    try {
      await pedir(`/guardian/envios/${envio.id}/${accion}`, { metodo: 'POST' });
      alVolver();
    } catch (e) {
      setError(e.message);
      setCargando(false);
    }
  }

  return (
    <main className="pantalla alta">
      <header className="cabecera">
        <button className="redondo" onClick={alVolver} aria-label="Volver al inicio">←</button>
      </header>
      <h1 className="titular mediano">Revisa este <span className="marcador">envío</span></h1>

      <section className="revision">
        <small>{envio.de} quiere enviar</small>
        <p>{soles(envio.monto)}</p>
        <small>a {envio.para}</small>
      </section>

      <section className="recibo motivos">
        <h2>Por qué se retuvo</h2>
        <ul>{envio.motivos.map((motivo) => <li key={motivo}>{motivo}</li>)}</ul>
        {envio.concepto && <p>Mensaje: {envio.concepto}</p>}
      </section>

      <p className="explica">
        {envio.esParaMi
          ? 'Este envío es para ti, por eso no puedes aprobarlo.'
          : `Llama a ${envio.de} antes de decidir.`}
      </p>
      <p className="nota">Si no respondes, el dinero vuelve el {fecha(envio.venceEn)}</p>

      {error && <p className="error" role="alert">{error}</p>}
      <footer className={envio.esParaMi ? 'pie' : 'pie dos'}>
        <button className="boton contorno" onClick={() => decidir('rechazar')} disabled={cargando}>Rechazar</button>
        {!envio.esParaMi && (
          <button className="boton principal" onClick={() => decidir('aprobar')} disabled={cargando}>Aprobar</button>
        )}
      </footer>
    </main>
  );
}
