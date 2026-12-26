# BilleteraSegura

Billetera digital con **dinero ficticio**, hecha con Java 25, Spring Boot 4.2 y PostgreSQL 17.

> Proyecto en construcción. No procesa dinero real ni se conecta con bancos.

## Requisitos

- Java 25
- Docker Desktop

## Ejecutar en Windows (CMD)

```bat
copy .env.example .env
docker compose up -d --wait
mvnw.cmd spring-boot:run
```

- Probar la API: http://localhost:8081/api-docs
- Estado de la app: http://localhost:8081/actuator/health

## API

| Método | Ruta | Qué hace |
|---|---|---|
| POST | `/api/cuentas` | Crea una cuenta con S/ 1000 ficticios |
| GET | `/api/cuentas/{id}` | Muestra la cuenta y su saldo |
| POST | `/api/transferencias` | Envía dinero a otra cuenta |
| GET | `/api/cuentas/{id}/movimientos` | Muestra el historial |

## Pruebas

Docker Desktop debe estar abierto, porque las pruebas usan un PostgreSQL temporal.

```bat
mvnw.cmd test
```

## Autor

Renzo Zavala Trejo
