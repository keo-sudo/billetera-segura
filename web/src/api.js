const CLAVE = 'billetera-token';
// En tu PC queda vacia y Vite pasa los pedidos a Java. En Vercel es la direccion de Render.
const SERVIDOR = import.meta.env.VITE_API ?? '';
const REINTENTAR_CADA = 3000;

// Se borra solo al cerrar la pestana.
let token = sessionStorage.getItem(CLAVE);
// Mientras el servidor bloquea la sesion, los demas pedidos esperan al token nuevo.
let bloqueo = null;

export class ErrorApi extends Error {
  constructor(mensaje, estado, campos = {}) {
    super(mensaje);
    this.estado = estado;
    this.campos = campos;
  }
}

export const haySesion = () => token !== null;

function salir() {
  token = null;
  sessionStorage.removeItem(CLAVE);
}

async function enviar(ruta, { metodo = 'GET', cuerpo, cabeceras = {}, conSesion = true } = {}) {
  const usado = conSesion ? token : null;
  let respuesta;
  try {
    respuesta = await fetch(`${SERVIDOR}/api${ruta}`, {
      method: metodo,
      headers: {
        ...(cuerpo && { 'Content-Type': 'application/json' }),
        ...(usado && { Authorization: `Bearer ${usado}` }),
        ...cabeceras,
      },
      body: cuerpo && JSON.stringify(cuerpo),
    });
  } catch {
    throw new ErrorApi('No hay conexión con el servidor', 0);
  }

  const datos = await respuesta.json().catch(() => null);
  if (respuesta.ok) return datos;

  // Un pedido viejo puede volver tarde, con un token que ya se cambio: ese 401 no termina la sesion.
  if (respuesta.status === 401 && usado && usado === token && !bloqueo) {
    salir();
    window.dispatchEvent(new Event('sesion-vencida'));
  }
  throw new ErrorApi(
    datos?.detail ?? 'El servidor no pudo responder. Intenta otra vez',
    respuesta.status,
    datos?.campos,
  );
}

export async function pedir(ruta, opciones) {
  if (bloqueo) await bloqueo;
  return enviar(ruta, opciones);
}

function guardarToken(nuevo) {
  token = nuevo;
  sessionStorage.setItem(CLAVE, token);
}

/** Devuelve si ademas hace falta el PIN para abrir la billetera. */
export async function entrar(correo, contrasena) {
  const datos = await pedir('/auth/login', { metodo: 'POST', cuerpo: { correo, contrasena } });
  guardarToken(datos.token);
  return datos.pidePin;
}

/** Crea cuentas ficticias solo para este visitante y entra. */
export async function entrarALaDemo() {
  const datos = await pedir('/demo', { metodo: 'POST', conSesion: false });
  guardarToken(datos.token);
}

/** Anula el token en el servidor: si alguien lo copio, deja de servirle. Queda uno que solo permite poner el PIN. */
export function bloquearSesion() {
  bloqueo ??= cambiarPorBloqueado().finally(() => {
    bloqueo = null;
  });
  return bloqueo;
}

async function cambiarPorBloqueado() {
  while (token) {
    try {
      const datos = await enviar('/auth/bloquear', { metodo: 'POST' });
      if (token) guardarToken(datos.token);
      return;
    } catch (error) {
      if (error.estado !== 0) {
        salir();
        window.dispatchEvent(new Event('sesion-vencida'));
        return;
      }
      // Sin internet: lo intenta hasta lograrlo.
      await new Promise((listo) => setTimeout(listo, REINTENTAR_CADA));
    }
  }
}

/** Cierra la sesion aqui y en el servidor. */
export function cerrarSesion() {
  if (token && !bloqueo) enviar('/auth/salir', { metodo: 'POST' }).catch(() => {});
  salir();
}

export async function abrirConPin(pin) {
  const datos = await pedir('/pin/entrar', { metodo: 'POST', cuerpo: { pin } });
  guardarToken(datos.token);
}

/** Falla si la contrasena no es la mia. No toca la sesion abierta. */
export async function comprobarContrasena(contrasena) {
  const { correo } = await pedir('/auth/yo');
  await pedir('/auth/login', { metodo: 'POST', cuerpo: { correo, contrasena }, conSesion: false });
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