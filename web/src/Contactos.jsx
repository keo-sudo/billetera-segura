import { celularConEspacios, iniciales } from './formato.js';
import usePedir from './usePedir.js';

export default function Contactos({ ir }) {
  const { datos, error } = usePedir('/contactos');

  return (
    <main className="pantalla">
      <header className="cabecera">
        <button className="redondo" onClick={() => ir('inicio')} aria-label="Volver al inicio">←</button>
      </header>
      <h1 className="titular mediano">Tus <span className="marcador">contactos</span></h1>

      {error && <p className="error" role="alert">{error}</p>}
      {!datos && !error && <p role="status">Cargando…</p>}
      {datos?.length === 0 && <p className="vacio">Aquí aparecerán las personas a las que les envíes.</p>}

      <ul className="movimientos">
        {datos?.map((contacto) => (
          <li key={contacto.celular}>
            <button className="fila" onClick={() => ir('enviar', { celular: contacto.celular })}>
              <span className="avatar" aria-hidden="true">{iniciales(contacto.nombre)}</span>
              <span className="texto">
                <strong>{contacto.nombre}</strong>
                <small>{celularConEspacios(contacto.celular)}</small>
              </span>
              <b>Enviar</b>
            </button>
          </li>
        ))}
      </ul>
    </main>
  );
}