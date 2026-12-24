/*
 * Siembra la base con los datos que hoy viven en src/data.
 *
 * La fuente no son esos archivos directamente, sino el volcado que expone
 * /api/volcado-datos con el servidor de desarrollo levantado: así los productos
 * llegan ya pasados por `withRealPrice`, con el mismo precio y la misma marca
 * de "precio estimado" que ve la tienda. Leerlos de otro modo obligaría a
 * montar un compilador de TypeScript solo para esto.
 *
 *   npm run dev          (en otra terminal)
 *   npm run db:seed
 *
 * Es idempotente: borra y vuelve a escribir el catálogo entero. No toca
 * clientes ni pedidos reales, solo los de demostración que él mismo creó.
 */
import { PrismaClient } from "@prisma/client";
import { PrismaPg } from "@prisma/adapter-pg";

// Prisma 7 no lee .env por su cuenta ni toma la URL del esquema.
process.loadEnvFile(".env");

const prisma = new PrismaClient({
  adapter: new PrismaPg({ connectionString: process.env.DATABASE_URL }),
});
const ORIGEN = process.env.VOLCADO_URL ?? "http://localhost:3000/api/volcado-datos";

/** Los enum de Prisma no admiten tildes ni eñes; los datos sí. */
const FUEL = { "Gasolina": "gasolina", "Diésel": "diesel", "GLP": "glp", "Híbrido": "hibrido" };
const TRANS = { "Manual": "manual", "Automática": "automatica" };

async function traerDatos() {
  const res = await fetch(ORIGEN).catch(() => null);
  if (!res || !res.ok) {
    throw new Error(
      `No se pudo leer ${ORIGEN}. Levanta el servidor con "npm run dev" en otra terminal y vuelve a intentarlo.`,
    );
  }
  return res.json();
}

async function main() {
  const d = await traerDatos();
  console.log(
    `Volcado: ${d.products.length} productos · ${d.categories.length} categorías · ` +
      `${d.brands.length} marcas · ${d.partTypes.length} tipos · ${d.plates.length} placas`,
  );

  /*
   * Orden de borrado: lo que apunta a otros, primero. Las filas con
   * `onDelete: Cascade` caen solas, pero los pedidos no: se borran a mano
   * porque apuntan a productos y no deben desaparecer con ellos.
   */
  await prisma.$transaction([
    prisma.orderChange.deleteMany(),
    prisma.orderItem.deleteMany(),
    prisma.order.deleteMany(),
    prisma.priceChange.deleteMany(),
    prisma.stockMove.deleteMany(),
    prisma.spec.deleteMany(),
    prisma.fit.deleteMany(),
    prisma.product.deleteMany(),
    prisma.partTypeRef.deleteMany(),
    prisma.category.deleteMany(),
    prisma.brand.deleteMany(),
    prisma.plate.deleteMany(),
  ]);

  await prisma.brand.createMany({
    data: d.brands.map((b) => ({ id: b.id, slug: b.slug, name: b.name, origin: b.type })),
  });

  // Las categorías raíz van antes que las hijas: `parentId` apunta a esta
  // misma tabla y Postgres comprueba la clave foránea en el acto.
  const raices = d.categories.filter((c) => !c.parentId);
  const hijas = d.categories.filter((c) => c.parentId);
  for (const grupo of [raices, hijas]) {
    await prisma.category.createMany({
      data: grupo.map((c) => ({
        id: c.id,
        slug: c.slug,
        name: c.name,
        description: c.description,
        icon: c.icon,
        parentId: c.parentId ?? null,
      })),
    });
  }

  await prisma.partTypeRef.createMany({ data: d.partTypes });

  // Un producto puede declarar un partType que la nomenclatura no tiene; sin
  // este filtro, la clave foránea tumba la siembra entera por una fila.
  const tipos = new Set(d.partTypes.map((t) => t.slug));
  let sinTipo = 0;

  await prisma.product.createMany({
    data: d.products.map((p) => {
      const conocido = p.partType && tipos.has(p.partType);
      if (p.partType && !conocido) sinTipo++;
      return {
        id: p.id,
        sku: p.sku,
        slug: p.slug,
        name: p.name,
        shortName: p.shortName ?? null,
        description: p.description,
        oem: p.oem ?? null,
        ref: p.ref ?? null,
        kind: p.kind,
        origin: p.type,
        position: p.position ?? null,
        badges: p.badges ?? [],
        brandId: p.brandId,
        categoryId: p.categoryId,
        partTypeSlug: conocido ? p.partType : null,
        price: p.price,
        compareAtPrice: p.compareAtPrice ?? null,
        cost: p.cost ?? null,
        priceEstimated: p.priceEstimated ?? false,
        stock: p.stock,
        stockMin: p.stockMin ?? 0,
        leadTimeDays: p.leadTimeDays ?? null,
        warrantyMonths: p.warrantyMonths ?? 0,
        soldCount: p.soldCount ?? 0,
        ratingAvg: p.rating?.avg ?? null,
        ratingCount: p.rating?.count ?? null,
        createdAt: new Date(p.createdAt),
      };
    }),
  });

  await prisma.spec.createMany({
    data: d.products.flatMap((p) =>
      (p.specs ?? []).map((s, i) => ({ productId: p.id, label: s.label, value: s.value, orden: i })),
    ),
  });

  await prisma.fit.createMany({
    data: d.products.flatMap((p) =>
      (p.fits ?? []).map((f) => ({
        productId: p.id,
        make: f.make,
        model: f.model,
        yearFrom: f.yearFrom,
        yearTo: f.yearTo,
        engine: f.engine ?? null,
      })),
    ),
  });

  await prisma.plate.createMany({
    data: d.plates.map((v) => ({
      plate: v.plate,
      // Ya viene cifrado del volcado; aquí no se descifra ni se mira.
      vinCifrado: v.vinCifrado,
      make: v.make,
      model: v.model,
      year: v.year,
      bodyType: v.bodyType,
      color: v.color,
      engine: v.engine ?? null,
      fuel: FUEL[v.fuel] ?? null,
      transmission: TRANS[v.transmission] ?? null,
      source: "padron",
    })),
  });

  // Los pedidos de demostración conservan su número y su fecha: el panel los
  // muestra ordenados por fecha y con números correlativos, y sembrarlos todos
  // con la fecha de hoy dejaría el dashboard sin historia que enseñar.
  const porSku = new Map(d.products.map((p) => [p.sku, p.id]));
  for (const o of d.orders) {
    await prisma.order.create({
      data: {
        number: o.number,
        customerName: o.customer,
        invoiceType: o.invoiceType,
        paymentMethod: o.paymentMethod,
        status: o.status,
        subtotal: o.subtotal,
        discount: o.discount ?? 0,
        shipping: o.shipping ?? 0,
        total: o.total,
        createdAt: new Date(o.date),
        items: {
          create: o.items.map((i) => ({
            productId: porSku.get(i.sku) ?? null,
            sku: i.sku,
            name: i.name,
            qty: i.qty,
            unitPrice: i.unitPrice,
          })),
        },
      },
    });
  }

  const cuenta = await prisma.$transaction([
    prisma.brand.count(),
    prisma.category.count(),
    prisma.partTypeRef.count(),
    prisma.product.count(),
    prisma.spec.count(),
    prisma.fit.count(),
    prisma.plate.count(),
    prisma.order.count(),
    prisma.orderItem.count(),
    prisma.product.count({ where: { priceEstimated: true } }),
  ]);

  const [marcas, cats, tiposN, prods, specs, fits, placas, pedidos, lineas, estimados] = cuenta;
  console.log(
    [
      "",
      `  marcas ................ ${marcas}`,
      `  categorías ............ ${cats}`,
      `  tipos de pieza ........ ${tiposN}`,
      `  productos ............. ${prods}  (${estimados} con precio de muestra)`,
      `  especificaciones ...... ${specs}`,
      `  compatibilidades ...... ${fits}`,
      `  placas ................ ${placas}`,
      `  pedidos ............... ${pedidos}  (${lineas} líneas)`,
      "",
    ].join("\n"),
  );
  if (sinTipo) console.log(`  ${sinTipo} productos traían un tipo de pieza fuera de la nomenclatura; quedaron sin tipo.\n`);
}

main()
  .catch((e) => {
    console.error("\nLa siembra falló:", e.message, "\n");
    process.exitCode = 1;
  })
  .finally(() => prisma.$disconnect());
