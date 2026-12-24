import { PrismaClient } from "@prisma/client";
import { PrismaPg } from "@prisma/adapter-pg";

/*
 * La conexión a Postgres.
 *
 * Desde Prisma 7 el cliente no lee la URL del esquema: recibe un adaptador ya
 * configurado. El de `pg` mantiene un pool de conexiones, y ese pool es el
 * motivo de la variable global de abajo.
 *
 * En desarrollo, Next.js recarga los módulos en cada cambio de archivo. Sin
 * guardar el cliente en `globalThis`, cada recarga abriría un pool nuevo y
 * dejaría el anterior colgando: en media tarde de trabajo se agotan las cien
 * conexiones que Postgres permite por defecto y la tienda deja de responder
 * con un error que no apunta a nada. En producción no hay recargas, así que
 * ahí sobra, y por eso se guarda solo fuera de producción.
 */

const crear = () =>
  new PrismaClient({
    adapter: new PrismaPg({ connectionString: process.env.DATABASE_URL }),
    // Las consultas lentas se ven en la terminal durante el desarrollo; en
    // producción solo interesan los errores.
    log: process.env.NODE_ENV === "development" ? ["warn", "error"] : ["error"],
  });

const global_ = globalThis as unknown as { prisma?: ReturnType<typeof crear> };

export const prisma = global_.prisma ?? crear();

if (process.env.NODE_ENV !== "production") global_.prisma = prisma;

/*
 * Prisma devuelve los Decimal como objetos, no como números, para no perder
 * precisión. El resto de la aplicación —formateo de precios, totales del
 * carrito, gráficos del panel— trabaja con `number` desde el primer día, así
 * que la conversión se hace aquí y en un solo sitio.
 *
 * Es seguro para lo que vende GAUDI: un `number` representa exactamente los
 * enteros hasta 2^53, y con dos decimales eso da margen hasta los noventa mil
 * millones de soles. Si algún día se facturan importes mayores, el problema
 * será otro.
 */
export function aNumero(valor: { toString(): string } | null | undefined): number | undefined {
  if (valor === null || valor === undefined) return undefined;
  return Number(valor.toString());
}

/** La variante que exige un número: para campos que la base declara no nulos. */
export function aNumeroSeguro(valor: { toString(): string }): number {
  return Number(valor.toString());
}
