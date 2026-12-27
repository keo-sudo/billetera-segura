import { useState } from 'react';
import { pedir } from './api.js';
import { useDemo } from './Demo.jsx';
import { fecha, iniciales, soles } from './formato.js';
import { Cabecera, Dibujo } from './Piezas.jsx';

/** El guardian decide sobre un envio retenido. Ve los motivos, pero nunca el saldo de la persona. */
export default function Revisar({ envio, alVolver }) {
  const { marcar } = useDemo();
  const [error, setError] = useState('');
  const [cargando, setCargando] = useState(false);

  async function decidir(accion) {
    setCargando(true);
    setError('');
    try {
      await pedir(`/guardian/envios/${envio.id}/${accion}`, { metodo: 'POST' });
      marcar('estafa', accion === 'rechazar' ? 'bien' : 'mal');
      alVolver();
    } catch (e) {
      setError(e.message);
      setCargando(false);
    }
  }

  return (
    <main className="pantalla alta">
      <Cabecera alVolver={alVolver} />
      <h1 className="titular">Revisa este<br /><span className="marcador">envío</span></h1>

      <section className="revision">
        <Dibujo nombre="revisar" clase="fondo" />
        <div aria-hidden="true">
          <span className="avatar claro">{iniciales(envio.de)}</span>
          <Dibujo nombre="avion" />
          <span className="avatar blanco">{iniciales(envio.para)}</span>
        </div>
        <small>{envio.de} quiere enviarle a {envio.para}</small>
        <p>{soles(envio.monto)}</p>
      </section>

      <section className="motivos">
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
        <button className="boton contorno rojo" onClick={() => decidir('rechazar')} disabled={cargando}>Rechazar</button>
        {!envio.esParaMi && (
          <button className="boton principal" onClick={() => decidir('aprobar')} disabled={cargando}>Aprobar</button>
        )}
      </footer>
    </main>
  );
}
