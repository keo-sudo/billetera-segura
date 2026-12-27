
const moneda = new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' });
const fechaHora = new Intl.DateTimeFormat('es-PE', { dateStyle: 'medium', timeStyle: 'short' });

export const soles = (monto) => moneda.format(monto);

export const fecha = (texto) => fechaHora.format(new Date(texto));

export const celularConEspacios = (celular) => celular.replace(/(\d{3})(?=\d)/g, '$1 ');

export const iniciales = (nombre) =>
  nombre.trim().split(/\s+/).slice(0, 2).map((parte) => parte[0]).join('').toUpperCase();