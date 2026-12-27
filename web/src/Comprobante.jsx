import { useEffect, useState } from 'react';
import { pedir } from './api.js';
import { celularConEspacios, fecha, iniciales, soles } from './formato.js';

const TITULOS = {
  EN_ESPERA: 'En camino',
  RETENIDA: 'En revisión',
  DESHECHA: 'Envío deshecho',
  RECHAZADA: 'Envío rechazado',
};

const DIBUJOS = {
  COMPLETADA: 'M147 112l16 16 31-34',
  EN_ESPERA: 'M170 84v28l18 12',
  RETENIDA: 'M170 84v28l18 12',
  DESHECHA: 'M152 93l36 36M188 93l-36 36',
  RECHAZADA: 'M152 93l36 36M188 93l-36 36',
};

function segundosHasta(momento) {
  return Math.max(0, Math.ceil((new Date(momento) - Date.now()) / 1000));
}

const reloj = (segundos) => `${Math.floor(segundos / 60)}:${String(segundos % 60).padStart(2, '0')}`;

export default function Comprobante({ envio, alVolver }) {
  const { recibido } = envio;
  const [estado, setEstado] = useState(envio.estado);
  const [faltan, setFaltan] = useState(() => segundosHasta(envio.llegaEn));
  const [cargando, setCargando] = useState(false);
  const [error, setError] = useState('');
  const [copiado, setCopiado] = useState(false);

  const enEspera = estado === 'EN_ESPERA';
  const completada = estado === 'COMPLETADA';
  const sePuedeDeshacer = enEspera && !recibido && faltan > 0;
  const sePuedeCancelar = estado === 'RETENIDA' && !recibido;
  const operacion = envio.id.slice(0, 8).toUpperCase();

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
    } catch (e) {
      setError(e.message);
    }
    setCargando(false);
  }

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
      <section className="exito">
        <svg viewBox="0 0 342 220" fill="none" aria-hidden="true">
          <ellipse cx="171" cy="112" rx="146" ry="46" transform="rotate(-14 171 112)" />
          <ellipse cx="171" cy="112" rx="146" ry="46" transform="rotate(20 171 112)" />
          <circle className="sombra" cx="177" cy="117" r="52" />
          <circle className="frente" cx="170" cy="111" r="52" />
          <path d={DIBUJOS[estado]} />
        </svg>
        <h1>{TITULOS[estado] ?? (recibido ? 'Dinero recibido' : 'Envío listo')}</h1>
        <p>{soles(envio.monto)}</p>
        {enEspera && <p className="cuenta">{faltan > 0 ? `Llega en ${reloj(faltan)}` : 'Está llegando…'}</p>}
      </section>

      {texto && <p className="explica" role="status">{texto}</p>}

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
        {completada && (
          <button className="boton contorno" onClick={compartir}>{copiado ? 'Copiado' : 'Compartir'}</button>
        )}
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