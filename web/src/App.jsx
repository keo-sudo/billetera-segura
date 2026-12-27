import { useEffect, useState } from 'react';
import { haySesion, pedir, salir } from './api.js';
import Billetera from './Billetera.jsx';
import Entrar from './Entrar.jsx';
import Pin from './Pin.jsx';

const SIN_USO_MAXIMO = 2 * 60 * 1000;

export default function App() {
  // cargando, entrar, pin o dentro
  const [pantalla, setPantalla] = useState(haySesion() ? 'cargando' : 'entrar');
  const [tienePin, setTienePin] = useState(false);
  const [aviso, setAviso] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    const alVencer = () => {
      setAviso('Tu sesión terminó. Entra otra vez');
      setPantalla('entrar');
    };
    window.addEventListener('sesion-vencida', alVencer);
    return () => window.removeEventListener('sesion-vencida', alVencer);
  }, []);

  function abrir(pidePin) {
    setAviso('');
    setTienePin(pidePin);
    setPantalla(pidePin ? 'pin' : 'dentro');
  }

  // Al recargar la pagina con la sesion abierta, vuelve a pedir el PIN.
  useEffect(() => {
    if (!haySesion()) return;
    pedir('/pin').then(
      ({ configurado }) => abrir(configurado),
      (e) => {
        if (e.estado !== 401) setError(e.message);
      },
    );
  }, []);

  // Se bloquea sola tras 2 minutos sin uso.
  useEffect(() => {
    if (!tienePin || pantalla !== 'dentro') return undefined;
    let ultimoUso = Date.now();
    const revisar = () => {
      if (Date.now() - ultimoUso >= SIN_USO_MAXIMO) setPantalla('pin');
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
  }, [tienePin, pantalla]);

  function alSalir() {
    salir();
    setTienePin(false);
    setPantalla('entrar');
  }

  return (
    <div className="telefono">
      {pantalla === 'cargando' && (
        <main className="pantalla">
          {error
            ? (
              <>
                <p className="error" role="alert">{error}</p>
                <button className="boton principal" onClick={() => window.location.reload()}>Reintentar</button>
              </>
            )
            : <p role="status">Abriendo…</p>}
        </main>
      )}
      {pantalla === 'entrar' && <Entrar aviso={aviso} alEntrar={abrir} />}
      {pantalla === 'pin' && <Pin alAbrir={() => setPantalla('dentro')} />}
      {pantalla === 'dentro' && <Billetera alSalir={alSalir} alCrearPin={() => setTienePin(true)} />}
    </div>
  );
}
