# Catálogo (puerto 8083)

Categorías, productos y stock. Al iniciar carga los 14 productos de `seed/productos.json` que falten.

| Método | Ruta | Permisos |
|---|---|---|
| GET | `/api/v1/productos` (`?categoria=`), `/api/v1/productos/{codigo}` | Público |
| POST, PUT, DELETE | `/api/v1/productos` | ADMIN. DELETE desactiva, no borra |
| GET | `/api/v1/categorias`, `/api/v1/categorias/{id}` | Público |
| POST, PUT, DELETE | `/api/v1/categorias` | ADMIN. No se elimina si tiene productos |
| POST | `/internal/v1/reservas`, `/internal/v1/reservas/{referencia}/liberar` | Solo Pedidos, con `X-Clave-Interna` |

Cómo ejecutar: [README principal](../README.md).
