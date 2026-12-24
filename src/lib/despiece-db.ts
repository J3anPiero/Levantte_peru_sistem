import "server-only";
import { categoryTree } from "@/data/categories";
import { prisma } from "./db";
import { fitsVehicle } from "./catalog";
import { productosPorId } from "./catalogo-db";
import { zones, type ZonePart, type ZoneResult } from "./teardown";
import type { VehicleRecord } from "./plate";

/**
 * Cruza el vehículo con el catálogo y devuelve, por zona, las piezas que le
 * corresponden. Una pieza sin compatibilidades declaradas se considera
 * universal en lugar de descartarla, porque aplica a cualquier vehículo.
 *
 * Antes recorría el catálogo en memoria dentro del navegador. Ahora pide a la
 * base solo los productos de las categorías que alguna zona cubre —una
 * consulta en vez de los 197 productos viajando al cliente— y hace el cruce
 * aquí, con las mismas reglas de antes.
 */
export async function despiece(
  vehicle: Pick<VehicleRecord, "make" | "model" | "year">,
): Promise<ZoneResult[]> {
  const query = { make: vehicle.make, model: vehicle.model, year: vehicle.year };

  // Las categorías de todas las zonas, con sus descendientes, en una sola lista.
  const todas = [...new Set(zones.flatMap((z) => z.categories.flatMap((c) => categoryTree(c))))];

  const filas = await prisma.product.findMany({
    where: { categoryId: { in: todas } },
    select: { id: true },
    orderBy: { soldCount: "desc" },
  });
  const candidatos = await productosPorId(filas.map((f) => f.id));

  return zones.map((zone) => {
    const ids = new Set(zone.categories.flatMap((c) => categoryTree(c)));
    const parts = candidatos
      .filter((p) => ids.has(p.categoryId))
      .map((product) => ({ product, fit: fitsVehicle(product, query) }))
      .filter((entry) => entry.fit !== false)
      .map<ZonePart>(({ product, fit }) => ({ product, match: fit === true ? "exacta" : "universal" }))
      // Primero las compatibilidades exactas, y dentro de ellas lo que hay en stock.
      .sort((a, b) => {
        if (a.match !== b.match) return a.match === "exacta" ? -1 : 1;
        if ((a.product.stock > 0) !== (b.product.stock > 0)) return a.product.stock > 0 ? -1 : 1;
        return b.product.soldCount - a.product.soldCount;
      });

    return { ...zone, parts, available: parts.filter((p) => p.product.stock > 0).length };
  });
}
