import { round2 } from "./format";

/**
 * Tipo de cliente. Se guarda porque un taller no compra como un particular
 * —sirve para la ficha, el comprobante y lo que venga del lado B2B—, pero ya no
 * cambia el cashback: desde la unificación, todos reciben lo mismo.
 */
export type CustomerType = "persona" | "mecanico";

/**
 * Cashback del programa de fidelización: 1% de la compra, igual para todos.
 *
 * Antes había tres niveles —2.5%, 5% y 7%— según el tipo de cuenta, el tamaño
 * del pedido y la proporción de repuestos alternativos. El negocio los unificó
 * en una sola tasa, y con eso el nivel dejó de existir: si todos cobran igual,
 * una tabla de niveles solo promete una diferencia que no hay.
 *
 * Para volver a diferenciar basta con reponer la rama; lo que no debe quedar es
 * una tasa en el código y otra en la pantalla, así que todo lo que se muestra
 * sale de estas dos constantes.
 */
export const CASHBACK_RATE = 0.01;

/** Tope por pedido, en soles. Al 1% recién muerde pasando los S/ 8 000. */
export const CASHBACK_CAP = 80;

/** Porcentaje legible, sin decimales sobrantes: 0.01 da "1%" y 0.025 da "2.5%". */
export function formatRate(rate: number) {
  return `${Math.round(rate * 1000) / 10}%`;
}

export interface CashbackInput {
  /** Monto del pedido tras descuentos y sin incluir el envío. */
  amount: number;
}

export interface CashbackResult {
  rate: number;
  /** Cashback a acreditar, ya aplicado el tope. */
  amount: number;
  /** Cuánto habría correspondido sin el tope, para explicarlo en la interfaz. */
  beforeCap: number;
  capped: boolean;
}

export function resolveCashback({ amount }: CashbackInput): CashbackResult {
  const beforeCap = round2(Math.max(0, amount) * CASHBACK_RATE);
  return {
    rate: CASHBACK_RATE,
    amount: round2(Math.min(beforeCap, CASHBACK_CAP)),
    beforeCap,
    capped: beforeCap > CASHBACK_CAP,
  };
}

export type WalletTxType = "cashback" | "pago" | "ajuste";

export interface WalletTx {
  id: string;
  date: string;
  type: WalletTxType;
  /** Positivo abona a la billetera, negativo descuenta. */
  amount: number;
  note: string;
  orderNumber?: string;
}

export interface Wallet {
  balance: number;
  txs: WalletTx[];
}

/** Cuenta de cliente tal como se guarda. `hash` y `salt` nunca salen del almacenamiento. */
export interface StoredAccount {
  id: string;
  email: string;
  nombres: string;
  apellidos: string;
  telefono: string;
  documento: string;
  customerType: CustomerType;
  createdAt: string;
  salt: string;
  hash: string;
  wallet: Wallet;
}

/** Lo que la aplicación expone del usuario: sin credenciales. */
export type Account = Omit<StoredAccount, "salt" | "hash">;

export function publicAccount({ salt: _salt, hash: _hash, ...rest }: StoredAccount): Account {
  return rest;
}

/** Saldo máximo que se puede usar en un pedido: nunca más que el total a pagar. */
export function maxWalletUse(balance: number, payable: number) {
  return round2(Math.max(0, Math.min(balance, payable)));
}
