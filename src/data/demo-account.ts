import type { CustomerType, WalletTx } from "@/lib/wallet";

/*
 * Cuenta de cliente de demostración.
 *
 * Las cuentas de GAUDI viven en el navegador de cada visitante (localStorage),
 * así que no hay nada que "entregar": una cuenta creada en un equipo no existe
 * en otro. Esta se siembra sola la primera vez que se abre el sitio, en cualquier
 * navegador, para que se pueda entrar al área de cliente —billetera, cashback y
 * movimientos— sin registrarse antes.
 *
 * Viene con saldo y con movimientos porque un área de cliente vacía no enseña
 * nada: lo que hay que poder ver es cómo se acredita el cashback y cómo se
 * descuenta al pagar.
 *
 * ESTO SE BORRA CUANDO ENTRE EL BACKEND. Una contraseña publicada en el
 * repositorio solo es admisible mientras no haya servidor, ni datos de nadie,
 * ni dinero real detrás. En cuanto la API autentique de verdad hay que eliminar
 * este archivo, la siembra de auth-provider.tsx y el botón de acceso rápido del
 * formulario de ingreso.
 */

export const demoAccount = {
  email: "cliente@demo.gaudi.pe",
  /** Solo de demostración. No es la contraseña de nadie ni protege nada. */
  password: "clientedemo",
  nombres: "Diego",
  apellidos: "Salas Quispe",
  telefono: "958 412 770",
  documento: "70412885",
  customerType: "persona" as CustomerType,
} as const;

/**
 * Movimientos de ejemplo, en días hacia atrás desde el momento de la siembra,
 * para que las fechas se lean recientes sin importar cuándo se abra el sitio.
 * La suma de los importes es el saldo: 4.48 + 7.58 − 3.00 = 9.06.
 *
 * Los montos son coherentes con el 1% vigente: 4.48 sale de un pedido de
 * S/ 448 y 7.58 de uno de S/ 758. Si la tasa cambia, estos números tienen que
 * cambiar con ella, o el área de cliente enseñará una cuenta imposible.
 */
const demoTxs: Array<Omit<WalletTx, "id" | "date"> & { hace: number }> = [
  {
    hace: 3,
    type: "pago",
    amount: -3,
    note: "Saldo aplicado a tu pedido",
    orderNumber: "LP-2026-005218",
  },
  {
    hace: 3,
    type: "cashback",
    amount: 7.58,
    note: "Cashback por tu pedido",
    orderNumber: "LP-2026-005218",
  },
  {
    hace: 26,
    type: "cashback",
    amount: 4.48,
    note: "Cashback por tu pedido",
    orderNumber: "LP-2026-005047",
  },
];

export const demoWalletBalance = 9.06;

/** Los movimientos con fecha e identificador ya resueltos, más recientes primero. */
export function buildDemoWalletTxs(): WalletTx[] {
  const day = 24 * 60 * 60 * 1000;
  return demoTxs.map(({ hace, ...tx }, i) => ({
    ...tx,
    id: `t_demo${i}`,
    date: new Date(Date.now() - hace * day).toISOString(),
  }));
}
