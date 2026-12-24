import { NextResponse } from "next/server";
import { products } from "@/data/products";
import { categories } from "@/data/categories";
import { brands } from "@/data/brands";
import { partTypes } from "@/data/part-types";
import { orders as demoOrders } from "@/data/orders";
import { vehicleRegistry } from "@/data/plates-vin";
import { cifrar } from "@/lib/cifrado";

/*
 * Volcado de los datos del repositorio para sembrar Postgres.
 *
 * Existe porque los datos viven en TypeScript con alias de ruta y pasan por
 * `withRealPrice` antes de salir: leerlos desde un script suelto obligaría a
 * montar un compilador solo para esto. El servidor de desarrollo ya sabe
 * resolverlos, así que se le pregunta a él.
 *
 * SOLO EN DESARROLLO. En producción devuelve 404: es el catálogo entero,
 * costos de reposición incluidos, y eso no se publica.
 */
export async function GET() {
  if (process.env.NODE_ENV !== "development") {
    return new NextResponse("No disponible", { status: 404 });
  }

  /*
   * Las placas salen con el VIN ya cifrado, no en claro.
   *
   * El cifrado se hace aquí y no en la siembra porque la siembra es un script
   * de Node suelto —`node prisma/seed.mjs`— que no sabe resolver los módulos
   * de TypeScript del proyecto. Poniéndolo en este extremo hay una sola
   * implementación del cifrado, la de src/lib/cifrado.ts, y el seeder se
   * limita a guardar lo que recibe sin poder equivocarse.
   *
   * Efecto lateral buscado: el VIN en claro tampoco viaja por este volcado,
   * que es una respuesta HTTP como cualquier otra.
   */
  const plates = Object.values(vehicleRegistry).map(({ vin, ...resto }) => ({
    ...resto,
    vinCifrado: cifrar(vin),
  }));

  return NextResponse.json({
    categories,
    brands,
    partTypes,
    products,
    orders: demoOrders,
    plates,
  });
}
