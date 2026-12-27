import { useEffect, useRef, useState } from 'react';
import { pedir } from './api.js';
import { fecha, iniciales, soles } from './formato.js';
import { Cabecera, Dibujo, Flecha, Persona, Portada } from './Piezas.jsx';

const LADO_MAXIMO = 1400;

/** Lee el QR de un comprobante y le pregunta al servidor si es real. */
export default function Verificar({ alVolver }) {
  const [camara, setCamara] = useState(false);
  const [resultado, setResultado] = useState(null);
  const [error, setError] = useState('');
  const [cargando, setCargando] = useState(false);

  async function comprobar(codigo) {
    setCamara(false);
    setCargando(true);
    setError('');
    try {
      // Un QR muy largo no es nuestro: se responde igual que con cualquier otro falso.
      setResultado(codigo.length > 300
        ? { resultado: 'FALSO' }
        : await pedir('/comprobantes/verificar', { metodo: 'POST', cuerpo: { codigo } }));
    } catch (e) {
      setError(e.message);
    }
    setCargando(false);
  }

  async function subir(evento) {
    const archivo = evento.target.files[0];
    evento.target.value = '';
    if (!archivo) return;
    setError('');
    try {
      const imagen = await createImageBitmap(archivo);
      const codigo = await leerQr(imagen, imagen.width, imagen.height);
      if (codigo) await comprobar(codigo);
      else setError('No encontramos un QR en esa imagen. Pide el comprobante completo.');
    } catch {
      setError('No pudimos abrir esa imagen');
    }
  }

  function otro() {
    setResultado(null);
    setError('');
  }

  if (resultado) return <Resultado datos={resultado} alVolver={alVolver} alRepetir={otro} />;

  return (
    <main className="pantalla alta">
      <Cabecera alVolver={camara ? () => setCamara(false) : alVolver} etiqueta="Volver" />
      {camara
        ? (
          <Camara
            alLeer={comprobar}
            alFallar={() => {
              setCamara(false);
              setError('No se pudo abrir la cámara. Prueba subiendo la captura.');
            }}
          />
        )
        : <Dibujo nombre="verificar" clase="banda clara" />}
      <h1 className="titular">Verifica<br /><span className="marcador">un pago</span></h1>
      <p className="texto-guia">
        {camara
          ? 'Apunta al QR del comprobante.'
          : 'No te fíes de la captura: el QR dice si el pago es real y si es para ti.'}
      </p>
      {cargando && <p role="status">Comprobando…</p>}
      {error && <p className="error" role="alert">{error}</p>}
      <footer className="pie">
        {!camara && (
          <button className="boton principal con-flecha" onClick={() => { setError(''); setCamara(true); }} disabled={cargando}>
            Escanear con la cámara<Flecha />
          </button>
        )}
        <label className="boton oscuro con-flecha">
          Subir la captura<Flecha />
          <input type="file" accept="image/*" className="oculto" onChange={subir} disabled={cargando} />
        </label>
      </footer>
    </main>
  );
}

export function Resultado({ datos, alVolver, alRepetir, otro = 'Verificar otro' }) {
  const { resultado, monto, de, para, verificadoAntes } = datos;
  return (
    <main className="pantalla alta">
      {resultado === 'ES_PARA_TI' && (
        <Portada dibujo="pago-real" color="verde">
          <h1>Pago real,<br />y es para ti</h1>
          <p>{soles(monto)}</p>
        </Portada>
      )}
      {resultado === 'ES_PARA_OTRO' && (
        <Portada dibujo="pago-ajeno" color="clara">
          <h1>Pago real, pero<br />no es para ti</h1>
        </Portada>
      )}
      {resultado === 'FALSO' && (
        <Portada dibujo="pago-falso" color="roja">
          <h1>Comprobante<br />falso</h1>
        </Portada>
      )}

      {verificadoAntes && (
        <section className="aviso peligro" role="alert">
          <strong>Ya verificaste este pago antes</strong>
          <small>Primera vez: {fecha(verificadoAntes)}<br />Si te lo muestran como un pago nuevo, no lo es.</small>
        </section>
      )}
      {resultado === 'FALSO' ? (
        <section className="recibo consejo">
          <h2>No entregues nada</h2>
          <p>Lo editaron o no salió de BilleteraSegura. Mira tu saldo: si el dinero hubiera llegado, estaría ahí.</p>
        </section>
      ) : (
        <section className="recibo">
          <Persona nombre={de} detalle={resultado === 'ES_PARA_TI' ? 'Te lo envió' : 'Lo envió'} inicial={iniciales(de)} />
          <dl>
            {resultado === 'ES_PARA_OTRO' && <div><dt>Para</dt><dd>{para}</dd></div>}
            {resultado === 'ES_PARA_OTRO' && <div><dt>Monto</dt><dd>{soles(monto)}</dd></div>}
            <div><dt>Fecha</dt><dd>{fecha(datos.fecha)}</dd></div>
            <div><dt>Operación</dt><dd>{datos.transferenciaId.slice(0, 8).toUpperCase()}</dd></div>
          </dl>
        </section>
      )}
      <footer className="pie dos">
        <button className="boton contorno" onClick={alRepetir}>{otro}</button>
        <button className="boton oscuro" onClick={alVolver}>Listo</button>
      </footer>
    </main>
  );
}

function Camara({ alLeer, alFallar }) {
  const video = useRef(null);

  useEffect(() => {
    let activa = true;
    let flujo;
    let espera;

    async function buscar() {
      if (!activa) return;
      const { videoWidth, videoHeight } = video.current;
      const codigo = videoWidth > 0 ? await leerQr(video.current, videoWidth, videoHeight) : null;
      if (!activa) return;
      if (codigo) alLeer(codigo);
      else espera = setTimeout(buscar, 200);
    }

    async function abrir() {
      try {
        flujo = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
        if (!activa) {
          apagar();
          return;
        }
        video.current.srcObject = flujo;
        await video.current.play();
        buscar();
      } catch {
        if (activa) alFallar();
      }
    }
    const apagar = () => flujo?.getTracks().forEach((pista) => pista.stop());

    abrir();
    return () => {
      activa = false;
      clearTimeout(espera);
      apagar();
    };
    // La camara se abre una sola vez, aunque la pantalla se vuelva a dibujar.
  }, []);

  return <div className="camara"><video ref={video} muted playsInline /></div>;
}

/** Busca un QR en una foto o en un cuadro del video. Todo pasa en el celular: la imagen no se sube. */
async function leerQr(fuente, ancho, alto) {
  const { default: jsQR } = await import('jsqr');
  const escala = Math.min(1, LADO_MAXIMO / Math.max(ancho, alto));
  const lienzo = document.createElement('canvas');
  lienzo.width = Math.round(ancho * escala);
  lienzo.height = Math.round(alto * escala);
  const c = lienzo.getContext('2d', { willReadFrequently: true });
  c.drawImage(fuente, 0, 0, lienzo.width, lienzo.height);
  const { data, width, height } = c.getImageData(0, 0, lienzo.width, lienzo.height);
  return jsQR(data, width, height)?.data || null;
}
