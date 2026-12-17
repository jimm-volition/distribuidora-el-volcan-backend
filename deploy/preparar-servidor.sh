#!/usr/bin/env bash
# Prepara una instancia EC2 Ubuntu UNA sola vez (Guia 18, pasos 6, 10, 11 y 14):
#   - instala MySQL 8, Java 21, Nginx
#   - crea una base y un usuario MySQL por microservicio
#   - genera las contrasenas de base y el JWT_SECRET (no quedan en Git ni en la pantalla)
#   - crea un /etc/gas-volcan/SERVICIO.env por microservicio (chmod 600, solo root)
#   - si el servidor viene de la EA3, separa la base de pedidos en catalogo + pedidos
#   - instala los servicios systemd y el sitio de Nginx
# Uso (en la EC2):  sudo bash /tmp/gas-volcan/deploy/preparar-servidor.sh
# Se puede volver a correr: no pisa los .env ni las contrasenas que ya existen.
set -euo pipefail

if [[ $EUID -ne 0 ]]; then echo "Ejecutar con sudo"; exit 1; fi
DIR="$(cd "$(dirname "$0")" && pwd)"
ENV_DIR=/etc/gas-volcan

echo "==> Instalando paquetes"
export DEBIAN_FRONTEND=noninteractive
timedatectl set-timezone America/Santiago # fechas de boletas y mensajes en hora de Chile
apt-get update -q
apt-get install -y -q mysql-server openjdk-21-jre-headless nginx curl openssl
systemctl enable --now mysql nginx

echo "==> IP publica de la instancia"
TOKEN=$(curl -s -X PUT http://169.254.169.254/latest/api/token -H "X-aws-ec2-metadata-token-ttl-seconds: 60")
IP=$(curl -s -H "X-aws-ec2-metadata-token: $TOKEN" http://169.254.169.254/latest/meta-data/public-ipv4 || true)
echo "    ${IP:-no disponible}"

mkdir -p "$ENV_DIR"
chmod 755 "$ENV_DIR"

SERVICIOS_BD=(auth catalogo pedidos contacto)
SERVICIOS=("${SERVICIOS_BD[@]}" gateway)

# Valor de una variable en un .env ya existente (vacio si no esta).
leer() { [[ -f "$ENV_DIR/$1.env" ]] && sed -n "s/^$2=//p" "$ENV_DIR/$1.env" | head -1 || true; }

# En un servidor de la EA3 se reutilizan los secretos que ya existen.
JWT_SECRET=$(leer auth JWT_SECRET); JWT_SECRET=${JWT_SECRET:-$(openssl rand -base64 32)}
CLAVE_INTERNA=$(leer catalogo CLAVE_INTERNA); CLAVE_INTERNA=${CLAVE_INTERNA:-$(openssl rand -hex 24)}

if [[ ! -f "$ENV_DIR/auth.env" ]]; then
  echo "Contrasenas de los usuarios de prueba (Enter = valor de la demo):"
  read -r -p "  admin@volcan.cl    [Admin1234]: " SEED_ADMIN;    SEED_ADMIN=${SEED_ADMIN:-Admin1234}
  read -r -p "  vendedor@volcan.cl [Vendedor1]: " SEED_VENDEDOR; SEED_VENDEDOR=${SEED_VENDEDOR:-Vendedor1}
  read -r -p "  cliente@volcan.cl  [Cliente123]: " SEED_CLIENTE; SEED_CLIENTE=${SEED_CLIENTE:-Cliente123}
fi

umask 077
echo "==> Bases, usuarios MySQL y archivos .env (uno por servicio)"
for s in "${SERVICIOS_BD[@]}"; do
  mysql -e "CREATE DATABASE IF NOT EXISTS gas_volcan_$s CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"
  if [[ -f "$ENV_DIR/$s.env" ]]; then echo "    $s.env ya existe: se conserva"; continue; fi
  CLAVE=$(openssl rand -hex 16)
  mysql <<SQL
CREATE USER IF NOT EXISTS '${s}_app'@'localhost' IDENTIFIED BY '${CLAVE}';
ALTER USER '${s}_app'@'localhost' IDENTIFIED BY '${CLAVE}';
GRANT ALL PRIVILEGES ON gas_volcan_$s.* TO '${s}_app'@'localhost';
SQL
  cat > "$ENV_DIR/$s.env" <<ENV
SPRING_PROFILES_ACTIVE=prod
DB_URL=jdbc:mysql://localhost:3306/gas_volcan_$s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Santiago
DB_USER=${s}_app
DB_PASSWORD=${CLAVE}
JWT_SECRET=${JWT_SECRET}
JWT_ISSUER=gas-el-volcan-auth
ENV
  if [[ $s == auth ]]; then cat >> "$ENV_DIR/auth.env" <<ENV
SEED_ADMIN_PASSWORD=${SEED_ADMIN}
SEED_VENDEDOR_PASSWORD=${SEED_VENDEDOR}
SEED_CLIENTE_PASSWORD=${SEED_CLIENTE}
ENV
  fi
done
for s in catalogo pedidos; do
  grep -q '^CLAVE_INTERNA=' "$ENV_DIR/$s.env" || echo "CLAVE_INTERNA=${CLAVE_INTERNA}" >> "$ENV_DIR/$s.env"
done
# React y la API salen del mismo origen (Nginx), asi que CORS no interviene aunque cambie la IP.
printf 'SPRING_PROFILES_ACTIVE=prod\nFRONTEND_URL=http://%s\n' "${IP:-localhost}" > "$ENV_DIR/gateway.env"
chown root:root "$ENV_DIR"/*.env
chmod 600 "$ENV_DIR"/*.env
umask 022

# Servidor que viene de la EA3: el catalogo todavia esta dentro de la base de pedidos.
if [[ $(mysql -N -e "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='gas_volcan_pedidos' AND TABLE_NAME='productos'") == 1 ]]; then
  echo "==> Migrando los datos de la EA3 (respaldo en /root)"
  systemctl stop gas-volcan-auth gas-volcan-pedidos || true
  mysqldump gas_volcan_pedidos > "/root/gas_volcan_pedidos-ea3-$(date +%F-%H%M%S).sql"
  mysql < "$DIR/migrar-desde-ea3.sql"
fi

echo "==> Instalando servicios systemd"
for s in "${SERVICIOS[@]}"; do
  mkdir -p "/opt/gas-volcan/$s"
  install -m 644 "$DIR/systemd/gas-volcan-$s.service" /etc/systemd/system/
done
chown -R ubuntu:ubuntu /opt/gas-volcan
systemctl daemon-reload
for s in "${SERVICIOS[@]}"; do systemctl enable "gas-volcan-$s"; done

echo "==> Configurando Nginx"
mkdir -p /var/www/gas-volcan
install -m 644 "$DIR/nginx/gas-volcan.conf" /etc/nginx/sites-available/gas-volcan
ln -sfn /etc/nginx/sites-available/gas-volcan /etc/nginx/sites-enabled/gas-volcan
rm -f /etc/nginx/sites-enabled/default
nginx -t
systemctl reload nginx

echo
echo "Servidor preparado. Siguiente paso: publicar la aplicacion (deploy/publicar.ps1)."
ls -l "$ENV_DIR"
