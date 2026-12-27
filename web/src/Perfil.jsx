import { celularConEspacios, iniciales } from './formato.js';
import usePedir from './usePedir.js';

export default function Perfil({ alSalir, alAbrirPin }) {
  const { datos: yo, error } = usePedir('/auth/yo');
  const { datos: pin } = usePedir('/pin');

  return (
    <main className="pantalla">
      <h1 className="titular mediano">Tu <span className="marcador">perfil</span></h1>
      {error && <p className="error" role="alert">{error}</p>}
      {!yo && !error && <p role="status">Cargando…</p>}
      {yo && (
        <section className="recibo">
          <div className="persona">
            <span className="avatar claro" aria-hidden="true">{iniciales(yo.nombre)}</span>
            <div><strong>{yo.nombre}</strong></div>
          </div>
          <dl>
            <div><dt>Celular</dt><dd>{yo.celular ? celularConEspacios(yo.celular) : 'Sin registrar'}</dd></div>
            <div><dt>Correo</dt><dd>{yo.correo}</dd></div>
          </dl>
        </section>
      )}
      {pin && (
        <section className="recibo ajuste">
          <div>
            <strong>PIN de seguridad</strong>
            <small>{pin.configurado ? 'Activado' : 'Protege tu app con un PIN'}</small>
          </div>
          <button className="borde" onClick={() => alAbrirPin(pin.configurado)}>
            {pin.configurado ? 'Cambiar' : 'Crear'}
          </button>
        </section>
      )}
      <button className="boton contorno" onClick={alSalir}>Cerrar sesión</button>
      <p className="nota">Proyecto de demostración con dinero ficticio</p>
    </main>
  );
}