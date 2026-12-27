import { useState } from 'react';
import { pedir } from './api.js';
import { celularConEspacios } from './formato.js';
import { Cabecera, Dibujo, Flecha } from './Piezas.jsx';

/** Elegir a mi guardian o quitarlo. Las dos cosas piden la contrasena. */
export default function Guardian({ actual, alVolver }) {
  const [celular, setCelular] = useState('');
  const [error, setError] = useState('');
  const [campos, setCampos] = useState({});
  const [cargando, setCargando] = useState(false);

  async function enviar(evento) {
    evento.preventDefault();
    const { contrasena } = Object.fromEntries(new FormData(evento.currentTarget));
    setCargando(true);
    setError('');
    setCampos({});
    try {
      if (actual) await pedir('/guardian/quitar', { metodo: 'POST', cuerpo: { contrasena } });
      else await pedir('/guardian', { metodo: 'POST', cuerpo: { celular, contrasena } });
      alVolver();
    } catch (e) {
      setCampos(e.campos ?? {});
      setError(e.message);
      setCargando(false);
    }
  }

  function explicacion() {
    if (!actual) return 'Elige a alguien de confianza. Revisará tus envíos raros, pero no verá tu saldo ni tu historial.';
    if (!actual.aceptado) return `${actual.nombre} todavía no acepta. Puedes cancelar la invitación.`;
    return `${actual.nombre} te cuidará 24 horas más. Así nadie puede apurarte a quitarlo antes de una estafa.`;
  }

  return (
    <main className="pantalla alta">
      <Cabecera alVolver={alVolver} etiqueta="Volver a tu perfil" />
      <Dibujo nombre="guardian" clase="banda negra" />
      <h1 className="titular">
        {actual ? 'Quitar a tu' : 'Elige a tu'}<br /><span className="marcador">guardián</span>
      </h1>
      <p className="texto-guia">{explicacion()}</p>

      <form className="envio" onSubmit={enviar}>
        {!actual && (
          <div className="campo">
            <label htmlFor="celular">Su número de celular</label>
            <input
              id="celular"
              type="tel"
              autoComplete="off"
              required
              placeholder="900 000 000"
              value={celularConEspacios(celular)}
              onChange={(e) => setCelular(e.target.value.replace(/\D/g, '').slice(0, 9))}
              aria-invalid={Boolean(campos.celular)}
              aria-describedby="celular-detalle"
            />
            <small id="celular-detalle" className={campos.celular ? 'mal' : ''}>
              {campos.celular ?? 'Debe tener una cuenta en BilleteraSegura'}
            </small>
          </div>
        )}
        <div className="campo">
          <label htmlFor="contrasena">Tu contraseña</label>
          <input id="contrasena" name="contrasena" type="password" autoComplete="current-password" maxLength={72} required />
        </div>
        <footer className="pie">
          {error && <p className="error" role="alert">{error}</p>}
          <button className="boton principal con-flecha" disabled={cargando}>
            {cargando ? 'Un momento…' : actual ? 'Quitar' : 'Invitar'}
            <Flecha />
          </button>
        </footer>
      </form>
    </main>
  );
}
