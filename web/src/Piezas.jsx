import Icono from './Icono.jsx';

/** Ilustracion de public/dibujos. Es decorativa, por eso no lleva descripcion. */
export function Dibujo({ nombre, clase }) {
  return <img className={clase} src={`/dibujos/${nombre}.svg`} alt="" />;
}

/** Fila de arriba con el boton para volver. */
export function Cabecera({ alVolver, etiqueta = 'Volver al inicio', titulo, derecha }) {
  return (
    <header className="cabecera">
      <button type="button" className="redondo" onClick={alVolver} aria-label={etiqueta}>
        <Icono nombre="atras" tamano={18} />
      </button>
      {titulo && <strong>{titulo}</strong>}
      <span>{derecha}</span>
    </header>
  );
}

export function Flecha() {
  return <span className="flecha"><Icono nombre="flecha" tamano={17} /></span>;
}

/** Tarjeta grande de los comprobantes: dibujo, titulo y monto. */
export function Portada({ dibujo, color = 'negra', children }) {
  return (
    <section className={`portada ${color}`}>
      <Dibujo nombre={dibujo} />
      <div>{children}</div>
    </section>
  );
}

export function Persona({ nombre, detalle, inicial }) {
  return (
    <div className="persona">
      <span className="avatar claro" aria-hidden="true">{inicial}</span>
      <div><small>{detalle}</small><strong>{nombre}</strong></div>
    </div>
  );
}
