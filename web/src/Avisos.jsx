import { soles } from './formato.js';
import usePanel from './usePanel.js';

/** Avisos del guardian en Inicio. Si no hay nada pendiente, no ocupa espacio. */
export default function Avisos({ ir }) {
  const { panel } = usePanel();
  if (!panel) return null;

  const enPeligro = panel.aQuienesCuido.filter((p) => p.emergenciaDesde);
  const invitaciones = panel.aQuienesCuido.filter((p) => !p.aceptado);
  if (enPeligro.length + invitaciones.length + panel.porRevisar.length === 0) return null;

  return (
    <section className="avisos" aria-label="Avisos" aria-live="polite">
      {enPeligro.map((persona) => (
        <div key={persona.id} className="aviso peligro">
          <strong>{persona.nombre} podría estar en peligro</strong>
          <small>
            Usó su PIN de emergencia. No llames a su celular: puede tenerlo otra persona. Pide ayuda al 105.
          </small>
        </div>
      ))}
      {panel.porRevisar.map((envio) => (
        <button key={envio.id} className="aviso" onClick={() => ir('revisar', { envio })}>
          <strong>{envio.de} necesita tu revisión</strong>
          <small>Un envío de {soles(envio.monto)}</small>
          <b aria-hidden="true">→</b>
        </button>
      ))}
      {invitaciones.map((persona) => (
        <button key={persona.id} className="aviso" onClick={() => ir('perfil')}>
          <strong>{persona.nombre} te eligió como guardián</strong>
          <small>Acepta o rechaza en tu perfil</small>
          <b aria-hidden="true">→</b>
        </button>
      ))}
    </section>
  );
}
