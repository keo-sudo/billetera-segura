import { QRCodeSVG } from 'qrcode.react';
import { useState } from 'react';
import { pedir } from './api.js';
import { useDemo } from './Demo.jsx';
import { fecha, soles } from './formato.js';
import { Cabecera, Dibujo } from './Piezas.jsx';
import { Resultado } from './Verificar.jsx';

/** Reto de la demo: dos capturas casi iguales y solo una es real. Las verifica el mismo servidor de siempre. */
export default function Capturas({ alVolver }) {
  const { datos, marcar } = useDemo();
  const [resultado, setResultado] = useState(null);
  const [error, setError] = useState('');

  async function verificar(codigo) {
    setError('');
    try {
      const respuesta = await pedir('/comprobantes/verificar', { metodo: 'POST', cuerpo: { codigo } });
      if (respuesta.resultado === 'FALSO') marcar('falso');
      setResultado(respuesta);
    } catch (e) {
      setError(e.message);
    }
  }

  if (resultado) {
    return (
      <Resultado datos={resultado} alVolver={alVolver} alRepetir={() => setResultado(null)} otro="Ver la otra" />
    );
  }

  return (
    <main className="pantalla alta">
      <Cabecera alVolver={alVolver} etiqueta="Volver a los retos" titulo="Reto 4 de 4" />
      <h1 className="titular">Una de las dos<br /><span className="marcador">miente</span></h1>
      <p className="texto-guia">Luis dice que ya te pagó y te mandó estas capturas. Toca una para verificarla.</p>
      <section className="capturas">
        {datos?.capturas.map((captura) => (
          <button key={captura.codigo} onClick={() => verificar(captura.codigo)}>
            <Dibujo nombre="sello" />
            <strong>{soles(captura.montoEnLaImagen)}</strong>
            <small>de {captura.de}<br />{fecha(captura.fecha)}</small>
            <span><QRCodeSVG value={captura.codigo} size={96} fgColor="#111311" /></span>
          </button>
        ))}
      </section>
      <section className="pista">
        <Dibujo nombre="verificar-chico" />
        <p>A simple vista son iguales. El QR no se deja engañar.</p>
      </section>
      {error && <p className="error" role="alert">{error}</p>}
    </main>
  );
}
