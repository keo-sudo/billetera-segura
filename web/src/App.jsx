import { useCallback, useEffect, useState } from 'react';
import { bloquearSesion, cerrarSesion, haySesion, pedir } from './api.js';
import Billetera from './Billetera.jsx';
import { useDemo } from './Demo.jsx';
import Encendiendo from './Encendiendo.jsx';
import Entrar from './Entrar.jsx';
import Pin from './Pin.jsx';
import Presentacion from './Presentacion.jsx';

const SIN_USO_MAXIMO = 2 * 60 * 1000;
const REINTENTAR_CADA = 3000;
// En tu PC la presentacion se ve con http://localhost:5173/?presentacion
const SOLO_PRESENTACION = import.meta.env.DEV && new URLSearchParams(window.location.search).has('presentacion');
const ES_PUBLICA = import.meta.env.PROD || SOLO_PRESENTACION;

export default function App() {
  // cargando, entrar, pin o dentro
  const [pantalla, setPantalla] = useState('cargando');
  const [registroAbierto, setRegistroAbierto] = useState(true);
  const [tienePin, setTienePin] = useState(false);
  const [vista, setVista] = useState();
  const [aviso, setAviso] = useState('');
  const { terminar } = useDemo();

  useEffect(() => {
    const alVencer = () => {
      setAviso('Tu sesión terminó. Entra otra vez');
      terminar();
      setPantalla('entrar');
    };
    window.addEventListener('sesion-vencida', alVencer);
    return () => window.removeEventListener('sesion-vencida', alVencer);
  }, [terminar]);

  const abrir = useCallback((pidePin) => {
    setAviso('');
    setVista(undefined);
    setTienePin(pidePin);
    setPantalla(pidePin ? 'pin' : 'dentro');
  }, []);

  // Espera a que el servidor responda. Si habia una sesion abierta, vuelve a pedir el PIN.
  useEffect(() => {
    let vigente = true;
    let espera;
    async function conectar() {
      let encendido = false;
      try {
        const estado = await pedir('/demo', { conSesion: false });
        encendido = true;
        const pin = haySesion() ? await pedir('/pin') : null;
        if (!vigente) return;
        setRegistroAbierto(estado.registroAbierto);
        if (pin?.configurado) bloquearSesion();
        if (pin) abrir(pin.configurado);
        else setPantalla('entrar');
      } catch (e) {
        // Si el servidor ya responde, un 401 es que la sesion vencio: la entrada se muestra sola.
        if (vigente && !(encendido && e.estado === 401)) espera = setTimeout(conectar, REINTENTAR_CADA);
      }
    }
    conectar();
    return () => {
      vigente = false;
      clearTimeout(espera);
    };
  }, [abrir]);

  // No basta con tapar la pantalla: el servidor tambien anula el token.
  const bloquear = useCallback(() => {
    bloquearSesion();
    setPantalla('pin');
  }, []);

  // Se bloquea sola tras 2 minutos sin uso.
  useEffect(() => {
    if (!tienePin || pantalla !== 'dentro') return undefined;
    let ultimoUso = Date.now();
    const revisar = () => {
      if (Date.now() - ultimoUso >= SIN_USO_MAXIMO) bloquear();
    };
    const anotar = () => {
      ultimoUso = Date.now();
    };
    const intervalo = setInterval(revisar, 1000);
    // El celular pausa el intervalo con la pantalla apagada: se revisa al volver.
    document.addEventListener('visibilitychange', revisar);
    window.addEventListener('pointerdown', anotar);
    window.addEventListener('keydown', anotar);
    return () => {
      clearInterval(intervalo);
      document.removeEventListener('visibilitychange', revisar);
      window.removeEventListener('pointerdown', anotar);
      window.removeEventListener('keydown', anotar);
    };
  }, [tienePin, pantalla, bloquear]);

  // La demo entra directo a los retos, aunque su cuenta ya tenga PIN.
  function abrirDemo() {
    setAviso('');
    setVista({ nombre: 'retos' });
    setTienePin(true);
    setPantalla('dentro');
  }

  function alSalir() {
    cerrarSesion();
    terminar();
    setTienePin(false);
    setPantalla('entrar');
  }

  function bloquearDesdeReto() {
    setVista(undefined);
    bloquear();
  }

  // La version publica no crea cuentas: asi no guarda datos reales de nadie.
  const conPresentacion = ES_PUBLICA && (
    (pantalla === 'cargando' && !haySesion())
    || (pantalla === 'entrar' && (!registroAbierto || SOLO_PRESENTACION))
  );

  return (
    <div className="telefono">
      {conPresentacion && (
        <Presentacion listo={pantalla === 'entrar'} aviso={aviso} alEntrarDemo={abrirDemo} />
      )}
      {!conPresentacion && pantalla === 'cargando' && <Encendiendo />}
      {!conPresentacion && pantalla === 'entrar' && (
        <Entrar aviso={aviso} alEntrar={abrir} alEntrarDemo={abrirDemo} />
      )}
      {pantalla === 'pin' && <Pin alAbrir={() => setPantalla('dentro')} />}
      {pantalla === 'dentro' && (
        <Billetera inicial={vista} alSalir={alSalir} alCrearPin={() => setTienePin(true)} alBloquear={bloquearDesdeReto} />
      )}
    </div>
  );
}
