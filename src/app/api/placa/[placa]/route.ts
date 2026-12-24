import { NextResponse } from "next/server";
import { isValidPlate, normalizePlate, type PlateLookupPublic } from "@/lib/plate";
import { lookupPlateRecord, sinVin } from "@/lib/plate-provider";

/*
 * La consulta de placa pasa por el servidor, no por el navegador del cliente.
 *
 * Cuatro razones, en orden de importancia:
 *
 * 1. El VIN completo no sale de aquí. Lo que se responde es la ficha con los
 *    cuatro últimos caracteres del número de serie, y nada más: ni en el JSON
 *    ni en la caché queda el VIN entero. Ver `sinVin` en plate-provider.ts.
 * 2. El token del proveedor se queda aquí. Puesto en el cliente sería público,
 *    y es un token que se cobra por consulta.
 * 3. Una caché en el servidor sirve a todos los visitantes; una en el navegador
 *    solo al que ya preguntó. La misma placa consultada por diez personas se
 *    cobra una vez.
 * 4. Un límite por IP solo tiene sentido donde se ve la IP.
 */

export const runtime = "nodejs";

/* ------------------------------------------------------------------- caché */

/*
 * Se guarda la ficha ya sin VIN, no la del proveedor. Da igual para la caché
 * —es el mismo objeto menos un campo— y evita tener media hora en memoria del
 * proceso quinientos VIN completos que nadie va a usar.
 */
interface Entry {
  value: PlateLookupPublic;
  expires: number;
}

/*
 * Media hora: los datos registrales de un vehículo no cambian en un día, pero
 * tampoco conviene que una respuesta vieja sobreviva a un despliegue. Vive en
 * memoria del proceso a propósito —no hay Redis en este proyecto— y se pierde
 * al reiniciar, que es exactamente lo que se quiere de una caché de cortesía.
 */
const TTL = 30 * 60 * 1000;
const MAX_ENTRIES = 500;
const cache = new Map<string, Entry>();

function cached(plate: string) {
  const hit = cache.get(plate);
  if (!hit) return null;
  if (hit.expires < Date.now()) {
    cache.delete(plate);
    return null;
  }
  // Releer la mueve al final: con el tope por abajo, lo que se cae es lo que
  // nadie vuelve a pedir.
  cache.delete(plate);
  cache.set(plate, hit);
  return hit.value;
}

function remember(plate: string, value: PlateLookupPublic) {
  if (value.status === "error") return; // un fallo pasajero no se guarda media hora
  cache.set(plate, { value, expires: Date.now() + TTL });
  while (cache.size > MAX_ENTRIES) {
    const oldest = cache.keys().next().value;
    if (oldest === undefined) break;
    cache.delete(oldest);
  }
}

/* ------------------------------------------------------------------ límite */

/*
 * Veinte consultas por minuto y por IP. Es holgado para una persona buscando
 * repuestos y estrecho para un script que quiera recorrer el padrón nacional a
 * nuestra costa.
 */
const WINDOW = 60 * 1000;
const MAX_PER_WINDOW = 20;
const hits = new Map<string, number[]>();

function rateLimited(ip: string) {
  const now = Date.now();
  const recent = (hits.get(ip) ?? []).filter((t) => now - t < WINDOW);
  recent.push(now);
  hits.set(ip, recent);
  if (hits.size > 5000) hits.clear(); // válvula de escape, no contabilidad fina
  return recent.length > MAX_PER_WINDOW;
}

/* ------------------------------------------------------------------- ruta */

export async function GET(request: Request, { params }: { params: Promise<{ placa: string }> }) {
  const { placa } = await params;
  const plate = normalizePlate(placa);

  if (!isValidPlate(plate)) {
    return NextResponse.json(
      { status: "error", message: "Formato de placa inválido." },
      { status: 400 },
    );
  }

  const ip = request.headers.get("x-forwarded-for")?.split(",")[0]?.trim() || "local";
  if (rateLimited(ip)) {
    return NextResponse.json(
      { status: "error", message: "Demasiadas consultas seguidas. Espera un minuto." },
      { status: 429 },
    );
  }

  const hit = cached(plate);
  if (hit) return NextResponse.json(hit, { headers: { "x-cache": "hit" } });

  // El VIN completo existe solo en esta línea y muere con ella: `sinVin` lo
  // deja fuera antes de que el resultado llegue a la caché o al JSON.
  const result = sinVin(await lookupPlateRecord(plate));
  remember(plate, result);

  // Sin caché de navegador ni de CDN: la del servidor ya hace el trabajo, y una
  // copia intermedia de datos de vehículos es justo lo que no se quiere.
  return NextResponse.json(result, {
    headers: { "x-cache": "miss", "Cache-Control": "no-store" },
  });
}
