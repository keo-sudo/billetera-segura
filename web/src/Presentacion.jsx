import { QRCodeSVG } from 'qrcode.react';
import { useEffect, useState } from 'react';
import { entrarALaDemo } from './api.js';
import { useDemo } from './Demo.jsx';
import { Dibujo, Flecha } from './Piezas.jsx';

const DURACION = 7000;
const TARDA_MUCHO = 100_000;

const ESCENAS = [
  {
    clave: 'portada',
    titulo: <>Pensada para<br />cuando algo <span className="marcador">sale mal</span></>,
    texto: 'Una billetera con dinero ficticio que te protege de cuatro problemas de verdad.',
    Dibujo: () => <Dibujo nombre="demo" />,
  },
  {
    clave: 'deshacer',
    titulo: <>¿Y si te equivocas<br />de <span className="marcador">persona</span>?</>,
    texto: 'Tienes un minuto para deshacer cualquier envío.',
    Dibujo: Deshacer,
  },
  {
    clave: 'ladron',
    titulo: <>¿Y si te obligan<br />a <span className="marcador">abrirla</span>?</>,
    texto: 'Un segundo PIN muestra solo un monto pequeño. El resto queda escondido.',
    Dibujo: Ladron,
  },
  {
    clave: 'estafa',
    titulo: <>¿Y si engañan<br />a <span className="marcador">tu familia</span>?</>,
    texto: 'Su guardián revisa los envíos raros antes de que el dinero llegue.',
    Dibujo: Estafa,
  },
  {
    clave: 'falso',
    titulo: <>¿Y si el pago<br />es <span className="marcador">falso</span>?</>,
    texto: 'El QR sellado dice la verdad, aunque editen la captura.',
    Dibujo: Falso,
  },
];

/** Portada de la version publica. Presenta la app mientras el servidor gratuito despierta por detras. */
export default function Presentacion({ listo, aviso, alEntrarDemo }) {
  const { empezar } = useDemo();
  const [actual, setActual] = useState(0);
  const [pausada, setPausada] = useState(() => matchMedia('(prefers-reduced-motion: reduce)').matches);
  const [creando, setCreando] = useState(false);
  const [error, setError] = useState('');
  const [tardaMucho, setTardaMucho] = useState(false);

  useEffect(() => {
    if (pausada) return undefined;
    const espera = setTimeout(() => setActual((actual + 1) % ESCENAS.length), DURACION);
    return () => clearTimeout(espera);
  }, [actual, pausada]);

  useEffect(() => {
    if (listo) return undefined;
    const espera = setTimeout(() => setTardaMucho(true), TARDA_MUCHO);
    return () => clearTimeout(espera);
  }, [listo]);

  async function probar() {
    setError('');
    setCreando(true);
    try {
      await entrarALaDemo();
      empezar();
      alEntrarDemo();
    } catch (e) {
      setError(e.message);
      setCreando(false);
    }
  }

  const { clave, titulo, texto, Dibujo: Escena } = ESCENAS[actual];
  return (
    <main className={`pantalla alta presentacion ${pausada ? 'pausada' : ''}`}>
      <p className="marca">
        <Dibujo nombre="marca" />BilleteraSegura
        <button className="pausa" onClick={() => setPausada(!pausada)}>{pausada ? 'Reproducir' : 'Pausar'}</button>
      </p>
      <nav className="tramos" aria-label="Escenas">
        {ESCENAS.map((escena, i) => (
          <button
            key={escena.clave}
            onClick={() => setActual(i)}
            aria-label={`Escena ${i + 1} de ${ESCENAS.length}`}
            aria-current={i === actual ? 'step' : undefined}
          >
            <i className={i < actual ? 'vista' : i === actual ? 'actual' : ''} />
          </button>
        ))}
      </nav>

      {/* La clave reinicia la animacion en cada escena. */}
      <section key={clave} className={`escena ${clave}`} aria-hidden="true"><Escena /></section>
      <h1 className="titular">{titulo}</h1>
      <p className="texto-guia">{texto}</p>

      <footer className="pie">
        {(error || aviso) && <p className="error" role="alert">{error || aviso}</p>}
        {listo ? (
          <button className="boton principal con-flecha aparece" onClick={probar} disabled={creando}>
            {creando ? 'Preparando tus cuentas…' : 'Probar sin registrarme'}<Flecha />
          </button>
        ) : (
          <div className="preparando" role="status">
            <span>{tardaMucho ? 'Tarda más de lo normal, seguimos intentando' : 'Preparando tu billetera…'}</span>
            <div aria-hidden="true"><i /></div>
          </div>
        )}
        <p className="nota">Proyecto de Renzo Zavala Trejo. No pide tus datos.</p>
      </footer>
    </main>
  );
}

function Deshacer() {
  return (
    <>
      <Dibujo nombre="orbitas" clase="fondo" />
      <span className="ruta" />
      <span className="avatar claro origen">TÚ</span>
      <span className="avatar blanco destino-e">RF</span>
      <Dibujo nombre="pieza-avion" clase="avion" />
      <strong className="cantidad">S/ 20.00</strong>
      <span className="cuenta">Llega en 0:49</span>
      <span className="tecla">Deshacer</span>
      <span className="final">El dinero volvió a ti</span>
    </>
  );
}

function Ladron() {
  return (
    <>
      <Dibujo nombre="orbitas" clase="fondo" />
      <Dibujo nombre="pieza-candado" clase="escudo" />
      <span className="digitos">{Array.from({ length: 6 }, (_, i) => <i key={i} style={{ '--n': i }} />)}</span>
      <strong className="cantidad real">S/ 1,145.00</strong>
      <strong className="cantidad senuelo">S/ 80.00</strong>
      <span className="final">Eso es todo lo que ve el ladrón</span>
    </>
  );
}

function Estafa() {
  return (
    <>
      <Dibujo nombre="orbitas" clase="fondo" />
      <div className="papel">
        <small>Rosa quiere enviar</small>
        <strong>S/ 600.00</strong>
        <small>a Premios Express</small>
        <b className="timbre">Rechazado</b>
      </div>
      <Dibujo nombre="pieza-ojo" clase="escudo" />
      <span className="final">Rosa no perdió nada</span>
    </>
  );
}

function Falso() {
  return (
    <>
      <Dibujo nombre="orbitas" clase="fondo" />
      <div className="papel">
        <small>Te pagaron</small>
        <strong>S/ 500.00</strong>
        <QRCodeSVG value="Este es solo un dibujo de la presentacion" size={84} fgColor="#111311" />
        <b className="timbre">Falso</b>
      </div>
      <Dibujo nombre="pieza-lupa" clase="lupa" />
      <span className="final">El pago real era de S/ 50</span>
    </>
  );
}
