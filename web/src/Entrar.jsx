import { useState } from 'react';
import { entrar, entrarALaDemo, pedir } from './api.js';
import { useDemo } from './Demo.jsx';
import { Dibujo, Flecha } from './Piezas.jsx';

export default function Entrar({ aviso, registroAbierto, alEntrar, alEntrarDemo }) {
  const { empezar } = useDemo();
  const [esRegistro, setEsRegistro] = useState(false);
  const [error, setError] = useState('');
  const [campos, setCampos] = useState({});
  const [cargando, setCargando] = useState(false);

  async function enviar(evento) {
    evento.preventDefault();
    const datos = Object.fromEntries(new FormData(evento.currentTarget));
    setError('');
    setCampos({});
    setCargando(true);
    try {
      if (esRegistro) {
        const celular = datos.celular.replace(/\D/g, '');
        await pedir('/auth/registro', { metodo: 'POST', cuerpo: { ...datos, celular } });
      }
      alEntrar(await entrar(datos.correo, datos.contrasena));
    } catch (e) {
      setCampos(e.campos ?? {});
      setError(e.estado === 401 ? 'Correo o contraseña incorrectos' : e.message);
      setCargando(false);
    }
  }

  async function probar() {
    setError('');
    setCargando(true);
    try {
      await entrarALaDemo();
      empezar();
      alEntrarDemo();
    } catch (e) {
      setError(e.message);
      setCargando(false);
    }
  }

  // La version publica no crea cuentas: asi no guarda datos reales de nadie.
  if (!registroAbierto) {
    return (
      <main className="pantalla alta entrar">
        <p className="marca"><Dibujo nombre="marca" />BilleteraSegura</p>
        <Dibujo nombre="demo" clase="ilustracion" />
        <h1 className="titular">Pensada para<br />cuando algo<br /><span className="marcador">sale mal</span></h1>
        <p className="texto-guia">
          Deshaz un envío, protégete de un robo y descubre pagos falsos. Todo con dinero ficticio.
        </p>
        <footer className="pie">
          {(error || aviso) && <p className="error" role="alert">{error || aviso}</p>}
          <button className="boton principal con-flecha" onClick={probar} disabled={cargando}>
            {cargando ? 'Preparando tus cuentas…' : 'Probar sin registrarme'}<Flecha />
          </button>
          <p className="nota">Proyecto de Renzo Zavala Trejo. No pide tus datos.</p>
        </footer>
      </main>
    );
  }

  function cambiarModo() {
    setEsRegistro(!esRegistro);
    setError('');
    setCampos({});
  }

  return (
    <main className="pantalla entrar">
      <p className="marca"><Dibujo nombre="marca" />BilleteraSegura</p>
      {!esRegistro && <Dibujo nombre="entrar" clase="ilustracion" />}

      <h1 className="titular">
        {esRegistro
          ? <>Crea tu<br /><span className="marcador">cuenta</span></>
          : <>Tu dinero,<br /><span className="marcador">a salvo</span></>}
      </h1>

      <form onSubmit={enviar} key={esRegistro ? 'registro' : 'login'}>
        {esRegistro && (
          <>
            <Campo nombre="nombre" etiqueta="Nombre y apellido" autoComplete="name" maxLength={100} error={campos.nombre} />
            <Campo nombre="celular" etiqueta="Celular" type="tel" autoComplete="tel-national" placeholder="900 000 000" error={campos.celular} />
          </>
        )}
        <Campo nombre="correo" etiqueta="Correo" type="email" autoComplete="email" maxLength={254} error={campos.correo} />
        <Campo
          nombre="contrasena"
          etiqueta="Contraseña"
          type="password"
          autoComplete={esRegistro ? 'new-password' : 'current-password'}
          minLength={esRegistro ? 10 : undefined}
          maxLength={72}
          ayuda={esRegistro ? 'Mínimo 10 caracteres' : undefined}
          error={campos.contrasena}
        />

        {(error || aviso) && <p className="error" role="alert">{error || aviso}</p>}

        <button className="boton principal con-flecha" disabled={cargando}>
          {cargando ? 'Un momento…' : esRegistro ? 'Crear cuenta' : 'Entrar'}
          <Flecha />
        </button>
      </form>

      {!esRegistro && (
        <button type="button" className="boton contorno" onClick={probar} disabled={cargando}>
          Probar sin registrarme
        </button>
      )}
      <button type="button" className="enlace" onClick={cambiarModo}>
        {esRegistro ? 'Ya tengo cuenta' : 'Crear una cuenta nueva'}
      </button>
      <p className="nota">Proyecto de demostración con dinero ficticio</p>
    </main>
  );
}

function Campo({ nombre, etiqueta, ayuda, error, ...resto }) {
  const detalle = error ?? ayuda;
  return (
    <div className="campo">
      <label htmlFor={nombre}>{etiqueta}</label>
      <input
        id={nombre}
        name={nombre}
        required
        aria-invalid={Boolean(error)}
        aria-describedby={detalle ? `${nombre}-detalle` : undefined}
        {...resto}
      />
      {detalle && <small id={`${nombre}-detalle`} className={error ? 'mal' : ''}>{detalle}</small>}
    </div>
  );
}