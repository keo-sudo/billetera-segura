import { useEffect, useRef, useState } from 'react';
import { pedir } from './api.js';
import { celularConEspacios, iniciales, soles } from './formato.js';
import { Cabecera, Dibujo, Flecha } from './Piezas.jsx';
import usePedir from './usePedir.js';

const MONTOS = [10, 20, 50, 100];
const MAXIMO_CENTIMOS = 99_999_999;

const conDecimales = new Intl.NumberFormat('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

export default function Enviar({ cuenta, celularInicial = '', alVolver, alEnviado }) {
  const [paso, setPaso] = useState(0);
  const [celular, setCelular] = useState(celularInicial);
  const [destino, setDestino] = useState(null);
  const [errorCelular, setErrorCelular] = useState('');
  const [centimos, setCentimos] = useState(0);
  const [concepto, setConcepto] = useState('');
  const [error, setError] = useState('');
  const [cargando, setCargando] = useState(false);
  // Identifica este envio: si se repite por una falla de internet, Java no cobra dos veces.
  const [clave, setClave] = useState(() => crypto.randomUUID());
  // Si eligio un contacto o abrio un QR, pasa directo al monto cuando encuentra a la persona.
  const avanzarSolo = useRef(celularInicial !== '');
  const cambioDePaso = useRef(0);
  const { datos: contactos } = usePedir('/contactos');

  useEffect(() => {
    window.scrollTo(0, 0);
    cambioDePaso.current = Date.now();
  }, [paso]);

  // Al completar los 9 digitos, busca el nombre de la persona.
  useEffect(() => {
    setDestino(null);
    setErrorCelular('');
    if (celular.length !== 9) return undefined;

    let vigente = true;
    pedir(`/cuentas/por-celular/${celular}`)
      .then((encontrado) => {
        if (!vigente) return;
        if (encontrado.cuentaId === cuenta.id) {
          setErrorCelular('Ese es tu propio celular');
          return;
        }
        setDestino(encontrado);
        if (avanzarSolo.current) setPaso(1);
        avanzarSolo.current = false;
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

  function elegirContacto(contacto) {
    avanzarSolo.current = true;
    if (contacto.celular === celular && destino) setPaso(1);
    else editar(setCelular, contacto.celular);
  }

  const monto = centimos / 100;
  const disponible = Math.round(cuenta.saldo * 100);
  const alcanza = centimos <= disponible;
  const esNuevo = contactos !== null && !contactos.some((c) => c.celular === celular);
  const sePuedeSeguir = [Boolean(destino), centimos > 0 && alcanza && !cargando][paso];

  async function continuar(evento) {
    evento.preventDefault();
    // Un doble toque en Continuar no debe enviar por accidente.
    if (!sePuedeSeguir || Date.now() - cambioDePaso.current < 600) return;
    if (paso === 0) {
      setPaso(1);
      return;
    }
    setCargando(true);
    setError('');
    try {
      const envio = await pedir('/transferencias', {
        metodo: 'POST',
        cabeceras: { 'Idempotency-Key': clave },
        cuerpo: {
          cuentaOrigenId: cuenta.id,
          cuentaDestinoId: destino.cuentaId,
          monto,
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
      <Cabecera
        alVolver={() => (paso === 0 ? alVolver() : setPaso(0))}
        etiqueta={paso === 0 ? 'Volver al inicio' : 'Volver al paso anterior'}
        titulo="Enviar dinero"
        derecha={`${paso + 1} de 2`}
      />
      <div className="avance" aria-hidden="true">
        <i className="hecho" />
        <i className={paso === 1 ? 'hecho' : ''} />
      </div>
      {paso === 0 && <Dibujo nombre="enviar" clase="banda clara" />}

      <form className="envio" onSubmit={continuar}>
        <h1 className="titular">
          {paso === 0
            ? <>¿A quién<br />le <span className="marcador">envías</span>?</>
            : <>¿Cuánto<br /><span className="marcador">envías</span>?</>}
        </h1>

        {paso === 0 && (
          <>
            <div className="campo">
              <label htmlFor="celular">Número de celular</label>
              <div className="con-prefijo">
                <span aria-hidden="true">+51</span>
                <input
                  id="celular"
                  type="tel"
                  autoComplete="off"
                  autoFocus
                  placeholder="900 000 000"
                  value={celularConEspacios(celular)}
                  onChange={(e) => editar(setCelular, e.target.value.replace(/\D/g, '').slice(0, 9))}
                  aria-invalid={Boolean(errorCelular)}
                  aria-describedby="celular-detalle"
                />
              </div>
              <div id="celular-detalle" aria-live="polite">
                {errorCelular && <small className="mal">{errorCelular}</small>}
                {destino && (
                  <div className="persona encontrada">
                    <span className="avatar" aria-hidden="true">{iniciales(destino.nombre)}</span>
                    <div>
                      <strong>{destino.nombre}</strong>
                      <small>{esNuevo ? 'Primera vez que le envías' : 'Ya le enviaste antes'}</small>
                    </div>
                  </div>
                )}
              </div>
            </div>

            {!destino && contactos?.length > 0 && (
              <section>
                <h2 className="rotulo">Recientes</h2>
                <ul className="movimientos">
                  {contactos.slice(0, 5).map((contacto) => (
                    <li key={contacto.celular}>
                      <button type="button" className="fila" onClick={() => elegirContacto(contacto)}>
                        <span className="avatar claro" aria-hidden="true">{iniciales(contacto.nombre)}</span>
                        <span className="texto">
                          <strong>{contacto.nombre}</strong>
                          <small>{celularConEspacios(contacto.celular)}</small>
                        </span>
                        <b aria-hidden="true">→</b>
                      </button>
                    </li>
                  ))}
                </ul>
              </section>
            )}
          </>
        )}

        {paso === 1 && (
          <>
            <div className="persona destino">
              <span className="avatar" aria-hidden="true">{iniciales(destino.nombre)}</span>
              <div>
                <strong>{destino.nombre}</strong>
                <small>{celularConEspacios(celular)}</small>
              </div>
              <button type="button" onClick={() => setPaso(0)}>Cambiar</button>
            </div>

            <div className="cifra">
              <Dibujo nombre="monto" />
              <label htmlFor="monto" className="oculto">Monto en soles</label>
              <Cifra centimos={centimos} alCambiar={(valor) => editar(setCentimos, valor)} />
              <p className={alcanza ? '' : 'mal'} role={alcanza ? undefined : 'alert'}>
                {alcanza ? `Disponible: ${soles(cuenta.saldo)}` : `Solo tienes ${soles(cuenta.saldo)}`}
              </p>
              <div className="montos">
                {MONTOS.map((valor) => (
                  <button
                    key={valor}
                    type="button"
                    aria-pressed={centimos === valor * 100}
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
                placeholder="Ej. Almuerzo"
                value={concepto}
                onChange={(e) => editar(setConcepto, e.target.value)}
              />
            </div>
          </>
        )}

        <footer className="pie">
          {error && <p className="error" role="alert">{error}</p>}
          <button className="boton principal con-flecha" disabled={!sePuedeSeguir}>
            {paso === 0 ? 'Continuar' : cargando ? 'Enviando…' : centimos > 0 ? `Enviar ${soles(monto)}` : 'Enviar'}
            <Flecha />
          </button>
        </footer>
      </form>
    </main>
  );
}

/** Se escribe como en los bancos: los numeros entran por los centimos. 6 0 0 0 se lee 60.00 */
function Cifra({ centimos, alCambiar }) {
  const texto = conDecimales.format(centimos / 100);

  function cambiar(evento) {
    const valor = Number(evento.target.value.replace(/\D/g, ''));
    if (valor <= MAXIMO_CENTIMOS) alCambiar(valor);
  }

  // El cursor siempre va al final, para que cada numero entre por la derecha.
  function alFinal(evento) {
    const { value, selectionStart, selectionEnd } = evento.target;
    if (selectionStart !== value.length || selectionEnd !== value.length) {
      evento.target.setSelectionRange(value.length, value.length);
    }
  }

  return (
    <div className={`cifra-fila ${centimos === 0 ? 'vacia' : ''} ${texto.length > 8 ? 'larga' : ''}`}>
      <span aria-hidden="true">S/</span>
      <input
        id="monto"
        inputMode="numeric"
        autoComplete="off"
        autoFocus
        value={texto}
        style={{ width: `${texto.length}ch` }}
        onChange={cambiar}
        onSelect={alFinal}
      />
    </div>
  );
}
