import "server-only";
import { createCipheriv, createDecipheriv, randomBytes } from "node:crypto";

/*
 * Cifrado simétrico de los datos que la base guarda y que un volcado no debe
 * regalar. Hoy se usa para una sola cosa: el VIN de los vehículos del padrón.
 *
 * Por qué aquí y no en el navegador. Cifrar un dato que el cliente tiene que
 * descifrar para pintarlo no protege nada: la clave viajaría con él. Lo que
 * protege es que el VIN completo no salga nunca del servidor —de eso se
 * encarga `ultimosDelVin` en src/lib/plate.ts— y que, dentro del servidor,
 * tampoco quede legible en la tabla. Son dos defensas distintas contra dos
 * fugas distintas: la pantalla y el `pg_dump`.
 *
 * AES-256-GCM y no AES-CBC: GCM autentica además de cifrar. Un texto alterado
 * falla al descifrar con una excepción en vez de devolver bytes plausibles,
 * que es justo lo que se quiere de un identificador que luego se compara.
 *
 * El formato guardado es un solo base64 con los tres tramos pegados:
 *
 *     [ IV 12 bytes ][ etiqueta 16 bytes ][ texto cifrado ]
 *
 * Van juntos a propósito. Tres columnas separadas se desincronizan en cuanto
 * alguien copia filas de una tabla a otra, y entonces no hay forma de saber
 * qué IV corresponde a qué texto.
 *
 * Hoy solo hay un sitio que cifre —el volcado de /api/volcado-datos, que
 * alimenta la siembra— y ninguno que descifre: la tienda nunca necesita el
 * VIN completo, le basta con los cuatro últimos caracteres que ya vienen
 * calculados. `descifrar` existe igual porque sin ella la columna sería
 * irrecuperable, y una columna que nadie puede volver a leer no es un dato
 * cifrado sino un dato perdido.
 */

const ALGORITMO = "aes-256-gcm";

/** GCM espera 96 bits. Con otro tamaño funciona, pero más lento y sin ventaja. */
const BYTES_IV = 12;
const BYTES_ETIQUETA = 16;

/**
 * La clave, leída del entorno en cada uso.
 *
 * No se cachea en un módulo: en desarrollo Next.js recarga los módulos y una
 * clave vieja sobreviviría a su propio cambio en .env, con el desconcierto que
 * eso produce. Parsear 32 bytes de hexadecimal no se nota al lado de una
 * consulta a Postgres.
 *
 * Si falta, esto revienta en vez de inventarse una clave de respaldo. Un
 * cifrado que silenciosamente deja de cifrar es peor que no tenerlo: nadie se
 * entera hasta que la tabla ya está llena de texto en claro.
 */
function clave() {
  const bruta = process.env.VIN_ENCRYPTION_KEY;
  if (!bruta) {
    throw new Error(
      "Falta VIN_ENCRYPTION_KEY. Genera una con:  node -e \"console.log(require('crypto').randomBytes(32).toString('hex'))\"  y ponla en .env",
    );
  }

  const clave = Buffer.from(bruta.trim(), "hex");
  if (clave.length !== 32) {
    throw new Error(
      `VIN_ENCRYPTION_KEY debe ser de 64 caracteres hexadecimales (32 bytes). Llegaron ${clave.length} bytes.`,
    );
  }
  return clave;
}

/** Cifra un texto y devuelve el base64 que va a la columna. */
export function cifrar(texto: string): string {
  const iv = randomBytes(BYTES_IV);
  const cifrador = createCipheriv(ALGORITMO, clave(), iv);
  const cuerpo = Buffer.concat([cifrador.update(texto, "utf8"), cifrador.final()]);
  return Buffer.concat([iv, cifrador.getAuthTag(), cuerpo]).toString("base64");
}

/** Lo contrario. Lanza si el texto fue alterado o la clave no es la que lo cifró. */
export function descifrar(guardado: string): string {
  const todo = Buffer.from(guardado, "base64");
  if (todo.length <= BYTES_IV + BYTES_ETIQUETA) {
    throw new Error("Texto cifrado incompleto: no llega ni a cubrir el IV y la etiqueta.");
  }

  const descifrador = createDecipheriv(ALGORITMO, clave(), todo.subarray(0, BYTES_IV));
  descifrador.setAuthTag(todo.subarray(BYTES_IV, BYTES_IV + BYTES_ETIQUETA));
  return Buffer.concat([
    descifrador.update(todo.subarray(BYTES_IV + BYTES_ETIQUETA)),
    descifrador.final(),
  ]).toString("utf8");
}
