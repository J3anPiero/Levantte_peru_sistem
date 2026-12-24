import type { VehicleRecord } from "@/lib/plate";

/*
 * Padrón SINTÉTICO de vehículos para probar el buscador por placa.
 *
 * Ninguna de estas placas corresponde a un vehículo real: las combinaciones se
 * eligieron para cubrir los modelos que tienen piezas en el catálogo, más un
 * caso sin repuestos específicos para ver el comportamiento del desguace cuando
 * no hay stock exacto.
 *
 * Este archivo NO contiene VIN ni nada con lo que se pueda armar uno. Eso vive
 * en plates-vin.ts, que es server-only, y están separados por un motivo
 * concreto: `samplePlates` se usa en el buscador, que es un componente de
 * cliente, así que todo lo que este módulo exporte acaba descargándoselo el
 * navegador. Mientras los códigos de fabricante, planta y serie estuvieron
 * aquí, cualquiera podía rearmar los diecisiete caracteres desde la consola,
 * por mucho que la ficha enseñara solo cuatro.
 */

/**
 * Un vehículo del padrón tal como se guarda aquí: sin número de serie.
 *
 * No confundir con `VehiclePublic` de @/lib/plate, que es lo que se le
 * entrega al navegador y sí lleva los cuatro últimos caracteres del VIN.
 * Este tipo no los lleva porque aquí no hay VIN del que sacarlos.
 */
export type VehiculoDelPadron = Omit<VehicleRecord, "vin">;

export const seeds: VehiculoDelPadron[] = [
  {
    plate: "V1A-234",
    make: "Toyota",
    model: "Hilux",
    year: 2019,
    engine: "2.4 D-4D",
    fuel: "Diésel",
    transmission: "Manual",
    bodyType: "Pickup doble cabina",
    color: "Gris plata",
  },
  {
    plate: "X9Z-001",
    make: "Toyota",
    model: "Fortuner",
    year: 2021,
    engine: "2.8 D-4D",
    fuel: "Diésel",
    transmission: "Automática",
    bodyType: "SUV",
    color: "Gris grafito",
  },
  {
    plate: "ARQ-845",
    make: "Hyundai",
    model: "Tucson",
    year: 2013,
    engine: "2.0 GL",
    fuel: "Gasolina",
    transmission: "Automática",
    bodyType: "SUV",
    color: "Blanco",
  },
  {
    plate: "B2C-118",
    make: "Kia",
    model: "Sportage",
    year: 2018,
    engine: "2.0 LX",
    fuel: "Gasolina",
    transmission: "Automática",
    bodyType: "SUV",
    color: "Negro",
  },
  {
    plate: "D4F-902",
    make: "Nissan",
    model: "Sentra",
    year: 2016,
    engine: "1.6 Sense",
    fuel: "Gasolina",
    transmission: "Automática",
    bodyType: "Sedán",
    color: "Plata",
  },
  {
    plate: "T7K-330",
    make: "Toyota",
    model: "Corolla",
    year: 2020,
    engine: "1.8 GLi",
    fuel: "Gasolina",
    transmission: "Automática",
    bodyType: "Sedán",
    color: "Blanco perla",
  },
  {
    plate: "M3P-574",
    make: "Toyota",
    model: "Yaris",
    year: 2016,
    engine: "1.3 XLi",
    fuel: "Gasolina",
    transmission: "Manual",
    bodyType: "Hatchback",
    color: "Rojo",
  },
  {
    plate: "C5H-760",
    make: "Chevrolet",
    model: "Sail",
    year: 2017,
    engine: "1.4 LS",
    fuel: "Gasolina",
    transmission: "Manual",
    bodyType: "Sedán",
    color: "Azul",
  },
];

/**
 * Placas sugeridas en la interfaz para que cualquiera pueda probar el buscador.
 * Llevan carrocería y color porque cada sugerencia se dibuja: ocho placas en
 * fila son ocho cadenas indistinguibles, y la silueta deja ver de un vistazo
 * que hay una pickup, un hatchback y varios sedanes entre ellas.
 */
export const samplePlates = seeds.map((s) => ({
  plate: s.plate,
  label: `${s.make} ${s.model} ${s.year}`,
  bodyType: s.bodyType,
  color: s.color,
}));
