import { useState } from 'react';
import { pedir } from './api.js';
import { useDemo } from './Demo.jsx';
import { Cabecera, Dibujo, Flecha } from './Piezas.jsx';

const RETOS = [
  {
    clave: 'deshacer',
    titulo: ['Deshaz', 'un envío'],
    detalle: 'Te equivocaste de persona',
    banda: 'en-camino',
    texto: 'Enviaste dinero a quien no era. Tienes un minuto para arrepentirte.',
    pasos: ['Escribe un monto, por ejemplo S/ 20.', 'Toca Enviar.', 'Antes de que acabe el minuto, toca Deshacer.'],
  },
  {
    clave: 'ladron',
    titulo: ['Engaña a', 'un ladrón'],
    detalle: 'Con el PIN de emergencia',
    oscura: true,
    banda: 'ladron',
    texto: 'Te obligan a abrir tu billetera. Muéstrale solo S/ 80.',
    pasos: [
      'La app se bloquea y pide tu PIN.',
      'Entra con el PIN de emergencia e intenta descubrir tu saldo real.',
      'Para volver, recarga la página y toca Recuperar acceso.',
    ],
  },
  {
    clave: 'estafa',
    titulo: ['Frena', 'una estafa'],
    detalle: 'Rosa necesita que la cuides',
    oscura: true,
    banda: 'guardian',
    texto: 'Eres el guardián de Rosa. Le dijeron que ganó un premio y que debe pagar para cobrarlo.',
    pasos: ['Mira a quién le envía y cuánto.', 'Lee por qué la app lo retuvo.', 'Decide: aprobar o rechazar.'],
  },
  {
    clave: 'falso',
    titulo: ['Descubre', 'el falso'],
    detalle: 'Dos capturas, una miente',
  },
];

const esCompleto = (avance) => RETOS.every((reto) => avance[reto.clave] === 'bien');

/** La lista de retos y, al tocar uno, su explicacion. */
export function Retos({ ir, alBloquear }) {
  const { avance } = useDemo();
  const [abierto, setAbierto] = useState(null);
  const hechos = RETOS.filter((reto) => avance[reto.clave] === 'bien').length;

  if (abierto !== null) {
    return <Reto numero={abierto} ir={ir} alBloquear={alBloquear} alVolver={() => setAbierto(null)} />;
  }

  function tocar(indice) {
    if (RETOS[indice].clave === 'falso') ir('capturas');
    else setAbierto(indice);
  }

  return (
    <main className="pantalla alta">
      <section className="cartel negra">
        <Dibujo nombre="retos" />
        <h1 className="titular">
          {esCompleto(avance)
            ? <>Lo lograste,<br /><span className="marcador">los cuatro</span></>
            : <>Ponla<br /><span className="marcador">a prueba</span></>}
        </h1>
        <p className="llevas">Llevas {hechos} de {RETOS.length} retos</p>
        <div className="avance cuatro" aria-hidden="true">
          {RETOS.map((reto, i) => <i key={reto.clave} className={i < hechos ? 'hecho' : ''} />)}
        </div>
      </section>
      <section className="servicios">
        {RETOS.map((reto, i) => (
          <button key={reto.clave} className={`servicio alto ${reto.oscura ? 'oscura' : ''}`} onClick={() => tocar(i)}>
            <Dibujo nombre={`reto-${reto.clave}`} />
            <strong>{reto.titulo.map((linea) => <span key={linea}>{linea} </span>)}</strong>
            <small>{avance[reto.clave] === 'mal' ? 'Aprobaste y Rosa perdió S/ 600' : reto.detalle}</small>
            {avance[reto.clave] === 'bien' && <span className="listo" role="img" aria-label="Superado">✓</span>}
            <Flecha />
          </button>
        ))}
      </section>
      <footer className="pie">
        <button className="boton contorno" onClick={() => ir('inicio')}>
          {hechos === 0 ? 'Solo quiero mirar la app' : 'Ir a la app'}
        </button>
      </footer>
    </main>
  );
}

function Reto({ numero, ir, alBloquear, alVolver }) {
  const { datos } = useDemo();
  const [error, setError] = useState('');
  const reto = RETOS[numero];

  async function empezar() {
    setError('');
    try {
      if (reto.clave === 'ladron') {
        alBloquear();
      } else if (reto.clave === 'deshacer') {
        const [contacto] = await pedir('/contactos');
        ir('enviar', { celular: contacto?.celular });
      } else {
        const { porRevisar } = await pedir('/guardian');
        if (porRevisar.length > 0) ir('revisar', { envio: porRevisar[0] });
        else setError('Ya decidiste sobre el envío de Rosa.');
      }
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <main className="pantalla alta">
      <Cabecera alVolver={alVolver} etiqueta="Volver a los retos" titulo={`Reto ${numero + 1} de ${RETOS.length}`} />
      <Dibujo nombre={reto.banda} clase="banda negra" />
      <h1 className="titular">{reto.titulo[0]}<br /><span className="marcador">{reto.titulo[1]}</span></h1>
      <p className="texto-guia">{reto.texto}</p>
      <ol className="pasos">{reto.pasos.map((paso) => <li key={paso}>{paso}</li>)}</ol>
      {reto.clave === 'ladron' && datos && (
        <div className="claves">
          <div><small>PIN normal</small><strong>{datos.pin}</strong></div>
          <div className="fuerte"><small>De emergencia</small><strong>{datos.pinEmergencia}</strong></div>
        </div>
      )}
      {error && <p className="error" role="alert">{error}</p>}
      <footer className="pie">
        <button className="boton principal con-flecha" onClick={empezar}>Empezar<Flecha /></button>
      </footer>
    </main>
  );
}

/** Acceso a los retos desde Inicio. */
export function AccesoRetos({ ir }) {
  const { datos, avance } = useDemo();
  if (!datos) return null;
  const faltan = RETOS.filter((reto) => avance[reto.clave] !== 'bien').length;
  return (
    <button className="acceso retos" onClick={() => ir('retos')}>
      <Dibujo nombre="sello" />
      <span>
        <strong>{faltan === 0 ? 'Superaste los 4 retos' : 'Ponla a prueba'}</strong>
        <small>{faltan === 0 ? 'Puedes repetirlos' : `Te ${faltan === 1 ? 'falta 1 reto' : `faltan ${faltan} retos`}`}</small>
      </span>
      <Flecha />
    </button>
  );
}
