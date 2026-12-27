import { QRCodeSVG } from 'qrcode.react';
import { useState } from 'react';
import { celularConEspacios } from './formato.js';
import usePedir from './usePedir.js';

export default function Recibir({ alVolver }) {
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
      <header className="cabecera">
        <button className="redondo" onClick={alVolver} aria-label="Volver al inicio">←</button>
      </header>
      <h1 className="titular mediano">Recibe con <span className="marcador">QR</span></h1>

      {error && <p className="error" role="alert">{error}</p>}
      {!yo && !error && <p role="status">Cargando…</p>}
      {yo && !yo.celular && (
        <p className="vacio">Tu cuenta no tiene celular, así que no puede recibir con QR.</p>
      )}
      {yo?.celular && (
        <>
          <section className="qr">
            <div>
              <QRCodeSVG value={enlace} size={220} fgColor="#111311" title={`QR para enviarle a ${yo.nombre}`} />
            </div>
            <strong>{yo.nombre}</strong>
            <span>{celularConEspacios(yo.celular)}</span>
          </section>
          <p className="nota">Escanéalo con la cámara del celular para enviarme dinero ficticio</p>
          <button className="boton contorno" onClick={copiar}>{copiado ? 'Enlace copiado' : 'Copiar enlace'}</button>
        </>
      )}
    </main>
  );
}