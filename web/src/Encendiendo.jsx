import { useEffect, useState } from 'react';
import { Dibujo } from './Piezas.jsx';

// En tu PC el servidor es la ventana JAVA; en internet es el gratuito, que se duerme.
const EXPLICACION = import.meta.env.DEV
  ? 'Java está encendiendo. Tarda unos 30 segundos. Si no avanza, cierra la ventana JAVA y abre iniciar otra vez.'
  : 'El servidor es gratuito y se duerme cuando nadie entra. Tarda cerca de un minuto en despertar.';

/** El servidor gratuito se apaga cuando nadie entra. Si responde rapido, esta pantalla no llega a verse. */
export default function Encendiendo() {
  const [visible, setVisible] = useState(false);

  useEffect(() => {
    const espera = setTimeout(() => setVisible(true), 1200);
    return () => clearTimeout(espera);
  }, []);

  if (!visible) return null;
  return (
    <main className="encendiendo" role="status">
      <Dibujo nombre="encendiendo" />
      <h1 className="titular">Encendiendo<br /><span className="marcador">tu billetera</span></h1>
      <p>{EXPLICACION}</p>
      <div aria-hidden="true"><i /></div>
    </main>
  );
}
