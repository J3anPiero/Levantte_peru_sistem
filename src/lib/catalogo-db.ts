import "server-only";
import type { Prisma } from "@prisma/client";
import { prisma, aNumero, aNumeroSeguro } from "./db";
import { brands } from "@/data/brands";
import { categories, categoryTree, getCategory } from "@/data/categories";
import type { Product } from "./types";
import { PAGE_SIZE, type CatalogQuery, type SortKey } from "./catalog";

/*
 * El catálogo, contra Postgres.
 *
 * Qué vive dónde, que es la decisión que más conviene entender de este archivo:
 *
 *   La TAXONOMÍA —categorías y marcas— sigue en src/data. No es dato de
 *   operación: define las URL del sitio, los iconos y los textos de cada
 *   sección, y cambiarla es un cambio de producto que pasa por revisión, no
 *   algo que se teclee un martes en el panel. La siembra la copia a la base
 *   igualmente, para que las claves foráneas y los conteos funcionen en SQL.
 *
 *   Los PRODUCTOS, el STOCK, los PRECIOS y los PEDIDOS viven en la base y solo
 *   ahí. Son lo que cambia todos los días y lo que el panel escribe.
 *
 * Las funciones puras —`fitsVehicle`, `stockState`, `describeFit`,
 * `productBrand`— se quedan en catalog.ts: reciben un producto ya cargado, no
 * consultan nada y las usan componentes de cliente, que no pueden ser async.
 */

/** Lo que hay que traer para armar un `Product` completo. */
const conTodo = {
  specs: { orderBy: { orden: "asc" } },
  fits: true,
} satisfies Prisma.ProductInclude;

type FilaProducto = Prisma.ProductGetPayload<{ include: typeof conTodo }>;

/**
 * Traduce una fila al `Product` que ya usa toda la interfaz.
 *
 * Mantener el mismo tipo es deliberado: así la base entra por debajo sin que
 * una sola tarjeta de producto, una ficha o un carrito tengan que cambiar.
 */
function aProducto(f: FilaProducto): Product {
  return {
    id: f.id,
    sku: f.sku,
    slug: f.slug,
    name: f.name,
    shortName: f.shortName ?? undefined,
    description: f.description,
    oem: f.oem ?? undefined,
    ref: f.ref ?? undefined,
    partType: f.partTypeSlug ?? undefined,
    brandId: f.brandId,
    categoryId: f.categoryId,
    kind: f.kind,
    type: f.origin,
    position: f.position ?? undefined,
    badges: f.badges,
    price: aNumeroSeguro(f.price),
    compareAtPrice: aNumero(f.compareAtPrice),
    cost: aNumero(f.cost),
    priceEstimated: f.priceEstimated,
    stock: f.stock,
    stockMin: f.stockMin,
    leadTimeDays: f.leadTimeDays ?? undefined,
    warrantyMonths: f.warrantyMonths,
    soldCount: f.soldCount,
    rating: f.ratingAvg !== null ? { avg: f.ratingAvg, count: f.ratingCount ?? 0 } : undefined,
    specs: f.specs.map((s) => ({ label: s.label, value: s.value })),
    fits: f.fits.map((v) => ({
      make: v.make,
      model: v.model,
      yearFrom: v.yearFrom,
      yearTo: v.yearTo,
      engine: v.engine ?? undefined,
    })),
    createdAt: f.createdAt.toISOString(),
  };
}

/* ------------------------------------------------------------- consultas -- */

export async function obtenerProducto(slugOrId: string) {
  const fila = await prisma.product.findFirst({
    where: { OR: [{ slug: slugOrId }, { id: slugOrId }] },
    include: conTodo,
  });
  return fila ? aProducto(fila) : undefined;
}

/** Varios productos por id, en el orden pedido. Para el carrito y favoritos. */
export async function productosPorId(ids: string[]) {
  if (!ids.length) return [];
  const filas = await prisma.product.findMany({ where: { id: { in: ids } }, include: conTodo });
  const porId = new Map(filas.map((f) => [f.id, aProducto(f)]));
  return ids.map((id) => porId.get(id)).filter((p): p is Product => Boolean(p));
}

/*
 * El buscador por texto.
 *
 * Cada palabra tiene que aparecer en alguno de los campos —no todas en el
 * mismo—, que es como buscaba la versión en memoria: "pastilla hilux" encuentra
 * una pastilla cuya compatibilidad dice Hilux aunque el nombre no lo mencione.
 * De ahí el AND de palabras con un OR de campos dentro.
 *
 * Es `contains`, no búsqueda de texto completo: con 197 productos sobra, y el
 * índice de texto completo de Postgres en español merece su propia decisión
 * cuando el catálogo crezca.
 */
function filtroTexto(q: string): Prisma.ProductWhereInput[] {
  return q
    .trim()
    .toLowerCase()
    .split(/\s+/)
    .filter(Boolean)
    .map((palabra) => {
      const como = { contains: palabra, mode: "insensitive" as const };
      return {
        OR: [
          { name: como },
          { sku: como },
          { oem: como },
          { ref: como },
          { brand: { name: como } },
          { category: { name: como } },
          { fits: { some: { OR: [{ make: como }, { model: como }, { engine: como }] } } },
        ],
      };
    });
}

function construirFiltro(query: CatalogQuery): Prisma.ProductWhereInput {
  const and: Prisma.ProductWhereInput[] = [];

  if (query.category) {
    const cat = getCategory(query.category);
    if (cat) and.push({ categoryId: { in: categoryTree(cat.id) } });
  }
  if (query.brands?.length) and.push({ brandId: { in: query.brands } });

  if (query.vehicle?.make) {
    const { make, model, year } = query.vehicle;
    // Una pieza sin compatibilidades declaradas es universal y no se descarta.
    and.push({
      OR: [
        { fits: { none: {} } },
        {
          fits: {
            some: {
              make: { equals: make, mode: "insensitive" },
              ...(model ? { model: { equals: model, mode: "insensitive" } } : {}),
              ...(year ? { yearFrom: { lte: year }, yearTo: { gte: year } } : {}),
            },
          },
        },
      ],
    });
  }

  if (query.priceMin != null) and.push({ price: { gte: query.priceMin } });
  if (query.priceMax != null) and.push({ price: { lte: query.priceMax } });

  if (query.availability?.length) {
    const conStock = query.availability.includes("en-stock");
    const bajoPedido = query.availability.includes("bajo-pedido");
    if (conStock && !bajoPedido) and.push({ stock: { gt: 0 } });
    if (bajoPedido && !conStock) and.push({ stock: 0 });
  }

  if (query.type?.length) and.push({ origin: { in: query.type } });
  if (query.position?.length) and.push({ position: { in: query.position } });
  if (query.partType) and.push({ partTypeSlug: query.partType });
  if (query.q) and.push(...filtroTexto(query.q));

  return and.length ? { AND: and } : {};
}

function orden(sort?: SortKey): Prisma.ProductOrderByWithRelationInput[] {
  switch (sort) {
    case "precio-asc":
      return [{ price: "asc" }];
    case "precio-desc":
      return [{ price: "desc" }];
    case "nuevos":
      return [{ createdAt: "desc" }];
    case "valorados":
      // `nulls: "last"` importa: sin él, los productos sin valoración
      // encabezarían la lista de "mejor valorados" en Postgres.
      return [{ ratingAvg: { sort: "desc", nulls: "last" } }];
    default:
      return [{ soldCount: "desc" }];
  }
}

export async function buscarProductos(query: CatalogQuery) {
  const where = construirFiltro(query);
  const page = Math.max(1, query.page ?? 1);

  const [total, filas] = await prisma.$transaction([
    prisma.product.count({ where }),
    prisma.product.findMany({
      where,
      include: conTodo,
      orderBy: [...orden(query.sort), { id: "asc" }],
      skip: (page - 1) * PAGE_SIZE,
      take: PAGE_SIZE,
    }),
  ]);

  const pages = Math.max(1, Math.ceil(total / PAGE_SIZE));
  return { items: filas.map(aProducto), total, page: Math.min(page, pages), pages };
}

/**
 * Conteos de la barra lateral, sobre el ámbito de la categoría abierta.
 *
 * Son once consultas, pero van en una sola transacción y sobre índices: sale
 * más barato que traer los 197 productos a memoria para contarlos, y sobre
 * todo sigue saliendo barato cuando sean veinte mil.
 */
export async function facetas(categorySlug?: string) {
  const cat = categorySlug ? getCategory(categorySlug) : undefined;
  const ambito: Prisma.ProductWhereInput = cat ? { categoryId: { in: categoryTree(cat.id) } } : {};
  const contar = (extra: Prisma.ProductWhereInput) => prisma.product.count({ where: { AND: [ambito, extra] } });

  /*
   * Van en paralelo, no en una transacción: dentro de `$transaction` el cliente
   * pierde el tipo concreto de `groupBy` y `_count` queda sin forma. Para unos
   * conteos de barra lateral la lectura puntual no necesita una instantánea
   * común; lo peor que puede pasar es que un contador quede desfasado en uno
   * si alguien publica un producto en ese mismo instante.
   */
  const [porMarca, porCategoria, inStock, backorder, original, alternativo, delantero, posterior, precios] =
    await Promise.all([
      prisma.product.groupBy({ by: ["brandId"], where: ambito, _count: { id: true }, orderBy: { brandId: "asc" } }),
      prisma.product.groupBy({ by: ["categoryId"], where: ambito, _count: { id: true }, orderBy: { categoryId: "asc" } }),
      contar({ stock: { gt: 0 } }),
      contar({ stock: 0 }),
      contar({ origin: "original" }),
      contar({ origin: "alternativo" }),
      contar({ position: "delantero" }),
      contar({ position: "posterior" }),
      prisma.product.aggregate({ where: ambito, _min: { price: true }, _max: { price: true } }),
    ]);

  const marcaCuenta = new Map(porMarca.map((f) => [f.brandId, f._count.id]));
  const catCuenta = new Map(porCategoria.map((f) => [f.categoryId, f._count.id]));

  return {
    brands: brands
      .map((b) => ({ ...b, count: marcaCuenta.get(b.id) ?? 0 }))
      .filter((b) => b.count > 0),
    // Una categoría cuenta lo suyo y lo de sus hijas: "Frenos" debe sumar las
    // pastillas y los discos, no quedarse en cero por no tener producto propio.
    categories: categories.map((c) => ({
      ...c,
      count: categoryTree(c.id).reduce((n, id) => n + (catCuenta.get(id) ?? 0), 0),
    })),
    inStock,
    backorder,
    original,
    alternativo,
    delantero,
    posterior,
    priceMin: aNumero(precios._min.price) ?? 0,
    priceMax: aNumero(precios._max.price) ?? 0,
  };
}

export async function destacados(n = 4) {
  const filas = await prisma.product.findMany({
    where: { badges: { has: "destacado" } },
    include: conTodo,
    orderBy: { soldCount: "desc" },
    take: n,
  });
  return filas.map(aProducto);
}

export async function masVendidos(n = 4) {
  const filas = await prisma.product.findMany({
    include: conTodo,
    orderBy: { soldCount: "desc" },
    take: n,
  });
  return filas.map(aProducto);
}

/**
 * Productos relacionados: primero los de categorías hermanas —un disco junto a
 * unas pastillas—, luego los de la misma categoría, y se completa con lo más
 * vendido si falta. Enseñar otra pastilla casi idéntica no ayuda a nadie.
 */
export async function relacionados(p: Product, n = 4) {
  const cat = getCategory(p.categoryId);
  const hermanas = cat?.parentId ? categoryTree(cat.parentId).filter((id) => id !== p.categoryId) : [];

  const filas = await prisma.product.findMany({
    where: { id: { not: p.id }, categoryId: { in: hermanas.length ? hermanas : [p.categoryId] } },
    include: conTodo,
    orderBy: { soldCount: "desc" },
    take: n,
  });

  if (filas.length >= n) return filas.map(aProducto);

  const faltan = n - filas.length;
  const relleno = await prisma.product.findMany({
    where: { id: { notIn: [p.id, ...filas.map((f) => f.id)] } },
    include: conTodo,
    orderBy: { soldCount: "desc" },
    take: faltan,
  });
  return [...filas, ...relleno].map(aProducto);
}

/* ----------------------------------------------------------------- panel -- */

/** Cuántos productos tiene cada marca. Para la página de marcas. */
export async function conteoPorMarca() {
  const filas = await prisma.product.groupBy({
    by: ["brandId"],
    _count: { id: true },
    orderBy: { brandId: "asc" },
  });
  return new Map(filas.map((f) => [f.brandId, f._count.id]));
}

/**
 * Productos por debajo de su stock mínimo, los más urgentes primero.
 *
 * El orden es por la razón stock/mínimo, no por el stock a secas: un producto
 * con 2 unidades y mínimo 20 está peor que uno con 0 y mínimo 1, y es el que
 * hay que reponer antes.
 */
export async function stockCritico(limite = 50) {
  const filas = await prisma.$queryRaw<{ id: string }[]>`
    SELECT id FROM productos
    WHERE "stockMin" > 0 AND stock < "stockMin"
    ORDER BY stock::float / "stockMin" ASC, stock ASC
    LIMIT ${limite}
  `;
  return productosPorId(filas.map((f) => f.id));
}

/** El catálogo entero para la tabla del panel. */
export async function todosLosProductos() {
  const filas = await prisma.product.findMany({ include: conTodo, orderBy: { name: "asc" } });
  return filas.map(aProducto);
}

export async function resumenCatalogo() {
  const [total, sinPrecio, sinStock] = await Promise.all([
    prisma.product.count(),
    prisma.product.count({ where: { priceEstimated: true } }),
    prisma.product.count({ where: { stock: 0 } }),
  ]);
  return { total, sinPrecio, sinStock };
}
