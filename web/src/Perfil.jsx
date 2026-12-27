import { useState } from 'react';
import { pedir } from './api.js';
import { celularConEspacios, fecha, iniciales } from './formato.js';
import usePanel from './usePanel.js';
import usePedir from './usePedir.js';

export default function Perfil({ alSalir, ir }) {
  const { datos: yo, error } = usePedir('/auth/yo');
  const { datos: pin } = usePedir('/pin');
  const { panel, recargar } = usePanel();
  const [falla, setFalla] = useState('');

  async function hacer(ruta, metodo = 'POST') {
    setFalla('');
    try {
      await pedir(ruta, { metodo });
    } catch (e) {
      setFalla(e.message);
    }
    recargar();
  }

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
        <Ajuste
          titulo="PIN de seguridad"
          detalle={pin.configurado ? 'Activado' : 'Protege tu app con un PIN'}
          boton={pin.configurado ? 'Cambiar' : 'Crear'}
          alTocar={() => ir('pin', { yaTiene: pin.configurado })}
        />
      )}
      {panel && (
        <MiGuardian
          guardian={panel.miGuardian}
          alAbrir={() => ir('guardian', { actual: panel.miGuardian })}
          alConservar={() => hacer('/guardian/conservar')}
        />
      )}
      {panel?.aQuienesCuido.length > 0 && (
        <section className="recibo protegidos">
          <h2>Personas que proteges</h2>
          {panel.aQuienesCuido.map((persona) => (
            <Protegido key={persona.id} persona={persona} hacer={hacer} />
          ))}
        </section>
      )}
      {falla && <p className="error" role="alert">{falla}</p>}

      <button className="boton contorno" onClick={alSalir}>Cerrar sesión</button>
      <p className="nota">Proyecto de demostración con dinero ficticio</p>
    </main>
  );
}

function MiGuardian({ guardian, alAbrir, alConservar }) {
  if (!guardian) {
    return (
      <Ajuste titulo="Tu guardián" detalle="Alguien que revisa tus envíos raros" boton="Elegir" alTocar={alAbrir} />
    );
  }
  if (guardian.terminaEn) {
    return (
      <Ajuste
        titulo="Tu guardián"
        detalle={`${guardian.nombre}, hasta el ${fecha(guardian.terminaEn)}`}
        boton="Conservar"
        alTocar={alConservar}
      />
    );
  }
  return (
    <Ajuste
      titulo="Tu guardián"
      detalle={guardian.aceptado ? guardian.nombre : `${guardian.nombre} todavía no acepta`}
      boton={guardian.aceptado ? 'Quitar' : 'Cancelar'}
      alTocar={alAbrir}
    />
  );
}

function Protegido({ persona, hacer }) {
  const [confirmando, setConfirmando] = useState(false);
  const ruta = `/guardian/protegidos/${persona.id}`;
  const dejar = () => hacer(ruta, 'DELETE');

  if (!persona.aceptado) {
    return (
      <div className="ajuste">
        <div><strong>{persona.nombre}</strong><small>Te eligió como guardián</small></div>
        <div className="dos-botones">
          <button className="borde" onClick={dejar}>Rechazar</button>
          <button className="borde relleno" onClick={() => hacer(`${ruta}/aceptar`)}>Aceptar</button>
        </div>
      </div>
    );
  }
  return (
    <div className="ajuste">
      <div>
        <strong>{persona.nombre}</strong>
        <small>{persona.terminaEn ? `Hasta el ${fecha(persona.terminaEn)}` : 'Revisas sus envíos raros'}</small>
      </div>
      <button className="borde" onClick={() => (confirmando ? dejar() : setConfirmando(true))}>
        {confirmando ? '¿Seguro?' : 'Dejar'}
      </button>
    </div>
  );
}

function Ajuste({ titulo, detalle, boton, alTocar }) {
  return (
    <section className="recibo ajuste">
      <div><strong>{titulo}</strong><small>{detalle}</small></div>
      <button className="borde" onClick={alTocar}>{boton}</button>
    </section>
  );
}
