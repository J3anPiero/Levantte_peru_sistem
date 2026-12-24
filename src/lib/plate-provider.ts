import {
  formatPlate,
  isValidPlate,
  normalizePlate,
  ultimosDelVin,
  type PlateLookupPublic,
  type PlateSource,
  type VehicleRecord,
} from "./plate";

/*
 * De dónde salen los datos de un vehículo.
 *
 * Esta capa existe porque la consulta de placa es el único punto del sitio que
 * depende de un tercero, y conviene que sea uno solo y declarado. Hoy responde
 * el padrón sintético; el día que haya contrato con un proveedor se cambia una
 * variable de entorno y nada más del código se entera.
 *
 * Lo que NO se puede hacer, y conviene dejarlo escrito para que nadie lo
 * intente de nuevo: consultar automáticamente el portal de SUNARP
 * (consultavehicular.sunarp.gob.pe). Ese formulario está protegido con
 * Cloudflare Turnstile —el campo oculto `cf-turnstile-response`—, que solo
 * emite su token tras comprobar que hay una persona en un navegador real. El
 * token va atado a esa sesión y a ese dominio, así que no sirve desde nuestro
 * servidor. La vía legítima a esos datos es un proveedor con API, o la consulta
 * manual que hace el propio usuario en la página oficial.
 */

/*
 * `PlateSource`, `PlateLookupPublic` y `SUNARP_URL` viven en ./plate, que el
 * navegador sí puede importar. Este módulo no: lee variables de entorno y
 * carga el padrón, y desde que el padrón tiene su mitad `server-only`,
 * importarlo desde un componente de cliente rompe la compilación.
 */

/**
 * El resultado tal como sale del proveedor, con el VIN completo. No se
 * serializa nunca: vive dentro del servidor y se convierte antes de responder.
 */
export type PlateLookup =
  | { status: "found"; vehicle: VehicleRecord; source: PlateSource }
  | { status: "notfound"; source: PlateSource }
  | { status: "error"; message: string; source: PlateSource };

/**
 * Quita el VIN y deja sus cuatro últimos caracteres.
 *
 * Es el único paso entre el proveedor y la respuesta HTTP, y por eso se
 * desestructura `vin` en vez de copiar campo por campo: si mañana el padrón
 * trae un dato nuevo, llega solo a la ficha; si trae otro dato sensible, hay
 * que añadirlo aquí a mano, que es el recordatorio que se quiere.
 */
export function sinVin(resultado: PlateLookup): PlateLookupPublic {
  if (resultado.status !== "found") return resultado;
  const { vin, ...resto } = resultado.vehicle;
  return { ...resultado, vehicle: { ...resto, vinUltimos: ultimosDelVin(vin) } };
}

export interface PlateProvider {
  id: string;
  /** Nombre legible, para los mensajes de error y el pie de la ficha. */
  label: string;
  lookup(plate: string): Promise<PlateLookup>;
}

/* ------------------------------------------------------------------ padrón */

/**
 * Padrón sintético del repositorio. Es el proveedor por defecto: permite que
 * cualquiera clone el proyecto y pruebe el flujo completo sin contratar nada.
 *
 * El retardo imita la latencia de una API de verdad. No es decorativo: sin él
 * la interfaz nunca pasa por su estado de carga durante el desarrollo, y los
 * saltos de maquetación de ese estado se descubren recién en producción.
 */
const padron: PlateProvider = {
  id: "padron",
  label: "Padrón de demostración",
  async lookup(plate) {
    const { vehicleRegistry } = await import("@/data/plates-vin");
    await new Promise((resolve) => setTimeout(resolve, 600));
    const vehicle = vehicleRegistry[normalizePlate(plate)];
    return vehicle ? { status: "found", vehicle, source: "padron" } : { status: "notfound", source: "padron" };
  },
};

/* --------------------------------------------------------------- proveedor */

/**
 * Los proveedores peruanos de consulta vehicular devuelven el mismo puñado de
 * datos con nombres distintos, y ninguno publica un esquema estable. En vez de
 * atarse a uno, se leen los nombres que usan unos y otros y se toma el primero
 * que venga con valor.
 *
 * SIN VERIFICAR CONTRA UNA API REAL: esto se escribió a partir de la forma
 * documentada de los endpoints, no de respuestas observadas. Al contratar el
 * servicio hay que mirar una respuesta de verdad y ajustar esta tabla; es el
 * único sitio que habría que tocar.
 */
function pick(raw: Record<string, unknown>, ...keys: string[]) {
  for (const key of keys) {
    const value = raw[key];
    if (typeof value === "string" && value.trim()) return value.trim();
    if (typeof value === "number" && Number.isFinite(value)) return String(value);
  }
  return "";
}

export function mapProviderVehicle(raw: Record<string, unknown>, plate: string): VehicleRecord | null {
  const data = (raw.data && typeof raw.data === "object" ? (raw.data as Record<string, unknown>) : raw) ?? raw;

  const make = pick(data, "marca", "brand", "make");
  const model = pick(data, "modelo", "model");
  const year = Number(pick(data, "anioModelo", "anio_modelo", "anio", "año", "year"));

  // Sin marca, modelo y año no hay nada que despiezar: el catálogo se filtra
  // por esos tres campos. Mejor un "no encontrado" honesto que una ficha coja.
  if (!make || !model || !Number.isFinite(year)) return null;

  return {
    plate: formatPlate(plate),
    vin: pick(data, "serie", "vin", "numeroSerie", "nro_serie").toUpperCase(),
    make,
    model,
    year,
    engine: pick(data, "motor", "numeroMotor", "engine") || undefined,
    bodyType: pick(data, "carroceria", "tipoCarroceria", "bodyType"),
    color: pick(data, "color"),
  };
}

/**
 * Proveedor HTTP genérico. La URL lleva `{placa}` donde va la placa.
 *
 *   PLATE_PROVIDER=proveedor
 *   PLATE_API_URL=https://ejemplo.pe/v1/placa/{placa}
 *   PLATE_API_TOKEN=...
 *
 * El token se lee solo aquí, en el servidor, y nunca sale hacia el navegador:
 * por eso la consulta pasa por /api/placa y no se hace desde el cliente.
 */
const proveedor: PlateProvider = {
  id: "proveedor",
  label: process.env.PLATE_API_LABEL || "Proveedor de consulta vehicular",
  async lookup(plate) {
    const url = process.env.PLATE_API_URL;
    const token = process.env.PLATE_API_TOKEN;
    if (!url) {
      return { status: "error", message: "Falta configurar PLATE_API_URL.", source: "proveedor" };
    }

    try {
      const response = await fetch(url.replace("{placa}", encodeURIComponent(normalizePlate(plate))), {
        headers: {
          Accept: "application/json",
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
        // Una consulta que tarda más de ocho segundos ya no sirve: el cliente
        // abandonó. Mejor cortar y ofrecerle la consulta manual.
        signal: AbortSignal.timeout(8000),
      });

      if (response.status === 404) return { status: "notfound", source: "proveedor" };
      if (!response.ok) {
        return { status: "error", message: `El servicio respondió ${response.status}.`, source: "proveedor" };
      }

      const raw = (await response.json()) as Record<string, unknown>;
      const vehicle = mapProviderVehicle(raw, plate);
      return vehicle ? { status: "found", vehicle, source: "proveedor" } : { status: "notfound", source: "proveedor" };
    } catch {
      return { status: "error", message: "No se pudo contactar al servicio de consulta.", source: "proveedor" };
    }
  },
};

/* ----------------------------------------------------------------- elección */

const providers: Record<string, PlateProvider> = { padron, proveedor };

export function getPlateProvider(): PlateProvider {
  return providers[process.env.PLATE_PROVIDER ?? ""] ?? padron;
}

/** Valida la placa antes de gastar una consulta —que en un proveedor se cobra—. */
export async function lookupPlateRecord(plate: string): Promise<PlateLookup> {
  const provider = getPlateProvider();
  if (!isValidPlate(plate)) {
    return { status: "error", message: "Formato de placa inválido.", source: provider.id as PlateSource };
  }
  return provider.lookup(plate);
}
