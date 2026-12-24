import { NextResponse } from "next/server";
import { productosPorId } from "@/lib/catalogo-db";

/*
 * Productos por id, para el navegador.
 *
 * El carrito y los favoritos viven en localStorage y guardan solo
 * identificadores; necesitan el nombre, el precio y el stock para pintar sus
 * líneas, y ya no pueden sacarlos del paquete porque el catálogo está en la
 * base. Antes el navegador se descargaba los 197 productos enteros aunque el
 * carrito tuviera dos: ahora pide los dos.
 *
 * Es información pública —la misma de cualquier ficha—, así que no hay nada
 * que autorizar aquí. Lo que sí hay es un tope: sin él, una petición con diez
 * mil identificadores convierte esta ruta en una forma cómoda de volcar el
 * catálogo entero de una vez.
 */

const MAX_IDS = 100;

export async function GET(request: Request) {
  const ids = (new URL(request.url).searchParams.get("ids") ?? "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean)
    .slice(0, MAX_IDS);

  if (!ids.length) return NextResponse.json([]);

  const productos = await productosPorId(ids);

  // `no-store`: el precio y el stock de estas líneas son justo lo que no puede
  // quedarse viejo en una caché intermedia.
  return NextResponse.json(productos, { headers: { "Cache-Control": "no-store" } });
}
