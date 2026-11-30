/*
 * Dictado por voz: lo que la Web Speech API no trae.
 *
 * Aquí vive solo lo que no depende de React, para que lo compartan el buscador
 * del encabezado y los campos numéricos del checkout.
 */

/*
 * Tipos mínimos de la Web Speech API. No están en las definiciones estándar de
 * TypeScript porque la especificación sigue siendo un borrador.
 */
export interface SpeechAlternative {
  transcript: string;
}
export interface SpeechResult {
  readonly length: number;
  isFinal: boolean;
  [index: number]: SpeechAlternative;
}
export interface SpeechResultList {
  readonly length: number;
  [index: number]: SpeechResult;
}
export interface SpeechResultEvent extends Event {
  resultIndex: number;
  results: SpeechResultList;
}
export interface SpeechErrorEvent extends Event {
  error: string;
}
export interface SpeechRecognitionLike {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  maxAlternatives: number;
  start(): void;
  stop(): void;
  abort(): void;
  onresult: ((event: SpeechResultEvent) => void) | null;
  onerror: ((event: SpeechErrorEvent) => void) | null;
  onend: (() => void) | null;
}
export type SpeechRecognitionCtor = new () => SpeechRecognitionLike;

export function getRecognitionCtor(): SpeechRecognitionCtor | undefined {
  if (typeof window === "undefined") return undefined;
  const w = window as unknown as {
    SpeechRecognition?: SpeechRecognitionCtor;
    webkitSpeechRecognition?: SpeechRecognitionCtor;
  };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition;
}

export const dictadoErrores: Record<string, string> = {
  "not-allowed": "No diste permiso al micrófono. Actívalo en el candado de la barra de direcciones.",
  "service-not-allowed": "El navegador bloqueó el dictado. Revisa los permisos del sitio.",
  "no-speech": "No te escuché. Toca el micrófono e intenta de nuevo.",
  "audio-capture": "No encontramos un micrófono conectado.",
  "network": "Se perdió la conexión mientras escuchábamos.",
  "aborted": "",
};

/*
 * El dictado del navegador transcribe frases, no consultas: cierra con punto y,
 * si cree que preguntaste algo, abre con "¿" y cierra con "?". Eso ensucia la
 * búsqueda, porque "pastillas de freno." no coincide con nada del catálogo.
 *
 * Se quitan solo los signos de los extremos. Los de adentro se respetan a
 * propósito: ahí viven los códigos de pieza, que llevan puntos y guiones
 * (90915-YZZD2, MD-806.1), y recortarlos rompería justo la búsqueda que más
 * importa en una tienda de repuestos.
 */
export function limpiarDictado(text: string): string {
  return text.replace(/^[\s¿¡"'«]+/, "").replace(/[\s.,;:!?"'»]+$/, "");
}

/** Palabras que valen un número. Sin tildes: el texto se normaliza antes. */
const NUMEROS: Record<string, number> = {
  cero: 0, o: 0,
  un: 1, uno: 1, una: 1, dos: 2, tres: 3, cuatro: 4, cinco: 5,
  seis: 6, siete: 7, ocho: 8, nueve: 9, diez: 10,
  once: 11, doce: 12, trece: 13, catorce: 14, quince: 15,
  dieciseis: 16, diecisiete: 17, dieciocho: 18, diecinueve: 19,
  veinte: 20, veintiun: 21, veintiuno: 21, veintiuna: 21, veintidos: 22,
  veintitres: 23, veinticuatro: 24, veinticinco: 25, veintiseis: 26,
  veintisiete: 27, veintiocho: 28, veintinueve: 29,
  treinta: 30, cuarenta: 40, cincuenta: 50, sesenta: 60,
  setenta: 70, ochenta: 80, noventa: 90,
  cien: 100, ciento: 100, doscientos: 200, trescientos: 300,
  cuatrocientos: 400, quinientos: 500, seiscientos: 600,
  setecientos: 700, ochocientos: 800, novecientos: 900,
  mil: 1000,
};

/** Palabras que unen un número y no deben cortarlo: "cuarenta y cinco". */
const UNIONES = new Set(["y", "con", "de"]);

/*
 * Convierte un grupo de palabras en los dígitos que representa.
 *
 * Si todas son unidades (del cero al nueve) se concatenan tal cual, porque así
 * se dicta un documento: "dos, cero, seis, cero, uno" es 20601, no 9. Sumarlas
 * perdería los ceros, que es el error más fácil de cometer aquí.
 */
function digitosDeGrupo(palabras: string[]): string {
  if (palabras.every((p) => NUMEROS[p] <= 9)) {
    return palabras.map((p) => String(NUMEROS[p])).join("");
  }
  let total = 0;
  let grupo = 0;
  for (const p of palabras) {
    const v = NUMEROS[p];
    if (v === 1000) {
      total += (grupo || 1) * 1000;
      grupo = 0;
    } else {
      grupo += v;
    }
  }
  return String(total + grupo);
}

/*
 * Saca la cadena de dígitos de un dictado, en el orden en que se dijo.
 *
 * El navegador no es consistente con los números: el mismo RUC puede llegar
 * como "20512345678", como "20 512 345 678" o deletreado en palabras. Se
 * aceptan las tres formas.
 *
 * Cada grupo se cierra cuando aparece una palabra que no es número ni unión, o
 * cuando el número siguiente no es más chico que el anterior: ahí empieza otro
 * tramo. "veinte quinientos doce" son dos grupos ("20" y "512"), no una suma.
 */
export function digitosDeDictado(texto: string): string {
  const limpio = texto
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "");
  const fichas = limpio.split(/[^0-9a-z]+/).filter(Boolean);

  let salida = "";
  let grupo: string[] = [];
  const cerrar = () => {
    if (grupo.length) salida += digitosDeGrupo(grupo);
    grupo = [];
  };

  for (const ficha of fichas) {
    if (/^\d+$/.test(ficha)) {
      cerrar();
      salida += ficha;
      continue;
    }
    if (ficha in NUMEROS) {
      const valor = NUMEROS[ficha];
      const previo = grupo.length ? NUMEROS[grupo[grupo.length - 1]] : null;
      // Dos unidades seguidas son dígitos deletreados y siguen en el mismo
      // grupo; cualquier otro número que no decrezca abre uno nuevo.
      if (previo !== null && valor >= previo && !(valor <= 9 && previo <= 9)) cerrar();
      grupo.push(ficha);
      continue;
    }
    if (UNIONES.has(ficha) && grupo.length) continue;
    cerrar();
  }
  cerrar();
  return salida;
}
