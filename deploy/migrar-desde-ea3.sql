-- Separa la base de la EA3 (gas_volcan_pedidos tenia catalogo + boletas) en dos bases.
-- Lo llama preparar-servidor.sh UNA vez, con los servicios detenidos. Necesita root de MySQL.
-- Las tablas originales no se borran: quedan como respaldo_ea3_*.

CREATE TABLE gas_volcan_catalogo.categorias LIKE gas_volcan_pedidos.categorias;
INSERT INTO gas_volcan_catalogo.categorias SELECT * FROM gas_volcan_pedidos.categorias;
CREATE TABLE gas_volcan_catalogo.productos LIKE gas_volcan_pedidos.productos;
INSERT INTO gas_volcan_catalogo.productos SELECT * FROM gas_volcan_pedidos.productos;

USE gas_volcan_pedidos;

-- Quitar la clave foranea detalle -> producto (Hibernate le pone un nombre generado).
SET @fk = (SELECT CONSTRAINT_NAME FROM information_schema.KEY_COLUMN_USAGE
           WHERE TABLE_SCHEMA = 'gas_volcan_pedidos' AND TABLE_NAME = 'detalles_boleta'
             AND COLUMN_NAME = 'producto_id' AND REFERENCED_TABLE_NAME = 'productos' LIMIT 1);
SET @sql = IF(@fk IS NULL, 'DO 0', CONCAT('ALTER TABLE detalles_boleta DROP FOREIGN KEY `', @fk, '`'));
PREPARE quitar FROM @sql; EXECUTE quitar; DEALLOCATE PREPARE quitar;
ALTER TABLE detalles_boleta DROP COLUMN producto_id;

-- Cada boleta antigua recibe su referencia de reserva, para que se pueda cancelar y devolver stock.
ALTER TABLE boletas ADD COLUMN referencia_reserva VARCHAR(36) NULL;
UPDATE boletas SET referencia_reserva = UUID();
ALTER TABLE boletas MODIFY referencia_reserva VARCHAR(36) NOT NULL,
  ADD CONSTRAINT uk_boleta_referencia UNIQUE (referencia_reserva);

CREATE TABLE gas_volcan_catalogo.reservas_stock (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  referencia VARCHAR(36) NOT NULL UNIQUE,
  estado ENUM('ACTIVA','LIBERADA') NOT NULL,
  fecha DATETIME(6) NOT NULL
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE TABLE gas_volcan_catalogo.reservas_stock_items (
  reserva_id BIGINT NOT NULL,
  codigo VARCHAR(20) NOT NULL,
  cantidad INT NOT NULL,
  CONSTRAINT fk_item_reserva FOREIGN KEY (reserva_id) REFERENCES gas_volcan_catalogo.reservas_stock (id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
INSERT INTO gas_volcan_catalogo.reservas_stock (referencia, estado, fecha)
  SELECT referencia_reserva, IF(estado = 'CANCELADA', 'LIBERADA', 'ACTIVA'), fecha FROM boletas;
INSERT INTO gas_volcan_catalogo.reservas_stock_items (reserva_id, codigo, cantidad)
  SELECT r.id, d.codigo_producto, d.cantidad
  FROM detalles_boleta d JOIN boletas b ON b.id = d.boleta_id
  JOIN gas_volcan_catalogo.reservas_stock r ON r.referencia = b.referencia_reserva COLLATE utf8mb4_unicode_ci;

RENAME TABLE productos TO respaldo_ea3_productos, categorias TO respaldo_ea3_categorias;
