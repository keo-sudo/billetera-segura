import { useEffect, useState } from 'react';
import { pedir } from './api.js';
import { celularConEspacios, iniciales, soles } from './formato.js';

const MONTOS = [10, 20, 50, 100];
const MAXIMO_CENTIMOS = 99_999_999;
const conDecimales = new Intl.NumberFormat('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

export default function Enviar({ cuenta, celularInicial = '', alVolver, alEnviado }) {
  const [celular, setCelular] = useState(celularInicial);
  const [destino, setDestino] = useState(null);
  const [errorCelular, setErrorCelular] = useState('');
  const [centimos, setCentimos] = useState(0);
  const [concepto, setConcepto] = useState('');
  const [error, setError] = useState('');
  const [cargando, setCargando] = useState(false);
  // Identifica este envio: si se repite por una falla de internet, Java no cobra dos veces.
  const [clave, setClave] = useState(() => crypto.randomUUID());

  // Al completar los 9 digitos, busca el nombre de la persona.
  useEffect(() => {
    setDestino(null);
    setErrorCelular('');
    if (celular.length !== 9) return undefined;

    let vigente = true;
    pedir(`/cuentas/por-celular/${celular}`)
      .then((encontrado) => {
        if (!vigente) return;
        if (encontrado.cuentaId === cuenta.id) setErrorCelular('Ese es tu propio celular');
        else setDestino(encontrado);
      })
      .catch((e) => {
        if (!vigente) return;
        const mensajes = {
          400: 'El celular debe empezar con 9',
          404: 'No hay ninguna cuenta con ese celular',
        };
        setErrorCelular(mensajes[e.estado] ?? e.message);
      });
    return () => {
      vigente = false;
    };
  }, [celular, cuenta.id]);

  // Si cambia algun dato, ya es otro envio y necesita otra clave.
  function editar(guardar, valor) {
    guardar(valor);
    setError('');
    setClave(crypto.randomUUID());
  }

  // Como en los bancos: los numeros entran por los centimos. 6 0 0 0 se lee 60.00
  function cambiarMonto(texto) {
    const valor = Number(texto.replace(/\D/g, ''));
    if (valor <= MAXIMO_CENTIMOS) editar(setCentimos, valor);
  }

  // El cursor siempre va al final, para que cada numero entre por la derecha.
  function cursorAlFinal({ target }) {
    const fin = target.value.length;
    if (target.selectionStart !== fin || target.selectionEnd !== fin) target.setSelectionRange(fin, fin);
  }

  const numero = centimos / 100;
  // Se calcula en centimos porque los decimales de JavaScript no son exactos.
  const quedan = (Math.round(cuenta.saldo * 100) - centimos) / 100;
  const alcanza = quedan >= 0;
  const listo = destino && numero > 0 && alcanza && !cargando;

  async function enviar(evento) {
    evento.preventDefault();
    if (!listo) return;
    setCargando(true);
    setError('');
    try {
      const envio = await pedir('/transferencias', {
        metodo: 'POST',
        cabeceras: { 'Idempotency-Key': clave },
        cuerpo: {
          cuentaOrigenId: cuenta.id,
          cuentaDestinoId: destino.cuentaId,
          monto: numero,
          concepto: concepto.trim() || null,
        },
      });
      alEnviado({ ...envio, nombre: destino.nombre, celular });
    } catch (e) {
      setError(e.message);
      setCargando(false);
    }
  }

  return (
    <main className="pantalla alta">
      <header className="cabecera">
        <button className="redondo" onClick={alVolver} aria-label="Volver al inicio">←</button>
        <p>Tienes <strong>{soles(cuenta.saldo)}</strong></p>
      </header>

      <h1 className="titular mediano">¿A quién le <span className="marcador">envías</span>?</h1>

      <form className="envio" onSubmit={enviar}>
        <div className="campo">
          <label htmlFor="celular">Número de celular</label>
          <input
            id="celular"
            type="tel"
            autoComplete="off"
            placeholder="900 000 000"
            value={celularConEspacios(celular)}
            onChange={(e) => editar(setCelular, e.target.value.replace(/\D/g, '').slice(0, 9))}
            aria-invalid={Boolean(errorCelular)}
            aria-describedby="celular-detalle"
          />
          <div id="celular-detalle" aria-live="polite">
            {errorCelular && <small className="mal">{errorCelular}</small>}
            {destino && (
              <div className="persona">
                <span className="avatar" aria-hidden="true">{iniciales(destino.nombre)}</span>
                <div>
                  <strong>{destino.nombre}</strong>
                  <small>Revisa que sea la persona correcta</small>
                </div>
              </div>
            )}
          </div>
        </div>

        <div className="monto">
          <label htmlFor="monto">Monto a enviar</label>
          <div className="monto-fila">
            <span aria-hidden="true">S/</span>
            <input
              id="monto"
              inputMode="numeric"
              autoComplete="off"
              placeholder="0.00"
              value={centimos === 0 ? '' : conDecimales.format(numero)}
              onChange={(e) => cambiarMonto(e.target.value)}
              onSelect={cursorAlFinal}
            />
          </div>
          <div className="montos">
            {MONTOS.map((valor) => (
              <button
                key={valor}
                type="button"
                aria-pressed={numero === valor}
                onClick={() => editar(setCentimos, valor * 100)}
              >
                S/ {valor}
              </button>
            ))}
          </div>
        </div>

        <div className="campo">
          <label htmlFor="concepto">Mensaje (opcional)</label>
          <input
            id="concepto"
            maxLength={140}
            autoComplete="off"
            value={concepto}
            onChange={(e) => editar(setConcepto, e.target.value)}
          />
        </div>

        <footer className="pie">
          {error && <p className="error" role="alert">{error}</p>}
          {alcanza
            ? <p className="quedan"><span>Te quedarán</span><strong>{soles(quedan)}</strong></p>
            : <p className="error" role="alert">Tu saldo no alcanza para ese monto</p>}
          <button className="boton principal con-flecha" disabled={!listo}>
            {cargando ? 'Enviando…' : numero > 0 ? `Enviar ${soles(numero)}` : 'Enviar'}
            <span aria-hidden="true">→</span>
          </button>
        </footer>
      </form>
    </main>
  );
}