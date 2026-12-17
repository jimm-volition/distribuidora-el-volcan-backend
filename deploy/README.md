# Despliegue en AWS (EC2) — Gas El Volcán

Basado en la Guía 18. React y los cinco servicios quedan en una sola instancia EC2 Ubuntu, con una base MySQL por microservicio, un servicio systemd por aplicación y Nginx como único punto público.

```text
Internet ──80──▶ Nginx ─┬─ /                 → React (/var/www/gas-volcan)
                        └─ /gateway/api/...  → gateway 127.0.0.1:8080 → auth :8081 · pedidos :8082
                                                                        catalogo :8083 · contacto :8084
MySQL 8 (solo local): gas_volcan_{auth,catalogo,pedidos,contacto}, cada una con su usuario
```

Solo el puerto 80 es público (y el 22 para tu IP). Los demás escuchan en `127.0.0.1`.

React usa rutas relativas. En `.env.production`: `VITE_API_URL=/gateway`. Los prefijos de la EA3 (`/auth-service` y `/pedidos-service`) siguen funcionando y también llegan al gateway.

## Archivos

| Archivo | Para qué |
|---|---|
| `nginx/gas-volcan.conf` | Publica React y reenvía `/api/` al gateway. No expone Swagger |
| `systemd/gas-volcan-*.service` | Un proceso por aplicación, con reinicio automático |
| `preparar-servidor.sh` | Se corre **una vez**: instala paquetes, crea bases y usuarios, genera secretos y `/etc/gas-volcan/*.env` |
| `migrar-desde-ea3.sql` | Separa la base de la EA3 en catálogo y pedidos. Lo llama `preparar-servidor.sh` si hace falta |
| `instalar-version.sh` | Se corre en **cada publicación**: reemplaza los JAR y el frontend, reinicia y comprueba |
| `publicar.ps1` | Desde Windows: compila todo, lo copia a la EC2 y llama a los scripts |

Los secretos se generan en el servidor y quedan solo en `/etc/gas-volcan/*.env` (`chmod 600`, dueño root). No están en Git.

> **Servidor que ya tiene la EA3:** la primera publicación debe llevar `-Preparar`. Conserva los usuarios, respalda la base en `/root` y migra productos y boletas.

## 1. Crear la instancia (consola de AWS, Learner Lab)

1. En el Learner Lab: **Start Lab**, esperar el punto verde y abrir **AWS**.
2. En **AWS Details**, descargar la llave **PEM** (`labsuser.pem`).
3. Ir a **EC2 → Launch instance**:
   - Nombre: `gas-el-volcan`
   - Imagen: **Ubuntu Server 24.04 LTS**
   - Tipo: **t3.medium** (5 servicios Java + MySQL usan unos 2,5 GB de RAM; `t3.small` no alcanza)
   - Key pair: **vockey**
   - Network settings → **Edit** → Security group nuevo con dos reglas:
     - SSH, puerto 22, origen **My IP**
     - HTTP, puerto 80, origen **Anywhere (0.0.0.0/0)**
   - **No** abrir 8080 a 8084 ni 3306.
   - Almacenamiento: 16 GB.
4. **Launch instance** y copiar la **Public IPv4 address**.
5. (Recomendado) **Elastic IPs → Allocate → Associate** a la instancia, para que la IP no cambie al reiniciar el laboratorio.

## 2. Preparar la llave en Windows (una vez)

```powershell
icacls .\labsuser.pem /inheritance:r
icacls .\labsuser.pem /grant:r "$($env:USERNAME):(R)"
ssh -i .\labsuser.pem ubuntu@IP_PUBLICA     # probar que entra; salir con exit
```

## 3. Publicar (desde Windows, en esta carpeta `deploy`)

Primera vez (prepara el servidor y publica):
```powershell
.\publicar.ps1 -Ip IP_PUBLICA -Llave C:\ruta\labsuser.pem -Front C:\ruta\gas-el-volcan-react -Preparar
```
Pide las contraseñas de los 3 usuarios de prueba (Enter deja las de la demo).

Cada vez que cambie el código (sin `-Preparar`):
```powershell
.\publicar.ps1 -Ip IP_PUBLICA -Llave C:\ruta\labsuser.pem -Front C:\ruta\gas-el-volcan-react
```

Al final el script muestra las comprobaciones a través de Nginx (productos 200, boletas sin token 401, etc.). La aplicación queda en `http://IP_PUBLICA`.

## 4. Swagger sin abrir puertos (túnel SSH)

```powershell
ssh -i C:\ruta\labsuser.pem -L 18080:127.0.0.1:8080 ubuntu@IP_PUBLICA
```
Con esa terminal abierta: `http://localhost:18080/swagger-ui.html` muestra los cuatro servicios. "Try it out" funciona, porque la página y la API comparten origen.

## 5. Diagnóstico (en la EC2)

```bash
sudo systemctl status 'gas-volcan-*' nginx mysql --no-pager
sudo journalctl -u gas-volcan-auth -n 80 --no-pager
sudo journalctl -u gas-volcan-pedidos -n 80 --no-pager   # o gateway, catalogo, contacto
sudo tail -n 50 /var/log/nginx/error.log
sudo ss -lntp | grep -E '80|808[0-4]|3306'
```

| Síntoma | Revisar |
|---|---|
| 502 Bad Gateway | El servicio no arrancó: `journalctl` del servicio |
| 503 "El servicio no está disponible" | Un microservicio está caído: `systemctl status 'gas-volcan-*'` |
| 503 solo al crear pedidos | Catálogo caído, o `CLAVE_INTERNA` distinta en `catalogo.env` y `pedidos.env` |
| 401 con token válido | `JWT_SECRET` distinto entre los `.env` |
| Access denied for user | `DB_USER`/`DB_PASSWORD` del `.env` del servicio |
| La página no carga | Security group sin el puerto 80, o la IP cambió |
| Recargar `/catalogo` da 404 | Falta `try_files` en Nginx |

## Learner Lab: tener en cuenta

- Al terminar la sesión del laboratorio la instancia **se detiene**. Antes de la presentación: **Start Lab**, esperar 1–2 minutos y abrir `http://IP_PUBLICA`. Los servicios arrancan solos (systemd).
- Sin Elastic IP, la IP pública cambia en cada inicio. El frontend sigue funcionando (rutas relativas); solo hay que usar la IP nueva en el navegador y en `ssh`/`publicar.ps1`.
- Si se crea una instancia nueva, hay que volver a correr `publicar.ps1 ... -Preparar`.
