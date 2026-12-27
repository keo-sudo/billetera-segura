import { QRCodeSVG } from 'qrcode.react';
import { useState } from 'react';
import { celularConEspacios } from './formato.js';
import { Cabecera, Dibujo, Flecha } from './Piezas.jsx';
import usePedir from './usePedir.js';

export default function Recibir({ alVolver, alVerificar }) {
  const { datos: yo, error } = usePedir('/auth/yo');
  const [copiado, setCopiado] = useState(false);
  const enlace = `${window.location.origin}/?enviar=${yo?.celular}`;

  async function copiar() {
    try {
      await navigator.clipboard.writeText(enlace);
      setCopiado(true);
    } catch {
      setCopiado(false);
    }
  }

  return (
    <main className="pantalla">
      <Cabecera alVolver={alVolver} />
      <h1 className="titular">Recibe<br />con <span className="marcador">tu QR</span></h1>

      {error && <p className="error" role="alert">{error}</p>}
      {!yo && !error && <p role="status">Cargando…</p>}
      {yo && !yo.celular && (
        <p className="vacio">Tu cuenta no tiene celular, así que no puede recibir con QR.</p>
      )}
      {yo?.celular && (
        <>
          <section className="qr">
            <Dibujo nombre="recibir" />
            <div>
              <QRCodeSVG value={enlace} size={180} fgColor="#111311" title={`QR para enviarle a ${yo.nombre}`} />
            </div>
            <strong>{yo.nombre}</strong>
            <span>{celularConEspacios(yo.celular)}</span>
          </section>
          <p className="nota">Escanéalo con la cámara del celular para enviarme dinero ficticio</p>
        </>
      )}
      <button className="acceso" onClick={alVerificar}>
        <Dibujo nombre="verificar-chico" />
        <span><strong>Verificar un pago</strong><small>¿Te mostraron una captura?</small></span>
        <Flecha />
      </button>
      {yo?.celular && (
        <button className="boton contorno" onClick={copiar}>{copiado ? 'Enlace copiado' : 'Copiar enlace'}</button>
      )}
    </main>
  );
}