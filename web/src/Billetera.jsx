import { useEffect, useState } from 'react';
import { obtenerCuenta } from './api.js';
import Capturas from './Capturas.jsx';
import Compartir from './Compartir.jsx';
import Comprobante from './Comprobante.jsx';
import Contactos from './Contactos.jsx';
import CrearPin from './CrearPin.jsx';
import Enviar from './Enviar.jsx';
import Guardian from './Guardian.jsx';
import Historial from './Historial.jsx';
import Icono from './Icono.jsx';
import Inicio from './Inicio.jsx';
import Perfil from './Perfil.jsx';
import Recibir from './Recibir.jsx';
import { Retos } from './Retos.jsx';
import Revisar from './Revisar.jsx';
import Verificar from './Verificar.jsx';

const PESTANAS = [
  { nombre: 'inicio', texto: 'Inicio' },
  { nombre: 'historial', texto: 'Historial' },
  { nombre: 'perfil', texto: 'Perfil' },
];

// Un QR abre la app con ?enviar=9XXXXXXXX. Solo llena el celular: el envio siempre se confirma a mano.
function vistaInicial() {
  const celular = new URLSearchParams(window.location.search).get('enviar') ?? '';
  return /^9\d{8}$/.test(celular) ? { nombre: 'enviar', celular } : { nombre: 'inicio' };
}

export default function Billetera({ inicial, alSalir, alCrearPin, alBloquear }) {
  const [vista, setVista] = useState(() => inicial ?? vistaInicial());
  const [cuenta, setCuenta] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    window.history.replaceState(null, '', window.location.pathname);
  }, []);

  // En cada cambio de pantalla vuelve arriba y actualiza el saldo.
  useEffect(() => {
    window.scrollTo(0, 0);
    let vigente = true;
    obtenerCuenta().then(
      (mia) => {
        if (vigente) setCuenta(mia);
      },
      (e) => {
        if (vigente) setError(e.message);
      },
    );
    return () => {
      vigente = false;
    };
  }, [vista]);

  const ir = (nombre, extra = {}) => setVista({ nombre, ...extra });
  const volver = () => ir('inicio');

  if (!cuenta) {
    return (
      <main className="pantalla">
        {error
          ? (
            <>
              <p className="error" role="alert">{error}</p>
              <button className="boton principal" onClick={() => window.location.reload()}>Reintentar</button>
            </>
          )
          : <p role="status">Cargando tu cuenta…</p>}
      </main>
    );
  }

  function pantalla() {
    switch (vista.nombre) {
      case 'enviar':
        return (
          <Enviar
            cuenta={cuenta}
            celularInicial={vista.celular}
            alVolver={volver}
            alEnviado={(envio) => ir('comprobante', { envio })}
          />
        );
      case 'comprobante':
        return (
          <Comprobante
            envio={vista.envio}
            alVolver={() => ir(vista.desde ?? 'inicio')}
            alCompartir={() => ir('compartir', { envio: vista.envio, desde: vista.desde })}
          />
        );
      case 'compartir':
        return (
          <Compartir
            envio={vista.envio}
            titular={cuenta.titular}
            alVolver={() => ir('comprobante', { envio: { ...vista.envio, estado: 'COMPLETADA' }, desde: vista.desde })}
          />
        );
      case 'retos':
        return <Retos ir={ir} alBloquear={alBloquear} />;
      case 'capturas':
        return <Capturas alVolver={() => ir('retos')} />;
      case 'verificar':
        return <Verificar alVolver={volver} />;
      case 'historial':
        return <Historial cuenta={cuenta} ir={ir} />;
      case 'contactos':
        return <Contactos ir={ir} />;
      case 'recibir':
        return <Recibir alVolver={volver} alVerificar={() => ir('verificar')} />;
      case 'perfil':
        return <Perfil alSalir={alSalir} ir={ir} />;
      case 'guardian':
        return <Guardian actual={vista.actual} alVolver={() => ir('perfil')} />;
      case 'revisar':
        return <Revisar envio={vista.envio} alVolver={volver} />;
      case 'pin':
        return (
          <CrearPin
            yaTiene={vista.yaTiene}
            alVolver={() => ir('perfil')}
            alGuardar={() => {
              alCrearPin();
              ir('perfil');
            }}
          />
        );
      default:
        return <Inicio cuenta={cuenta} ir={ir} />;
    }
  }

  const conBarra = PESTANAS.some((p) => p.nombre === vista.nombre);
  return (
    <div className="marco">
      {pantalla()}
      {conBarra && (
        <nav className="barra" aria-label="Principal">
          {PESTANAS.map(({ nombre, texto }) => (
            <button
              key={nombre}
              onClick={() => ir(nombre)}
              aria-current={vista.nombre === nombre ? 'page' : undefined}
            >
              <Icono nombre={nombre} />
              {texto}
            </button>
          ))}
        </nav>
      )}
    </div>
  );
}