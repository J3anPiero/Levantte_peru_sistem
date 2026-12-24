import { defineConfig, env } from "prisma/config";

/*
 * Desde Prisma 7 la URL de conexión ya no se declara en el esquema: las
 * migraciones la leen de aquí y el cliente la recibe por su adaptador
 * (src/lib/db.ts). Son dos caminos distintos a la misma base, y conviene
 * saberlo antes de buscar media hora por qué un cambio de .env no surte efecto
 * en uno de los dos.
 *
 * Prisma 7 tampoco lee .env por su cuenta —antes sí—, así que lo carga Node.
 * `loadEnvFile` no pisa variables que ya existan en el entorno, que es lo que
 * se quiere: en el servidor manda el entorno, no el archivo.
 */
process.loadEnvFile?.(".env");

export default defineConfig({
  schema: "prisma/schema.prisma",
  datasource: {
    url: env("DATABASE_URL"),
  },
  migrations: {
    seed: "node prisma/seed.mjs",
  },
});
