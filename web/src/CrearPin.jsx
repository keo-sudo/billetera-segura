import { useState } from 'react';
import { comprobarContrasena, pedir } from './api.js';
import { soles } from './formato.js';
import { Cabecera, Dibujo, Flecha } from './Piezas.jsx';
import { CampoPin } from './Pin.jsx';

const MAXIMO_CENTIMOS = 500_00;

/**
 * Crea o cambia los dos PIN. Si ya existen, pide primero la contrasena:
 * asi un ladron no llega a ver que hay un PIN de emergencia.
 */
export default function CrearPin({ yaTiene, alVolver, alGuardar }) {
  const [contrasena, setContrasena] = useState('');
  const [comprobada, setComprobada] = useState(!yaTiene);
  const [pin, setPin] = useState('');
  const [emergencia, setEmergencia] = useState('');
  const [centimos, setCentimos] = useState(80_00);
  const [error, setError] = useState('');
  const [campos, setCampos] = useState({});
  const [cargando, setCargando] = useState(false);

  async function enviar(evento) {
    evento.preventDefault();
    setCargando(true);
    setError('');
    setCampos({});
    try {
      if (!comprobada) {
        await comprobarContrasena(contrasena);
        setComprobada(true);
      } else {
        await pedir('/pin', {
          metodo: 'PUT',
          cuerpo: { contrasena, pin, pinEmergencia: emergencia, montoSenuelo: centimos / 100 },
        });
        alGuardar();
        return;
      }
    } catch (e) {
      setCampos(e.campos ?? {});
      setError(e.estado === 401 ? 'Contraseña incorrecta' : e.message);
    }
    setCargando(false);
  }

  // Igual que al enviar: los numeros entran por los centimos.
  function cambiarMonto(texto) {
    const valor = Number(texto.replace(/\D/g, ''));
    if (valor <= MAXIMO_CENTIMOS) setCentimos(valor);
  }

  const campoContrasena = (
    <div className="campo">
      <label htmlFor="contrasena">Tu contraseña</label>
      <input
        id="contrasena"
        type="password"
        autoComplete="current-password"
        maxLength={72}
        required
        value={contrasena}
        onChange={(e) => setContrasena(e.target.value)}
      />
    </div>
  );

  return (
    <main className="pantalla alta">
      <Cabecera alVolver={alVolver} etiqueta="Volver a tu perfil" />
      <div className="con-dibujo">
        <h1 className="titular">
          {comprobada
            ? <>Crea tus<br />dos <span className="marcador">PIN</span></>
            : <>Cambia<br />tu <span className="marcador">PIN</span></>}
        </h1>
        <Dibujo nombre={comprobada ? 'crear-pin' : 'candado'} />
      </div>

      <form className="envio" onSubmit={enviar}>
        {comprobada && (
          <>
            <CampoPin id="pin" etiqueta="PIN normal" valor={pin} alCambiar={setPin} error={campos.pin} />
            <CampoPin
              id="emergencia"
              etiqueta="PIN de emergencia"
              ayuda="Úsalo si te obligan a abrir la app"
              valor={emergencia}
              alCambiar={setEmergencia}
              error={campos.pinEmergencia}
            />
            <div className="campo">
              <label htmlFor="senuelo">Monto que se mostrará</label>
              <input
                id="senuelo"
                inputMode="numeric"
                autoComplete="off"
                value={soles(centimos / 100)}
                onChange={(e) => cambiarMonto(e.target.value)}
                aria-invalid={Boolean(campos.montoSenuelo)}
                aria-describedby="senuelo-detalle"
              />
              <small id="senuelo-detalle" className={campos.montoSenuelo ? 'mal' : ''}>
                {campos.montoSenuelo ?? 'Es lo único que se podrá enviar con el PIN de emergencia'}
              </small>
            </div>
          </>
        )}
        {(!yaTiene || !comprobada) && campoContrasena}

        <footer className="pie">
          {error && <p className="error" role="alert">{error}</p>}
          <button className="boton principal con-flecha" disabled={cargando}>
            {cargando ? 'Un momento…' : comprobada ? 'Guardar' : 'Continuar'}
            <Flecha />
          </button>
        </footer>
      </form>
    </main>
  );
}
