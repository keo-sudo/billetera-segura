# BilleteraSegura

**La billetera pensada para cuando algo sale mal.** Proyecto de portafolio con dinero ficticio: no procesa dinero real ni se conecta con bancos.

| Problema | Qué hace la billetera |
|---|---|
| Te equivocas de persona | Cada envío espera un minuto y se puede **deshacer** |
| Te obligan a abrirla | Un **PIN de emergencia** muestra solo un monto pequeño y esconde el resto |
| Engañan a un familiar | Un **guardián** que él eligió revisa los envíos raros antes de que lleguen |
| Te muestran un pago falso | El **comprobante** lleva un QR sellado que delata las capturas editadas |

**Pruébala sin registrarte:** https://billetera-segura.vercel.app

> El servidor es gratuito y se duerme si nadie entra. La primera visita puede tardar cerca de un minuto.


## Así se ve

<p>
  <img src="docs/01-presentacion.png" width="31%" alt="Pantalla de presentación" />
  <img src="docs/02-retos.png" width="31%" alt="Los cuatro retos de la demo" />
  <img src="docs/03-deshecho.png" width="31%" alt="Un envío deshecho: el dinero vuelve" />
</p>

Enviar y deshacer, antes de que el dinero llegue:

![Enviar un pago y deshacerlo antes de que llegue](docs/deshacer.gif)

> Hay un recorrido completo en video (`docs/billetera-demo.mp4`).


## Cómo está hecha

- **API:** Java 25, Spring Boot 4.2, PostgreSQL 17, Flyway
- **Web:** React 19 y Vite
- **Pruebas:** JUnit y Testcontainers, contra un PostgreSQL real y temporal

### Decisiones importantes

- **El dinero no se pierde ni se duplica.** Las cuentas se bloquean al moverlas, cada envío lleva una clave que evita el cobro doble y todo queda anotado en un libro de entradas y salidas.
- **El modo de emergencia vive en el servidor.** La web nunca recibe el saldo real, así que mirar el código de la página no lo revela.
- **El antifraude explica sus motivos.** Son reglas con puntaje; lo dudoso se retiene y lo decide una persona.
- **La demo pública no guarda datos reales.** El registro está cerrado, y cada visitante recibe cuentas propias que se borran a las 24 horas.

## 1000 envíos a la vez

![Comparación entre un código ingenuo y BilleteraSegura con la misma carga](docs/mil-transferencias.png)

El código ingenuo lee el saldo, resta y guarda. Usa una transacción y aun así falla: dos envíos leen el mismo saldo y el último en guardar borra lo que hizo el otro.

BilleteraSegura bloquea las dos cuentas antes de leerlas, siempre en el mismo orden para que dos envíos cruzados no se traben. Tiene un costo: en esa corrida tardó 13.4 s frente a 5.5 s, porque los envíos de una misma cuenta esperan su turno y cada uno pasa por el antifraude y el libro de movimientos.

Los 1200 pedidos salen juntos y la base atiende 30 a la vez. Medido en una laptop con 8 GB de RAM y PostgreSQL en Docker. Para repetirlo:

```bat
mvnw.cmd test -Dtest=MilTransferenciasTest
```

## Ataques contra mi propia billetera

Hice una copia vulnerable, que no se publica, para practicar los ataques y comprobar que la versión real los frena:

| Ataque | Qué responde BilleteraSegura |
|---|---|
| Pedir la cuenta de otro cambiando el id | 404, sin confirmar que existe |
| Inyección SQL en la búsqueda por celular | 400, el texto nunca llega a ser SQL |
| Cambiar el usuario dentro del token | 401, la firma no coincide |
| Usar un token copiado después de bloquear la app | 401, la sesión quedó anulada |

**El último encontró un error real.** Al pasar 2 minutos sin uso, la app tapaba la pantalla y pedía el PIN, pero el token seguía sirviendo hasta 30 minutos. Quien lo hubiera copiado podía ver y mover el dinero con la app bloqueada.

Ahora el servidor anula ese token al bloquear o cerrar sesión, y entrega otro que solo permite poner el PIN. Queda un límite conocido: si alguien copia el token mientras la app está abierta, le sirve hasta que se bloquee, se cierre la sesión o venza.

Los ataques quedaron como pruebas en `AtaquesTest`.

## Ejecutar en Windows (CMD)

Necesitas Java 25, Node.js y Docker Desktop abierto.

```bat
copy .env.example .env
docker compose up -d --wait
mvnw.cmd spring-boot:run
```

Abre `.env` y cambia los secretos de ejemplo por claves largas. En otra ventana:

```bat
cd web
npm install
npm run dev
```

- Web: http://localhost:5173
- Presentación de la versión pública: http://localhost:5173/?presentacion
- Documentación de la API: http://localhost:8081/api-docs

## Pruebas

```bat
mvnw.cmd test
```

## Publicación

La API se construye con el `Dockerfile` y usa el perfil `publica`, que cierra el registro y la documentación. Necesita estas variables:

| Variable | Dónde | Qué es |
|---|---|---|
| `DB_URL`, `DB_USUARIO`, `DB_PASSWORD` | API | Conexión a PostgreSQL |
| `JWT_SECRET` | API | Firma las sesiones |
| `COMPROBANTE_SECRET` | API | Sella los comprobantes |
| `WEB_ORIGEN` | API | Dirección de la web, la única que puede llamar a la API |
| `VITE_API` | Web | Dirección de la API |

## Autor

Renzo Zavala Trejo
