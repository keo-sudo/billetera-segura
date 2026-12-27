import { QRCodeCanvas } from 'qrcode.react';
import { useRef, useState } from 'react';
import { fecha, soles } from './formato.js';
import { Cabecera, Dibujo } from './Piezas.jsx';
import usePedir from './usePedir.js';

/** Comprobante con el QR sellado por el servidor. Editar la imagen no cambia lo que dice el QR. */
export default function Compartir({ envio, titular, alVolver }) {
  const { datos, error } = usePedir(`/transferencias/${envio.id}/comprobante`);
  const [falla, setFalla] = useState('');
  const qr = useRef(null);
  const de = envio.recibido ? envio.nombre : titular;
  const para = envio.recibido ? titular : envio.nombre;

  async function compartir() {
    setFalla('');
    try {
      const imagen = await dibujar({ de, para, monto: soles(envio.monto), cuando: fecha(envio.creadaEn), qr: qr.current });
      const archivo = new File([imagen], 'comprobante.png', { type: 'image/png' });
      if (navigator.canShare?.({ files: [archivo] })) {
        await navigator.share({ files: [archivo] });
      } else {
        descargar(archivo);
      }
    } catch (e) {
      // AbortError: la persona cerro la ventana de compartir.
      if (e.name !== 'AbortError') setFalla('No se pudo crear la imagen');
    }
  }

  return (
    <main className="pantalla alta">
      <Cabecera alVolver={alVolver} titulo="Tu comprobante" etiqueta="Volver" />
      <section className="sellado">
        <Dibujo nombre="comprobante" clase="fondo" />
        <Dibujo nombre="sello" />
        <h1>{envio.recibido ? 'Dinero recibido' : 'Envío listo'}</h1>
        <p className="total">{soles(envio.monto)}</p>
        <p>de {de} para {para}<br />{fecha(envio.creadaEn)}</p>
        <div className="codigo">
          {datos
            ? <QRCodeCanvas ref={qr} value={datos.codigo} size={480} level="M" fgColor="#111311" title="QR del comprobante" />
            : <span role="status">{error ? '' : 'Sellando…'}</span>}
        </div>
        <small>Verifícalo en BilleteraSegura</small>
      </section>
      <p className="nota">El QR lleva el monto real, aunque editen la captura</p>
      {(error || falla) && <p className="error" role="alert">{error || falla}</p>}
      <footer className="pie dos">
        <button className="boton contorno" onClick={alVolver}>Volver</button>
        <button className="boton principal" onClick={compartir} disabled={!datos}>Compartir</button>
      </footer>
    </main>
  );
}

function descargar(archivo) {
  const enlace = document.createElement('a');
  enlace.href = URL.createObjectURL(archivo);
  enlace.download = archivo.name;
  enlace.click();
  setTimeout(() => URL.revokeObjectURL(enlace.href), 1000);
}

async function dibujar({ de, para, monto, cuando, qr }) {
  await document.fonts.ready;
  const sello = new Image();
  sello.src = '/dibujos/sello.svg';
  await sello.decode();

  const lienzo = document.createElement('canvas');
  lienzo.width = 800;
  lienzo.height = 1180;
  const c = lienzo.getContext('2d');
  c.fillStyle = '#111311';
  c.fillRect(0, 0, 800, 1180);
  c.drawImage(sello, 306, 60, 188, 175);
  c.textAlign = 'center';
  // El cuarto dato es el ancho maximo: un nombre largo se comprime y no se corta.
  const escribir = (texto, y, estilo, color = '#ffffff') => {
    c.font = `${estilo} Onest, sans-serif`;
    c.fillStyle = color;
    c.fillText(texto, 400, y, 700);
  };
  escribir('Envío listo', 290, '600 36px');
  escribir(monto, 390, '700 92px');
  escribir(`de ${de} para ${para}`, 448, '400 30px', '#d6dad1');
  escribir(cuando, 490, '400 30px', '#d6dad1');
  c.fillStyle = '#ffffff';
  c.beginPath();
  c.roundRect(130, 530, 540, 540, 44);
  c.fill();
  c.imageSmoothingEnabled = false;
  c.drawImage(qr, 160, 560, 480, 480);
  escribir('Verifícalo en BilleteraSegura', 1130, '600 30px', '#b9f33f');
  return new Promise((listo, fallo) => {
    lienzo.toBlob((blob) => (blob ? listo(blob) : fallo(new Error('Sin imagen'))), 'image/png');
  });
}
