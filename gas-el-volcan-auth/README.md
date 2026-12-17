# Auth (puerto 8081)

Usuarios, login, registro y emisión del JWT. Es el **único** servicio que crea usuarios y firma tokens; los demás (catálogo, pedidos y contacto) solo los validan, con la misma clave y el mismo emisor. No comparten tablas ni clases.

Cómo ejecutar y arquitectura completa: [README principal](../README.md). Los usuarios de prueba se crean con las variables `SEED_*_PASSWORD` del `.env` de la raíz.

Pruebas: `.\mvnw.cmd test` (18 pruebas de JwtService y AuthService, sin necesidad de MySQL).

## Endpoints

| Método | Ruta | Acceso | Recibe | Responde |
|---|---|---|---|---|
| POST | `/api/v1/auth/login` | Público | `{ "correo", "password" }` | 200 `{ token, correo, rol, nombre }` · 400 formato · 401 credenciales |
| POST | `/api/v1/auth/registro` | Público | `{ "nombre", "correo", "password", "telefono" }` | 201 igual que login, rol `CLIENTE` · 400 · 409 correo repetido |
| GET | `/api/v1/auth/me` | Con token | `Authorization: Bearer <token>` | 200 `{ correo, rol, nombre }` · 401 sin token, vencido, alterado o usuario desactivado |
| POST | `/api/v1/auth/refresh` | Con token vigente | `Authorization: Bearer <token>` | 200 igual que login, con un token nuevo · 401 vencido, alterado, usuario desactivado o sesión sobre 8 horas |

### Renovación del token

React llama a `/refresh` 5 minutos antes de que venza el token, así la sesión no se corta mientras el usuario trabaja:

- Solo se renueva un token **todavía vigente**. Uno vencido o alterado no sirve para pedir otro.
- Se vuelve a leer el usuario en la base: si lo desactivaron no se renueva, y si le cambiaron el rol, el token nuevo trae el rol actual.
- El token lleva el claim `sesionHasta` (8 horas desde el login, `JWT_MAX_SESSION_MS`). Al renovar se conserva, y ningún token vence después de ese límite. Pasadas las 8 horas hay que volver a ingresar.

Cualquier otra ruta responde 401 (sin token) o 403 (con token). Los errores usan el mismo JSON que los demás servicios:

```json
{ "timestamp": "...", "status": 401, "error": "Unauthorized",
  "mensaje": "Correo o contrasena incorrectos", "ruta": "/api/v1/auth/login", "detalles": {} }
```

## Contrato del JWT (lo que validan los demás servicios)

| Campo | Valor |
|---|---|
| Algoritmo | HS256, clave `JWT_SECRET` (Base64, 32 bytes o más) |
| `iss` | `gas-el-volcan-auth` (`JWT_ISSUER`) |
| `sub` | correo del usuario, en minúsculas |
| `rol` | `ADMIN`, `VENDEDOR` o `CLIENTE` |
| `nombre` | nombre para mostrar |
| `exp` | emisión + `JWT_EXPIRATION_MS` (1 hora por defecto), sin pasar de `sesionHasta` |
| `sesionHasta` | límite para renovar: login + `JWT_MAX_SESSION_MS` (8 horas). Los demás lo ignoran |

## Seguridad

- Las contraseñas se guardan solo como hash BCrypt (`$2a$10$...`).
- El registro público **siempre** crea un `CLIENTE`. El rol no se acepta desde el navegador.
- El login responde el mismo mensaje si el correo no existe o si la clave es incorrecta, así no revela qué correos están registrados.
- Un usuario desactivado no puede iniciar sesión, y `/me` rechaza su token aunque todavía no haya vencido.
- Sin sesión de servidor (`STATELESS`). CORS abierto solo hacia `FRONTEND_URL`.
- Ni la clave JWT, ni las contraseñas de prueba, ni la clave de MySQL están en el código: vienen del `.env`.

## Usuarios de prueba

Se crean al arrancar si su correo no existe y si su variable `SEED_*_PASSWORD` tiene valor.

| Correo | Rol |
|---|---|
| `admin@volcan.cl` | ADMIN |
| `vendedor@volcan.cl` | VENDEDOR |
| `cliente@volcan.cl` | CLIENTE |
