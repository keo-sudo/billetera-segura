import { useEffect, useState } from 'react';
import { haySesion, salir } from './api.js';
import Comprobante from './Comprobante.jsx';
import Entrar from './Entrar.jsx';
import Enviar from './Enviar.jsx';
import Inicio from './Inicio.jsx';

const INICIO = { nombre: 'inicio' };

export default function App() {
  const [dentro, setDentro] = useState(haySesion);
  const [aviso, setAviso] = useState('');
  const [vista, setVista] = useState(INICIO);

  useEffect(() => {
    const alVencer = () => {
      setAviso('Tu sesión terminó. Entra otra vez');
      setVista(INICIO);
      setDentro(false);
    };
    window.addEventListener('sesion-vencida', alVencer);
    return () => window.removeEventListener('sesion-vencida', alVencer);
  }, []);

  // Al cambiar de pantalla, vuelve arriba. Las llaves evitan devolverle un valor a React.
  useEffect(() => {
    window.scrollTo(0, 0);
  }, [vista, dentro]);

  function alEntrar() {
    setAviso('');
    setVista(INICIO);
    setDentro(true);
  }

  function alSalir() {
    salir();
    setVista(INICIO);
    setDentro(false);
  }

  const volver = () => setVista(INICIO);

  function pantalla() {
    if (!dentro) return <Entrar aviso={aviso} alEntrar={alEntrar} />;
    if (vista.nombre === 'enviar') {
      return (
        <Enviar
          cuenta={vista.cuenta}
          alVolver={volver}
          alEnviado={(envio) => setVista({ nombre: 'comprobante', envio })}
        />
      );
    }
    if (vista.nombre === 'comprobante') return <Comprobante envio={vista.envio} alVolver={volver} />;
    return <Inicio alSalir={alSalir} alEnviar={(cuenta) => setVista({ nombre: 'enviar', cuenta })} />;
  }

  return <div className="telefono">{pantalla()}</div>;
}