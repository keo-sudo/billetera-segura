import { useEffect, useState } from 'react';
import { pedir } from './api.js';

export default function usePedir(ruta) {
  const [estado, setEstado] = useState({ datos: null, error: '' });

  useEffect(() => {
    let vigente = true;
    pedir(ruta).then(
      (datos) => {
        if (vigente) setEstado({ datos, error: '' });
      },
      (error) => {
        if (vigente) setEstado({ datos: null, error: error.message });
      },
    );
    return () => {
      vigente = false;
    };
  }, [ruta]);

  return estado;
}