-- El VIN deja de guardarse en claro.
--
-- Las ocho filas que hay no se pueden cifrar desde SQL: la clave vive en la
-- aplicacion (VIN_ENCRYPTION_KEY, ver src/lib/cifrado.ts) y Postgres no la
-- conoce. Tampoco tiene sentido conservarlas a medias con un VIN vacio.
--
-- `placas` es una tabla desechable: el padron de demostracion mas una cache de
-- lo que respondio el proveedor de consulta vehicular. Ninguna otra tabla la
-- referencia y nada depende de una fila concreta. Se vacia y se vuelve a
-- llenar: en desarrollo con `npm run db:seed`, y en produccion con la primera
-- consulta de cada placa, que la escribe ya cifrada.
--
-- Si algun dia esta tabla guarda algo que no se pueda volver a pedir, esta
-- migracion deja de servir de modelo: habria que anadir la columna como
-- NULL, rellenarla desde la aplicacion y recien entonces exigirla.
DELETE FROM "placas";

ALTER TABLE "placas" DROP COLUMN "vin";
ALTER TABLE "placas" ADD COLUMN "vin_cifrado" TEXT NOT NULL;
