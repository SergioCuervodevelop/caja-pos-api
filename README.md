# Caja POS API

API REST de punto de venta para una tienda: los cajeros abren su caja con una base de efectivo, registran ventas (efectivo, tarjeta o transferencia) y al final del turno cierran la caja con **arqueo**: el sistema calcula cuánto efectivo debería haber y lo compara con lo contado.

Hecho con **Java 17, Spring Boot 4, Spring Security con JWT, JPA, PostgreSQL, Flyway y Docker**.

## Funcionalidades

- **Login con JWT** y dos roles:
  - `CASHIER` (cajero): abre/cierra su caja, registra ventas, consulta productos.
  - `ADMIN` (administrador): además crea productos y usuarios, ajusta inventario, anula ventas y ve todas las cajas.
- **Caja**: apertura con base, reporte en vivo y cierre con efectivo esperado, contado y diferencia (faltante o sobrante).
- **Ventas**: varios productos por venta, cálculo de total y vueltas, descuento de inventario.
- **Anulación** (solo administrador y solo con la caja abierta): devuelve el inventario y deja de sumar en el cierre.
- **Productos**: búsqueda por nombre, consulta por código de barras, creación, edición y ajuste de stock.
- **Usuarios**: creación y desactivación (no se borran, para no perder el historial de ventas).

## Reglas de negocio

| Regla | Dónde se valida |
|---|---|
| No se puede vender sin una caja abierta | `SaleService` |
| Un cajero solo puede tener una caja abierta | `CashSessionService` y un índice único parcial en PostgreSQL |
| No se vende más que el stock ni productos inactivos | `Product.decreaseStock` |
| En efectivo, lo recibido debe cubrir el total; tarjeta y transferencia se cobran exactos | `Sale.registerPayment` |
| Efectivo esperado = base + ventas en efectivo (sin anuladas) | `CashSession.expectedCash` |
| Diferencia = contado − esperado (negativa = faltante) | `CashSession.close` |
| No se anula una venta de una caja ya cerrada | `Sale.voidSale` |
| Un cajero solo ve sus propias ventas y cajas | `SaleService` / `CashSessionService` |

## Arquitectura

Paquetes **por funcionalidad** (cada módulo tiene su entidad, repositorio, servicio, controlador y DTOs):

```
com.sergiocuervo.cajapos
├── auth/          # Login, generación de JWT y configuración de Spring Security
├── user/          # Usuarios, roles y creación de los usuarios iniciales
├── product/       # Catálogo e inventario
├── cashsession/   # Apertura, reporte y cierre de caja
├── sale/          # Ventas y anulaciones
└── shared/        # Excepciones, manejo de errores y utilidades de dinero
```

Decisiones principales:

- **Modelo de dominio rico**: las reglas viven en las entidades (`Sale.register`, `CashSession.close`, `Product.decreaseStock`); los servicios solo cargan datos, llaman al dominio y guardan. Así las reglas se prueban con pruebas unitarias sin base de datos.
- **JWT sin librerías externas**: se usa el soporte de Spring Security (`spring-boot-starter-security-oauth2-resource-server`, Nimbus) para firmar con HS256 y validar los tokens. La API es *stateless*: no hay sesión en el servidor, por eso CSRF está desactivado.
- **Autorización por método** con `@PreAuthorize("hasRole('ADMIN')")` en los controladores, y validación de dueño (cajero solo ve lo suyo) en los servicios.
- **Bloqueo optimista** (`@Version`) en productos: si dos cajas venden el mismo producto al mismo tiempo, la segunda recibe 409 en lugar de dejar el inventario mal.
- **Concurrencia en apertura de caja**: además de la validación en el servicio, un índice único parcial (`WHERE status = 'OPEN'`) en PostgreSQL impide dos cajas abiertas aunque lleguen dos peticiones a la vez. Como H2 no soporta índices parciales, esa migración está en `db/vendor/postgresql` y Flyway la aplica solo en ese motor.
- **Precio congelado en la venta**: cada ítem guarda nombre y precio del momento; si el producto cambia después, la venta no cambia.
- **Reporte calculado en la base**: los totales por medio de pago se obtienen con una consulta `GROUP BY`, no cargando todas las ventas en memoria.
- **Errores con formato estándar** `ProblemDetail` (RFC 9457): 400 validación, 401 sin token o credenciales inválidas, 403 sin permiso, 404 no existe, 409 regla de negocio o conflicto.
- **Dinero con `BigDecimal`** y 2 decimales, nunca `double`.
- **Secretos por variables de entorno**: la clave JWT y las contraseñas iniciales no están en el código ni en las migraciones.

## Ejecutar

### Con Docker (recomendado)

```bash
cp .env.example .env   # opcional: cambia claves y puerto
docker compose up --build
```

La API queda en http://localhost:8080. Flyway crea las tablas y carga 10 productos de ejemplo. La primera vez se crean dos usuarios (solo para pruebas locales; en otro entorno cambia sus contraseñas con `ADMIN_PASSWORD` y `CASHIER_PASSWORD`):

| Usuario | Contraseña | Rol |
|---|---|---|
| `admin` | `Admin123*` | ADMIN |
| `cajero` | `Cajero123*` | CASHIER |

### Local

Requiere Java 17+ y una base PostgreSQL (puedes levantar solo la base con `docker compose up postgres`, queda en el puerto 5434):

```bash
DB_URL=jdbc:postgresql://localhost:5434/cajapos ./mvnw spring-boot:run
```

## Ejemplo de uso

```bash
# 1. Iniciar sesión como cajero
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"cajero","password":"Cajero123*"}' | jq -r .token)

# 2. Abrir la caja con 100.000 de base
curl -X POST localhost:8080/api/cash-sessions/open \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"openingAmount":100000}'

# 3. Vender 2 arroces y 1 café en efectivo, pagando con 20.000
curl -X POST localhost:8080/api/sales \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"items":[{"productId":1,"quantity":2},{"productId":4,"quantity":1}],"paymentMethod":"CASH","amountReceived":20000}'
# -> total 16.200, vueltas 3.800

# 4. Cerrar la caja: se esperaban 116.200 y se contaron 115.000
curl -X POST localhost:8080/api/cash-sessions/current/close \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"countedAmount":115000}'
# -> "expectedCash": 116200.00, "difference": -1200.00 (faltante)
```

## Endpoints

| Método | Ruta | Rol | Descripción |
|---|---|---|---|
| POST | `/api/auth/login` | público | Devuelve el token JWT |
| GET | `/api/products?name=` | todos | Buscar productos |
| GET | `/api/products/code/{code}` | todos | Producto por código de barras |
| POST | `/api/products` | ADMIN | Crear producto |
| PUT | `/api/products/{id}` | ADMIN | Editar nombre, precio y disponibilidad |
| PATCH | `/api/products/{id}/stock` | ADMIN | Ajustar inventario |
| POST | `/api/cash-sessions/open` | todos | Abrir mi caja |
| GET | `/api/cash-sessions/current` | todos | Reporte de mi caja abierta |
| POST | `/api/cash-sessions/current/close` | todos | Cerrar mi caja con arqueo |
| GET | `/api/cash-sessions` | ADMIN | Todas las cajas |
| GET | `/api/cash-sessions/{id}/report` | dueño o ADMIN | Reporte de una caja |
| POST | `/api/sales` | todos | Registrar venta |
| GET | `/api/sales/current-session` | todos | Ventas de mi caja abierta |
| GET | `/api/sales/{id}` | dueño o ADMIN | Detalle de una venta |
| POST | `/api/sales/{id}/void` | ADMIN | Anular venta |
| GET | `/api/users` | ADMIN | Listar usuarios |
| POST | `/api/users` | ADMIN | Crear usuario |
| PATCH | `/api/users/{id}/deactivate` | ADMIN | Desactivar usuario |

## Pruebas

```bash
./mvnw test
```

- **Unitarias del dominio** (`SaleTest`, `CashSessionTest`): vueltas, stock insuficiente, productos repetidos, anulación, cierre con faltante.
- **De integración** (`PosFlowIntegrationTest`): levantan la aplicación completa con H2 y las migraciones de Flyway, hacen login real y prueban 401/403, un turno completo (apertura, ventas, anulación, cierre) y que una venta fallida no cambie el inventario.

## Ramas

- `main`: versiones estables, etiquetadas (`v1.0.0`).
- `develop`: integración.
- `feature/*`: una rama por funcionalidad, unida a `develop` con `--no-ff`.
