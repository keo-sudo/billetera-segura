import { useEffect, useState } from 'react';
import { haySesion, salir } from './api.js';
import Billetera from './Billetera.jsx';
import Entrar from './Entrar.jsx';

export default function App() {
  const [dentro, setDentro] = useState(haySesion);
  const [aviso, setAviso] = useState('');

  useEffect(() => {
    const alVencer = () => {
      setAviso('Tu sesión terminó. Entra otra vez');
      setDentro(false);
    };
    window.addEventListener('sesion-vencida', alVencer);
    return () => window.removeEventListener('sesion-vencida', alVencer);
  }, []);

  function alEntrar() {
    setAviso('');
    setDentro(true);
  }

  function alSalir() {
    salir();
    setDentro(false);
  }

  return (
    <div className="telefono">
      {dentro ? <Billetera alSalir={alSalir} /> : <Entrar aviso={aviso} alEntrar={alEntrar} />}
    </div>
  );
}