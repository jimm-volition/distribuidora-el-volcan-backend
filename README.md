# Backend — Distribuidora de Gas El Volcán

Cinco aplicaciones Spring Boot independientes. En la EA3 el catálogo y los pedidos eran un solo servicio; ahora cada uno tiene su responsabilidad, su base y su despliegue.

```text
React ──▶ gateway :8080 ─┬─ /api/v1/auth                   ─▶ auth     :8081 ─▶ gas_volcan_auth
                         ├─ /api/v1/productos, /categorias ─▶ catalogo :8083 ─▶ gas_volcan_catalogo
                         ├─ /api/v1/boletas                ─▶ pedidos  :8082 ─▶ gas_volcan_pedidos
                         └─ /api/v1/contactos              ─▶ contacto :8084 ─▶ gas_volcan_contacto
                                     pedidos ── REST interno ──▶ catalogo (reservar y liberar stock)
```

| Servicio | Responsabilidad |
|---|---|
| `gas-el-volcan-gateway` | Entrada única, CORS y Swagger reunido. Sin base de datos |
| `gas-el-volcan-auth` | Usuarios, login, registro y emisión del JWT |
| `gas-el-volcan-catalogo` | Categorías, productos y stock |
| `gas-el-volcan-pedidos` | Boletas, detalles y estados |
| `gas-el-volcan-contacto` | Mensajes de clientes a la distribuidora |

## Ejecutar

Requiere Docker Desktop.

```powershell
Copy-Item .env.example .env      # completar los valores
docker compose up --build -d
```

- API: `http://localhost:8080/api/v1/...`
- Swagger de todos los servicios: `http://localhost:8080/swagger-ui.html` (selector arriba a la derecha)
- Detener: `docker compose down` (agregar `-v` borra los datos)

Para trabajar en un servicio desde el IDE (Java 17 o superior): `docker compose up -d mysql` y luego `.\mvnw.cmd spring-boot:run` en cada carpeta. Todos leen el `.env` de esta carpeta.

## Permisos

| Recurso | Público | CLIENTE | VENDEDOR | ADMIN |
|---|---|---|---|---|
| Productos y categorías | Leer | Leer | Leer | CRUD |
| Boletas | — | Crear y ver las propias | Ver todas | Crear, ver todas y cambiar estado |
| Contactos | Enviar | Enviar | — | Leer, cambiar estado y eliminar |

Auth firma el JWT. Cada servicio lo valida por su cuenta con la misma `JWT_SECRET`; el gateway solo lo reenvía.

## Cómo se crea un pedido

Las boletas y el stock están en bases distintas, así que no hay una transacción común. Se usa una saga con compensación:

1. Pedidos genera una referencia y pide a Catálogo `POST /internal/v1/reservas`.
2. Catálogo descuenta el stock en una transacción (todo o nada) y devuelve nombres y precios vigentes.
3. Pedidos calcula el total, congela los precios y guarda la boleta.
4. Si el paso 3 falla, o Catálogo no alcanzó a responder, Pedidos llama a `POST /internal/v1/reservas/{referencia}/liberar`.

Liberar es idempotente: repetirlo no devuelve el stock dos veces. Cancelar una boleta usa la misma operación; si Catálogo no responde, la boleta conserva su estado y se puede reintentar.

Si Catálogo está caído, crear un pedido responde 503, pero consultar boletas sigue funcionando.

`/internal/**` exige la cabecera `X-Clave-Interna` y el gateway no lo publica.

**Limitación conocida:** si Pedidos se detiene justo entre los pasos 2 y 3, o falla también la compensación, la reserva queda activa sin boleta y hay que liberarla a mano. La mejora sería una tarea periódica que libere reservas sin boleta.

## Pruebas

Cada servicio tiene sus pruebas JUnit: `.\mvnw.cmd test` dentro de su carpeta (50 en total). `python pruebas/integracion.py` recorre el sistema completo por el gateway (44 comprobaciones, requiere una base recién creada).

## Despliegue

Ver [deploy/README.md](deploy/README.md).
