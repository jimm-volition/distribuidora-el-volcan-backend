# Pedidos (puerto 8082)

Boletas, detalles y estados. No tiene productos ni stock: se los pide a Catálogo por REST (`client/CatalogoClient.java`).

| Método | Ruta | Permisos |
|---|---|---|
| GET | `/api/v1/boletas`, `/api/v1/boletas/{id}` | ADMIN y VENDEDOR: todas. CLIENTE: las propias |
| POST | `/api/v1/boletas` | ADMIN, CLIENTE |
| PUT | `/api/v1/boletas/{id}/estado` | ADMIN |

Estados: `RECIBIDA` → `EN_PREPARACION` → `ENTREGADA`. Se puede pasar a `CANCELADA` desde los dos primeros.

```json
{
  "nombreCliente": "Ana Pérez",
  "direccion": "Las Rosas 123",
  "comuna": "Chillán",
  "telefono": "+56912345678",
  "indicaciones": "Portón rojo",
  "formaPago": "EFECTIVO",
  "tipoPrecio": "RESIDENCIAL",
  "detalles": [{ "codigoProducto": "CL002", "cantidad": 2 }]
}
```

`formaPago`: `EFECTIVO`, `TRANSFERENCIA`, `TARJETA`. `indicaciones` es opcional.

El total y los precios los define el servidor, y el cliente es el correo del JWT. Cómo ejecutar y cómo funciona la saga: [README principal](../README.md).
