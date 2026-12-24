import "server-only";
import { seeds } from "./plates";
import { buildVin, normalizePlate, yearCode, type VehicleRecord } from "@/lib/plate";

/*
 * Los VIN del padrón sintético, y el único sitio del proyecto donde se arman.
 *
 * Está separado de plates.ts por el `server-only` de la primera línea. No es
 * decoración: plates.ts lo importa el buscador por placa, que es un componente
 * de cliente, de modo que cuanto viva allí se descarga con la página. Los
 * códigos de fabricante, planta y serie estaban en ese archivo, y con ellos
 * más `buildVin` —que es una función pura y también viajaba— se rearmaban los
 * diecisiete caracteres desde la consola del navegador. La ficha enseñaba
 * cuatro y el paquete regalaba diecisiete.
 *
 * `server-only` convierte ese descuido en un error de compilación: si alguien
 * importa este módulo desde un componente de cliente, la compilación falla en
 * vez de publicar los VIN sin que nadie lo note.
 *
 * Los números siguen siendo sintéticos. Llevan códigos de fabricante reales y
 * el dígito verificador calculado, así que pasan la validación del estándar,
 * pero ninguno pertenece a un vehículo que exista.
 */

interface TrozosDeVin {
  /** Fabricante y país: posiciones 1 a 3. */
  wmi: string;
  /** Modelo, carrocería y motor: posiciones 4 a 8. */
  vds: string;
  /** Planta de ensamblaje: posición 11. */
  plant: string;
  /** Correlativo de la unidad: posiciones 12 a 17. */
  serial: string;
}

/** Indexado por la placa tal como aparece en plates.ts, con guion. */
const TROZOS: Record<string, TrozosDeVin> = {
  "V1A-234": { wmi: "MR0", vds: "HA8ED", plant: "Z", serial: "417620" },
  "X9Z-001": { wmi: "MR0", vds: "GX8EA", plant: "Z", serial: "558913" },
  "ARQ-845": { wmi: "KMH", vds: "JU81B", plant: "U", serial: "092744" },
  "B2C-118": { wmi: "KNA", vds: "PU81C", plant: "5", serial: "331408" },
  "D4F-902": { wmi: "3N1", vds: "AB7AP", plant: "L", serial: "604177" },
  "T7K-330": { wmi: "9BR", vds: "BLWHE", plant: "B", serial: "210356" },
  "M3P-574": { wmi: "MR0", vds: "KS9AF", plant: "Z", serial: "148290" },
  "C5H-760": { wmi: "LSG", vds: "KA48D", plant: "D", serial: "873025" },
};

/**
 * El padrón completo, con VIN, indexado por placa normalizada.
 *
 * Una placa sin trozos declarados sale con el VIN vacío en vez de romper: la
 * ficha ya sabe mostrar un vehículo que llegó sin número de serie, y perder
 * una pieza del padrón de pruebas no justifica tumbar la consulta.
 */
export const vehicleRegistry: Record<string, VehicleRecord> = Object.fromEntries(
  seeds.map((vehicle) => {
    const t = TROZOS[vehicle.plate];
    return [
      normalizePlate(vehicle.plate),
      {
        ...vehicle,
        vin: t ? buildVin({ ...t, yearCode: yearCode(vehicle.year) }) : "",
      },
    ];
  }),
);
