import { NextResponse } from "next/server";
import { despiece } from "@/lib/despiece-db";

/*
 * El despiece de un vehículo: qué piezas del catálogo le corresponden,
 * agrupadas por sistema.
 *
 * Lo pide el buscador por placa, que es un componente de cliente. Antes hacía
 * el cruce en el navegador con el catálogo entero dentro del paquete; ahora lo
 * hace la base. Recibe marca, modelo y año en vez de la placa porque el
 * vehículo puede venir de tres sitios —el padrón, un proveedor o lo que el
 * visitante copió de SUNARP— y el cruce es el mismo para los tres.
 */
export async function GET(request: Request) {
  const sp = new URL(request.url).searchParams;
  const make = sp.get("marca")?.trim();
  const model = sp.get("modelo")?.trim();
  const year = Number(sp.get("anio"));

  if (!make || !model || !Number.isInteger(year)) {
    return NextResponse.json({ error: "Faltan marca, modelo o año." }, { status: 400 });
  }

  const zonas = await despiece({ make, model, year });
  return NextResponse.json(zonas, { headers: { "Cache-Control": "no-store" } });
}
