"use server";

import { revalidatePath } from "next/cache";
import { prisma } from "@/lib/db";
import { cambiarEstadoPedido } from "@/lib/pedidos-db";
import type { OrderStatus } from "@/lib/types";

/*
 * Lo que el panel escribe en la base.
 *
 * Son acciones de servidor: el navegador no habla con Postgres, envía la
 * intención y el servidor decide. Importa porque aquí no hay autenticación
 * todavía —al panel se entra por la URL— y todo lo que estas funciones acepten
 * lo puede pedir cualquiera que la conozca. Por eso cada una valida lo suyo en
 * vez de confiar en que el formulario mandó algo sensato.
 *
 * PENDIENTE ANTES DE PUBLICAR: estas cuatro funciones necesitan comprobar que
 * quien llama es un usuario del panel. Hoy no hay a quién preguntárselo.
 */

const ESTADOS: OrderStatus[] = ["pagado", "por_validar", "preparando", "en_camino", "entregado", "cancelado"];

export async function avanzarPedido(numero: string, nuevo: string) {
  if (!ESTADOS.includes(nuevo as OrderStatus)) {
    return { ok: false as const, error: `Estado desconocido: ${nuevo}.` };
  }
  try {
    await cambiarEstadoPedido(numero, nuevo as OrderStatus);
    revalidatePath("/admin");
    revalidatePath("/admin/pedidos");
    return { ok: true as const };
  } catch (e) {
    return { ok: false as const, error: e instanceof Error ? e.message : "No se pudo cambiar el estado." };
  }
}

/**
 * Suma o resta unidades de stock y deja el movimiento registrado.
 *
 * Las dos escrituras van juntas en una transacción, y el stock se actualiza
 * con `increment` en vez de leer-y-escribir: si dos personas reponen la misma
 * pieza a la vez, leer primero haría que una de las dos sumas se perdiera sin
 * que nadie se entere.
 */
export async function ajustarStock(productId: string, delta: number, motivo: string) {
  if (!Number.isInteger(delta) || delta === 0) {
    return { ok: false as const, error: "El ajuste tiene que ser un número entero distinto de cero." };
  }
  if (!motivo.trim()) {
    return { ok: false as const, error: "Hace falta un motivo: un stock que cambia sin explicación no se puede auditar." };
  }

  try {
    const resultado = await prisma.$transaction(async (tx) => {
      const actual = await tx.product.findUnique({ where: { id: productId }, select: { stock: true } });
      if (!actual) throw new Error("Ese producto no existe.");
      if (actual.stock + delta < 0) {
        throw new Error(`No se puede dejar el stock en ${actual.stock + delta}: hay ${actual.stock} unidades.`);
      }
      await tx.stockMove.create({ data: { productId, delta, reason: motivo.trim() } });
      return tx.product.update({
        where: { id: productId },
        data: { stock: { increment: delta } },
        select: { stock: true },
      });
    });

    revalidatePath("/admin");
    revalidatePath("/admin/productos");
    return { ok: true as const, stock: resultado.stock };
  } catch (e) {
    return { ok: false as const, error: e instanceof Error ? e.message : "No se pudo ajustar el stock." };
  }
}

/**
 * Fija el precio de venta de un producto y lo marca como precio confirmado.
 *
 * `priceEstimated` pasa a false: es lo que distingue un precio del negocio de
 * los marcadores con los que se generó el catálogo, y lo que el panel cuenta
 * para saber cuánto falta por cargar antes de publicar.
 */
export async function fijarPrecio(productId: string, precio: number) {
  if (!Number.isFinite(precio) || precio <= 0) {
    return { ok: false as const, error: "El precio tiene que ser mayor que cero." };
  }

  try {
    await prisma.$transaction(async (tx) => {
      const actual = await tx.product.findUnique({ where: { id: productId }, select: { price: true } });
      if (!actual) throw new Error("Ese producto no existe.");
      await tx.priceChange.create({
        data: { productId, fromPrice: actual.price, toPrice: precio },
      });
      await tx.product.update({
        where: { id: productId },
        data: { price: precio, priceEstimated: false },
      });
    });

    revalidatePath("/admin/productos");
    return { ok: true as const };
  } catch (e) {
    return { ok: false as const, error: e instanceof Error ? e.message : "No se pudo guardar el precio." };
  }
}
