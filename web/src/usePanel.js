import { useCallback, useEffect, useState } from 'react';
import { pedir } from './api.js';

const CADA = 15_000;

/** Trae mi guardian, a quienes protejo y que debo revisar. Se actualiza solo mientras la pantalla esta abierta. */
export default function usePanel() {
  const [panel, setPanel] = useState(null);

  // Si falla no muestra nada: es un aviso extra y no debe tapar la pantalla.
  const recargar = useCallback(() => pedir('/guardian').then(setPanel, () => {}), []);

  useEffect(() => {
    recargar();
    const intervalo = setInterval(recargar, CADA);
    return () => clearInterval(intervalo);
  }, [recargar]);

  return { panel, recargar };
}
