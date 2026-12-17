#!/bin/bash
# Lo ejecuta la imagen de MySQL la primera vez (volumen vacio): una base y un usuario por microservicio.
set -e
for s in auth catalogo pedidos contacto; do
  mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE DATABASE IF NOT EXISTS gas_volcan_$s CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS '${s}_app'@'%' IDENTIFIED BY '$APP_DB_PASSWORD';
GRANT ALL PRIVILEGES ON gas_volcan_$s.* TO '${s}_app'@'%';
SQL
done
