import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { haySesion, pedir } from './api.js';

const CLAVE = 'billetera-demo';
const Contexto = createContext(null);

/** En una demo devuelve sus datos y el avance de los retos. En una cuenta normal, "datos" es null. */
export const useDemo = () => useContext(Contexto);

function leer() {
  try {
    return JSON.parse(sessionStorage.getItem(CLAVE));
  } catch {
    return null;
  }
}

export function ProveedorDemo({ children }) {
  // null: cuenta normal. En una demo guarda cada reto con "bien" o "mal".
  const [avance, setAvance] = useState(leer);
  const [datos, setDatos] = useState(null);
  const activa = avance !== null;

  useEffect(() => {
    if (avance) sessionStorage.setItem(CLAVE, JSON.stringify(avance));
    else sessionStorage.removeItem(CLAVE);
  }, [avance]);

  useEffect(() => {
    if (!activa) {
      setDatos(null);
      return undefined;
    }
    let espera;
    const traer = () => haySesion() && pedir('/demo/mia').then(setDatos, (e) => {
      // Sin conexion o con el servidor encendiendo, se intenta otra vez.
      if (e.estado === 0 || e.estado >= 500) espera = setTimeout(traer, 3000);
    });
    traer();
    return () => clearTimeout(espera);
  }, [activa]);

  const empezar = useCallback(() => setAvance({}), []);
  const terminar = useCallback(() => setAvance(null), []);
  const marcar = useCallback((reto, resultado = 'bien') => {
    setAvance((antes) => (antes && antes[reto] !== 'bien' ? { ...antes, [reto]: resultado } : antes));
  }, []);

  const valor = useMemo(
    () => ({ datos: activa ? datos : null, avance: avance ?? {}, empezar, terminar, marcar }),
    [activa, datos, avance, empezar, terminar, marcar],
  );
  return <Contexto value={valor}>{children}</Contexto>;
}
