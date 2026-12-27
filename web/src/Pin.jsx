import { useEffect, useState } from 'react';
import { abrirConPin, pedir } from './api.js';
import { useDemo } from './Demo.jsx';
import Icono from './Icono.jsx';
import { Cabecera, Dibujo, Flecha } from './Piezas.jsx';

const LARGO = 6;
const NUMEROS = ['1', '2', '3', '4', '5', '6', '7', '8', '9'];

/** Pide el PIN al abrir la app. No sabe si se uso el normal o el de emergencia: solo lo sabe Java. */
export default function Pin({ alAbrir }) {
  const [recuperando, setRecuperando] = useState(false);
  return recuperando
    ? <Recuperar alAbrir={alAbrir} alVolver={() => setRecuperando(false)} />
    : <Teclado alAbrir={alAbrir} alRecuperar={() => setRecuperando(true)} />;
}

function Teclado({ alAbrir, alRecuperar }) {
  const { datos: demo, marcar } = useDemo();
  const [pin, setPin] = useState('');
  const [error, setError] = useState('');
  const [cargando, setCargando] = useState(false);

  async function agregar(numero) {
    if (cargando || pin.length === LARGO) return;
    const nuevo = pin + numero;
    setPin(nuevo);
    setError('');
    if (nuevo.length < LARGO) return;

    setCargando(true);
    try {
      await abrirConPin(nuevo);
      if (nuevo === demo?.pinEmergencia) marcar('ladron');
      alAbrir();
    } catch (e) {
      setPin('');
      setError(e.message);
      setCargando(false);
    }
  }

  function borrar() {
    if (!cargando) setPin(pin.slice(0, -1));
  }

  // En computadora tambien se puede escribir con el teclado.
  useEffect(() => {
    function alPresionar(evento) {
      if (/^[0-9]$/.test(evento.key)) agregar(evento.key);
      if (evento.key === 'Backspace') borrar();
    }
    window.addEventListener('keydown', alPresionar);
    return () => window.removeEventListener('keydown', alPresionar);
  });

  return (
    <main className="pantalla alta pin">
      <Dibujo nombre="pin" clase="ilustracion" />
      <h1 className="titular mediano">Ingresa <span className="marcador">tu PIN</span></h1>

      <div className="puntos" role="status" aria-label={`${pin.length} de ${LARGO} números`}>
        {Array.from({ length: LARGO }, (_, i) => <i key={i} className={i < pin.length ? 'lleno' : ''} />)}
      </div>
      <p className="error" role="alert">{error}</p>

      {demo && (
        <p className="ayuda-demo">
          <span>Normal <strong>{demo.pin}</strong></span>
          <span className="fuerte">Emergencia <strong>{demo.pinEmergencia}</strong></span>
        </p>
      )}
      <div className="teclado">
        {NUMEROS.map((numero) => (
          <button key={numero} type="button" onClick={() => agregar(numero)}>{numero}</button>
        ))}
        <span />
        <button type="button" onClick={() => agregar('0')}>0</button>
        <button type="button" onClick={borrar} aria-label="Borrar"><Icono nombre="borrar" tamano={24} /></button>
      </div>
      <button type="button" className="enlace" onClick={alRecuperar}>Recuperar acceso</button>
    </main>
  );
}

function Recuperar({ alAbrir, alVolver }) {
  const { datos: demo } = useDemo();
  const [pin, setPin] = useState('');
  const [error, setError] = useState('');
  const [cargando, setCargando] = useState(false);

  async function enviar(evento) {
    evento.preventDefault();
    const { contrasena } = Object.fromEntries(new FormData(evento.currentTarget));
    setCargando(true);
    setError('');
    try {
      await pedir('/pin/recuperar', { metodo: 'POST', cuerpo: { contrasena, pin } });
      await abrirConPin(pin);
      alAbrir();
    } catch (e) {
      setError(e.message);
      setCargando(false);
    }
  }

  return (
    <main className="pantalla alta">
      <Cabecera alVolver={alVolver} etiqueta="Volver" />
      <h1 className="titular">Recupera<br />tu <span className="marcador">acceso</span></h1>
      <form className="envio" onSubmit={enviar}>
        <div className="campo">
          <label htmlFor="contrasena">Tu contraseña</label>
          <input id="contrasena" name="contrasena" type="password" autoComplete="current-password" maxLength={72} required />
        </div>
        <CampoPin id="pin" etiqueta="Tu PIN" valor={pin} alCambiar={setPin} />
        {demo && (
          <p className="ayuda-demo">
            <span>Contraseña <strong>{demo.contrasena}</strong></span>
            <span>PIN <strong>{demo.pin}</strong></span>
          </p>
        )}
        <footer className="pie">
          {error && <p className="error" role="alert">{error}</p>}
          <button className="boton principal con-flecha" disabled={cargando}>
            {cargando ? 'Un momento…' : 'Continuar'}<Flecha />
          </button>
        </footer>
      </form>
    </main>
  );
}

/** No usa type="password" para que el navegador no ofrezca guardar el PIN. */
export function CampoPin({ id, etiqueta, ayuda, valor, alCambiar, error }) {
  const detalle = error ?? ayuda;
  return (
    <div className="campo">
      <label htmlFor={id}>{etiqueta}</label>
      <input
        id={id}
        className="tapado"
        inputMode="numeric"
        autoComplete="off"
        required
        pattern="[0-9]{6}"
        title="6 números"
        placeholder="6 números"
        value={valor}
        onChange={(e) => alCambiar(e.target.value.replace(/\D/g, '').slice(0, LARGO))}
        aria-invalid={Boolean(error)}
        aria-describedby={detalle ? `${id}-detalle` : undefined}
      />
      {detalle && <small id={`${id}-detalle`} className={error ? 'mal' : ''}>{detalle}</small>}
    </div>
  );
}
