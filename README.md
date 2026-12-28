# BilleteraSegura

**La billetera pensada para cuando algo sale mal.** Proyecto de portafolio con dinero ficticio: no procesa dinero real ni se conecta con bancos.

| Problema | Qué hace la billetera |
|---|---|
| Te equivocas de persona | Cada envío espera un minuto y se puede **deshacer** |
| Te obligan a abrirla | Un **PIN de emergencia** muestra solo un monto pequeño y esconde el resto |
| Engañan a un familiar | Un **guardián** que él eligió revisa los envíos raros antes de que lleguen |
| Te muestran un pago falso | El **comprobante** lleva un QR sellado que delata las capturas editadas |

## Cómo está hecha

- **API:** Java 25, Spring Boot 4.2, PostgreSQL 17, Flyway
- **Web:** React 19 y Vite
- **Pruebas:** JUnit y Testcontainers, contra un PostgreSQL real y temporal

### Decisiones importantes

- **El dinero no se pierde ni se duplica.** Las cuentas se bloquean al moverlas, cada envío lleva una clave que evita el cobro doble y todo queda anotado en un libro de entradas y salidas.
- **El modo de emergencia vive en el servidor.** La web nunca recibe el saldo real, así que mirar el código de la página no lo revela.
- **El antifraude explica sus motivos.** Son reglas con puntaje; lo dudoso se retiene y lo decide una persona.
- **La demo pública no guarda datos reales.** El registro está cerrado, y cada visitante recibe cuentas propias que se borran a las 24 horas.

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
