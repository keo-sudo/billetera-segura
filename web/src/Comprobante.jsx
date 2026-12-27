import { useEffect, useState } from 'react';
import { pedir } from './api.js';
import { useDemo } from './Demo.jsx';
import { celularConEspacios, fecha, iniciales, soles } from './formato.js';
import { Persona, Portada } from './Piezas.jsx';
import usePanel from './usePanel.js';

const ESTADOS = {
  COMPLETADA: { titulo: 'Envío listo', dibujo: 'envio-listo' },
  EN_ESPERA: { titulo: 'En camino', dibujo: 'en-camino' },
  RETENIDA: { titulo: 'En revisión', dibujo: 'en-revision' },
  DESHECHA: { titulo: 'Envío deshecho', dibujo: 'deshecho' },
  RECHAZADA: { titulo: 'Envío rechazado', dibujo: 'rechazado' },
};

function segundosHasta(momento) {
  return Math.max(0, Math.ceil((new Date(momento) - Date.now()) / 1000));
}

const reloj = (segundos) => `${Math.floor(segundos / 60)}:${String(segundos % 60).padStart(2, '0')}`;

export default function Comprobante({ envio, alVolver, alCompartir }) {
  const { recibido } = envio;
  const { marcar } = useDemo();
  const [estado, setEstado] = useState(envio.estado);
  const [faltan, setFaltan] = useState(() => segundosHasta(envio.llegaEn));
  const [cargando, setCargando] = useState(false);
  const [error, setError] = useState('');

  const enEspera = estado === 'EN_ESPERA';
  const completada = estado === 'COMPLETADA';
  const sePuedeDeshacer = enEspera && !recibido && faltan > 0;
  const sePuedeCancelar = estado === 'RETENIDA' && !recibido;
  const { titulo, dibujo } = ESTADOS[estado];

  useEffect(() => {
    if (!enEspera) return undefined;
    const intervalo = setInterval(() => setFaltan(segundosHasta(envio.llegaEn)), 1000);
    return () => clearInterval(intervalo);
  }, [enEspera, envio.llegaEn]);

  // Al llegar a cero lo entrega, para que el comprobante quede actualizado.
  useEffect(() => {
    if (enEspera && !recibido && faltan === 0) resolver('entregar');
  }, [enEspera, recibido, faltan]);

  async function resolver(accion) {
    setCargando(true);
    setError('');
    try {
      const respuesta = await pedir(`/transferencias/${envio.id}/${accion}`, { metodo: 'POST' });
      setEstado(respuesta.estado);
      if (respuesta.estado === 'DESHECHA') marcar('deshacer');
    } catch (e) {
      setError(e.message);
    }
    setCargando(false);
  }

  function explicacion() {
    if (enEspera && recibido) return 'Todavía no es tuyo: quien lo envió puede deshacerlo. Espera a que llegue.';
    if (estado === 'RETENIDA') return 'Lo retuvimos porque se ve inusual. Si nadie lo aprueba en 24 horas, el dinero vuelve a tu cuenta.';
    if (estado === 'DESHECHA') return 'El dinero volvió completo a tu cuenta.';
    if (estado === 'RECHAZADA') return 'No se completó por seguridad. El dinero volvió a tu cuenta.';
    return '';
  }

  const texto = explicacion();
  return (
    <main className="pantalla alta">
      <Portada dibujo={dibujo}>
        <h1>{completada && recibido ? 'Dinero recibido' : titulo}</h1>
        <p>{soles(envio.monto)}</p>
        {enEspera && <small>{faltan > 0 ? `Llega en ${reloj(faltan)}` : 'Está llegando…'}</small>}
        {sePuedeCancelar && <QuienRevisa />}
      </Portada>

      {texto && <p className="explica" role="status">{texto}</p>}

      <section className="recibo">
        <Persona nombre={envio.nombre} detalle={recibido ? 'De' : 'Para'} inicial={iniciales(envio.nombre)} />
        <dl>
          {envio.celular && <div><dt>Celular</dt><dd>{celularConEspacios(envio.celular)}</dd></div>}
          {envio.concepto && <div><dt>Mensaje</dt><dd>{envio.concepto}</dd></div>}
          <div><dt>Fecha</dt><dd>{fecha(envio.creadaEn)}</dd></div>
          <div><dt>Operación</dt><dd>{envio.id.slice(0, 8).toUpperCase()}</dd></div>
        </dl>
      </section>

      <p className="nota">Dinero ficticio, sin valor real</p>
      {error && <p className="error" role="alert">{error}</p>}

      <footer className={completada || sePuedeDeshacer || sePuedeCancelar ? 'pie dos' : 'pie'}>
        {sePuedeDeshacer && (
          <button className="boton contorno" onClick={() => resolver('deshacer')} disabled={cargando}>
            Deshacer
          </button>
        )}
        {sePuedeCancelar && (
          <button className="boton contorno" onClick={() => resolver('deshacer')} disabled={cargando}>
            Cancelar envío
          </button>
        )}
        {completada && <button className="boton contorno" onClick={alCompartir}>Compartir</button>}
        {sePuedeDeshacer ? (
          <button className="boton principal" onClick={() => resolver('entregar')} disabled={cargando}>
            Enviar ya
          </button>
        ) : (
          <button className="boton principal" onClick={alVolver}>Volver</button>
        )}
      </footer>
    </main>
  );
}

function QuienRevisa() {
  const { panel } = usePanel();
  return panel?.miGuardian?.aceptado ? <small>Lo revisa tu guardián</small> : null;
}
