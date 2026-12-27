const CLAVE = 'billetera-token';

// Se borra solo al cerrar la pestana.
let token = sessionStorage.getItem(CLAVE);

export class ErrorApi extends Error {
  constructor(mensaje, estado, campos = {}) {
    super(mensaje);
    this.estado = estado;
    this.campos = campos;
  }
}

export const haySesion = () => token !== null;

export function salir() {
  token = null;
  sessionStorage.removeItem(CLAVE);
}

export async function pedir(ruta, { metodo = 'GET', cuerpo, cabeceras = {} } = {}) {
  let respuesta;
  try {
    respuesta = await fetch(`/api${ruta}`, {
      method: metodo,
      headers: {
        ...(cuerpo && { 'Content-Type': 'application/json' }),
        ...(token && { Authorization: `Bearer ${token}` }),
        ...cabeceras,
      },
      body: cuerpo && JSON.stringify(cuerpo),
    });
  } catch {
    throw new ErrorApi('No hay conexión con el servidor', 0);
  }

  const datos = await respuesta.json().catch(() => null);
  if (respuesta.ok) return datos;

  if (respuesta.status === 401 && token) {
    salir();
    window.dispatchEvent(new Event('sesion-vencida'));
  }
  throw new ErrorApi(
    datos?.detail ?? 'El servidor no pudo responder. Intenta otra vez',
    respuesta.status,
    datos?.campos,
  );
}

export async function entrar(correo, contrasena) {
  const datos = await pedir('/auth/login', { metodo: 'POST', cuerpo: { correo, contrasena } });
  token = datos.token;
  sessionStorage.setItem(CLAVE, token);
}

/** Trae mi cuenta. Si es la primera vez que entro, la crea. */
export async function obtenerCuenta() {
  try {
    return await pedir('/cuentas/mia');
  } catch (error) {
    if (error.estado !== 404) throw error;
  }
  try {
    return await pedir('/cuentas', { metodo: 'POST' });
  } catch (error) {
    // Otro pedido la creo un instante antes.
    if (error.estado === 409) return pedir('/cuentas/mia');
    throw error;
  }
}