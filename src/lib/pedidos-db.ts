import "server-only";
import { prisma, aNumeroSeguro } from "./db";
import type { Order, OrderStatus } from "./types";

/*
 * Los pedidos, contra Postgres.
 *
 * `dailySales` y `salesByCategory` siguen viniendo de src/data/orders.ts, y
 * eso es deliberado mientras no haya ventas reales: son catorce días de cifras
 * inventadas para que el dashboard enseñe una forma. En cuanto entren pedidos
 * de verdad, `ventasPorDia` de aquí abajo los reemplaza —ya calcula lo mismo
 * desde la base— y esas constantes se borran.
 */

/** El mismo `Order` que ya usa el panel, para no tocar las pantallas. */
function aPedido(p: {
  number: string;
  createdAt: Date;
  customerName: string;
  invoiceType: "boleta" | "factura";
  paymentMethod: string;
  status: OrderStatus;
  subtotal: unknown;
  discount: unknown;
  shipping: unknown;
  total: unknown;
  items: { productId: string | null; sku: string; name: string; qty: number; unitPrice: unknown }[];
}): Order {
  return {
    number: p.number,
    date: p.createdAt.toISOString(),
    customer: p.customerName,
    invoiceType: p.invoiceType,
    paymentMethod: p.paymentMethod,
    status: p.status,
    subtotal: aNumeroSeguro(p.subtotal as { toString(): string }),
    discount: aNumeroSeguro(p.discount as { toString(): string }),
    shipping: aNumeroSeguro(p.shipping as { toString(): string }),
    total: aNumeroSeguro(p.total as { toString(): string }),
    items: p.items.map((i) => ({
      productId: i.productId ?? "",
      sku: i.sku,
      name: i.name,
      qty: i.qty,
      unitPrice: aNumeroSeguro(i.unitPrice as { toString(): string }),
    })),
  };
}

export async function listarPedidos(limite = 100): Promise<Order[]> {
  const filas = await prisma.order.findMany({
    include: { items: true },
    orderBy: { createdAt: "desc" },
    take: limite,
  });
  return filas.map(aPedido);
}

export async function obtenerPedido(numero: string) {
  const fila = await prisma.order.findUnique({ where: { number: numero }, include: { items: true } });
  return fila ? aPedido(fila) : undefined;
}

/**
 * Cuántos pedidos hay en cada estado. Una consulta en vez de traerlos todos
 * para contarlos, que es lo que hacía el panel cuando eran seis.
 */
export async function conteoPorEstado() {
  const filas = await prisma.order.groupBy({
    by: ["status"],
    _count: { id: true },
    orderBy: { status: "asc" },
  });
  const mapa = new Map<OrderStatus, number>(filas.map((f) => [f.status, f._count.id]));
  const total = filas.reduce((s, f) => s + f._count.id, 0);
  const de = (...estados: OrderStatus[]) => estados.reduce((s, e) => s + (mapa.get(e) ?? 0), 0);
  return {
    total,
    porEstado: mapa,
    pendientes: total - de("entregado", "cancelado"),
    porPreparar: de("pagado", "preparando"),
    enCamino: de("en_camino"),
    porValidar: de("por_validar"),
  };
}

/** Ventas agrupadas por día, para el gráfico del dashboard. */
export async function ventasPorDia(dias = 14) {
  const desde = new Date();
  desde.setDate(desde.getDate() - dias);
  const filas = await prisma.order.findMany({
    where: { createdAt: { gte: desde }, status: { not: "cancelado" } },
    select: { createdAt: true, total: true },
  });

  const porDia = new Map<string, { total: number; orders: number }>();
  for (const f of filas) {
    const clave = f.createdAt.toISOString().slice(0, 10);
    const actual = porDia.get(clave) ?? { total: 0, orders: 0 };
    porDia.set(clave, { total: actual.total + aNumeroSeguro(f.total), orders: actual.orders + 1 });
  }
  return [...porDia.entries()].sort(([a], [b]) => a.localeCompare(b)).map(([dia, v]) => ({ dia, ...v }));
}

/* ----------------------------------------------------------- escrituras -- */

/**
 * Cambia el estado de un pedido y deja constancia de quién y cuándo.
 *
 * Las dos escrituras van en una transacción: un pedido que cambia de estado
 * sin su línea de historial deja la pregunta "¿quién canceló esto?" sin
 * respuesta, y es justo la pregunta que alguien acaba haciendo.
 */
export async function cambiarEstadoPedido(numero: string, nuevo: OrderStatus, nota?: string, actor = "panel") {
  return prisma.$transaction(async (tx) => {
    const pedido = await tx.order.findUnique({ where: { number: numero }, select: { id: true, status: true } });
    if (!pedido) throw new Error(`No existe el pedido ${numero}.`);
    if (pedido.status === nuevo) return pedido;

    await tx.orderChange.create({
      data: { orderId: pedido.id, from: pedido.status, to: nuevo, note: nota, actor },
    });
    return tx.order.update({ where: { id: pedido.id }, data: { status: nuevo } });
  });
}
