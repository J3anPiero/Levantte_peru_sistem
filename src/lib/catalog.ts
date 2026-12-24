import { getBrand } from "@/data/brands";
import { getCategory } from "@/data/categories";
import type { Product, VehicleFit } from "@/lib/types";

/*
 * Las funciones puras del catálogo: reciben un producto ya cargado y no
 * consultan nada.
 *
 * Importa que sigan siendo puras. Las usan las tarjetas de producto, que son
 * componentes de cliente, y hasta hace poco este archivo importaba el catálogo
 * entero para resolver búsquedas y conteos: eso metía los 197 productos en el
 * paquete que descarga cualquiera que abra la portada. Las consultas viven
 * ahora en catalogo-db.ts, del lado del servidor.
 *
 * Las marcas y las categorías sí se quedan: son la taxonomía del sitio —34 y
 * 35 filas que definen URL, iconos y textos—, cambian con un despliegue y no
 * desde el panel, y hacen falta de forma síncrona para pintar una tarjeta.
 */

export const PAGE_SIZE = 9;

export type SortKey = "popular" | "precio-asc" | "precio-desc" | "nuevos" | "valorados";

export interface VehicleQuery {
  make?: string;
  model?: string;
  year?: number;
}

export interface CatalogQuery {
  category?: string;
  brands?: string[];
  vehicle?: VehicleQuery;
  priceMin?: number;
  priceMax?: number;
  availability?: ("en-stock" | "bajo-pedido")[];
  type?: ("original" | "alternativo")[];
  position?: ("delantero" | "posterior")[];
  /** Slug del tipo de pieza en la nomenclatura. */
  partType?: string;
  q?: string;
  sort?: SortKey;
  page?: number;
}

export function productBrand(p: Product) {
  return getBrand(p.brandId)!;
}

export function productCategory(p: Product) {
  return getCategory(p.categoryId)!;
}

/** Breadcrumb trail of categories from root to the product's category. */
export function categoryPath(categoryId: string) {
  const path = [];
  let current = getCategory(categoryId);
  while (current) {
    path.unshift(current);
    current = current.parentId ? getCategory(current.parentId) : undefined;
  }
  return path;
}

export function fitsVehicle(p: Product, v?: VehicleQuery): boolean | undefined {
  if (!v?.make) return undefined;
  if (p.fits.length === 0) return undefined;
  return p.fits.some(
    (f) =>
      f.make.toLowerCase() === v.make!.toLowerCase() &&
      (!v.model || f.model.toLowerCase() === v.model.toLowerCase()) &&
      (!v.year || (v.year >= f.yearFrom && v.year <= f.yearTo)),
  );
}

export function describeFit(f: VehicleFit) {
  return `${f.make} ${f.model} ${f.yearFrom}–${f.yearTo}${f.engine ? ` · ${f.engine}` : ""}`;
}

export function stockState(p: Product): { label: string; tone: "ok" | "warn" | "muted" } {
  if (p.stock === 0) return { label: `Bajo pedido · ${p.leadTimeDays ?? 5} días`, tone: "muted" };
  if (p.stock <= 4) return { label: `Últimas ${p.stock} unidades`, tone: "warn" };
  return { label: "En stock", tone: "ok" };
}
