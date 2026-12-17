# Contacto (puerto 8084)

Mensajes que los clientes envían a la distribuidora.

| Método | Ruta | Permisos |
|---|---|---|
| POST | `/api/v1/contactos` | Público |
| GET | `/api/v1/contactos`, `/api/v1/contactos/{id}` | ADMIN |
| PUT | `/api/v1/contactos/{id}/estado` | ADMIN |
| DELETE | `/api/v1/contactos/{id}` | ADMIN |

```json
{ "nombre": "Ana", "correo": "ana@example.com", "asunto": "COBERTURA", "mensaje": "¿Llegan a San Carlos?" }
```

`asunto`: `PEDIDO`, `COBERTURA`, `COMERCIAL`, `OTRO`. `estado`: `NUEVO`, `LEIDO`, `RESPONDIDO`. Cómo ejecutar: [README principal](../README.md).
