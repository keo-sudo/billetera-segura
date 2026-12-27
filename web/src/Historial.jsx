import { useEffect, useState } from 'react';
import { pedir } from './api.js';
import Movimiento from './Movimiento.jsx';
import { Dibujo } from './Piezas.jsx';

const TAMANO = 20;

export default function Historial({ cuenta, ir }) {
  const [lista, setLista] = useState([]);
  const [pagina, setPagina] = useState(0);
  const [hayMas, setHayMas] = useState(false);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let vigente = true;
    pedir(`/cuentas/${cuenta.id}/movimientos?pagina=${pagina}&tamano=${TAMANO}`).then(
      (nuevos) => {
        if (!vigente) return;
        // Si llega un movimiento mientras miras, una fila podria repetirse entre paginas.
        setLista((antes) => {
          const vistos = new Set(antes.map((m) => m.transferenciaId));
          return [...antes, ...nuevos.filter((m) => !vistos.has(m.transferenciaId))];
        });
        setHayMas(nuevos.length === TAMANO);
        setCargando(false);
      },
      (e) => {
        if (!vigente) return;
        setError(e.message);
        setCargando(false);
      },
    );
    return () => {
      vigente = false;
    };
  }, [cuenta.id, pagina]);

  function verMas() {
    setCargando(true);
    setPagina(pagina + 1);
  }

  return (
    <main className="pantalla">
      <section className="cartel negra">
        <Dibujo nombre="historial" />
        <h1 className="titular">Tu<br /><span className="marcador">historial</span></h1>
      </section>
      {error && <p className="error" role="alert">{error}</p>}
      {!cargando && !error && lista.length === 0 && <p className="vacio">Todavía no tienes movimientos.</p>}
      <ul className="movimientos">
        {lista.map((m) => (
          <Movimiento
            key={m.transferenciaId}
            movimiento={m}
            alAbrir={(envio) => ir('comprobante', { envio, desde: 'historial' })}
          />
        ))}
      </ul>
      {cargando && <p role="status">Cargando…</p>}
      {hayMas && !cargando && <button className="boton contorno" onClick={verMas}>Ver más</button>}
    </main>
  );
}