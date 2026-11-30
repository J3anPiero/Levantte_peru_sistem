# Maqueta del sistema de facturación

Una sola página, sin dependencias, que enseña cómo se vería y se usaría la
facturación electrónica de GAUDI: emitir una factura o una boleta, dictar el
RUC por voz, ver lo emitido, los reportes del mes y qué pasa cuando SUNAT no
responde. Es para enseñar y decidir, no para facturar: **no se envía nada a
SUNAT y todos los datos son ficticios**, como avisa la propia página.

La arquitectura de la facturación de verdad está en
[`docs/arquitectura-facturacion-electronica.md`](../../docs/arquitectura-facturacion-electronica.md).

## Las piezas

| Archivo | Qué es |
| --- | --- |
| `facturacion-gaudi.html` | **La fuente.** Aquí se edita. HTML, CSS y JavaScript en un archivo, en castellano. |
| `armar.mjs` | Genera `public/facturacion.html` a partir de la fuente. |
| `prueba-dictado.mjs` | Prueba el dictado del RUC y el dígito verificador sin abrir el navegador. |
| `../../public/facturacion.html` | **Lo generado.** No se edita a mano: se sobrescribe en cada armado. |

## Cómo se trabaja

```bash
npm run maqueta:facturacion:prueba   # 18 frases dictadas y 16 RUC
npm run maqueta:facturacion          # vuelca la fuente a public/
npm run dev                          # y se ve en /facturacion.html
```

El archivo generado se versiona a propósito: así `/facturacion.html` funciona
en cualquier clon y en el desplegado sin tener que armar nada antes.

## Por qué hace falta armarlo

La fuente se escribió para publicarse como artefacto, y el publicador la
envuelve por su cuenta en un documento con `doctype`, `charset` y la etiqueta
`viewport`. Servida tal cual desde `public/` no pasa por ahí: sin `viewport` el
teléfono la maqueta a 980 px y la encoge —se ve diminuta y ninguna regla de
pantalla pequeña llega a activarse— y sin `doctype` el navegador la dibuja en
modo antiguo. `armar.mjs` le pone esa envoltura y nada más.

## Lo que ya hace

- **Emitir de verdad dentro de la maqueta.** El comprobante toma el siguiente
  número de su serie, entra en la lista de ventas y mueve solo todo lo que se
  calcula de ella: los indicadores del inicio, el IGV del mes, las cuentas por
  cobrar y la cola de envío. El carrito queda vacío, como después de una venta.
- **Dictado del RUC.** Micrófono en Identificación: entiende los números dichos
  de corrido o de dos en dos, con pausas, y comprueba el dígito verificador de
  SUNAT (módulo 11) antes de dar el número por bueno.
- **Las cuentas.** Descuento por línea y global, IGV al 18 %, exportación sin
  IGV, venta sujeta a detracción con el 12 % que va al Banco de la Nación, y el
  total en letras.
- **Las reglas que pone SUNAT.** La boleta por encima de S/ 700 exige
  identificar al cliente; un comprobante no se emite si el número tecleado no
  es el del contacto elegido.
- **Caída de SUNAT.** El interruptor de *Envíos a SUNAT* simula que el servicio
  no responde: los comprobantes se emiten, se firman y se imprimen igual, y el
  envío espera en la cola con su reintento. Al volver el enlace, la cola se
  vacía sola.
- **Altas y exportación.** Contactos, ítems y series se dan de alta desde la
  propia hoja, con sus comprobaciones; *Exportar* baja en CSV lo que se está
  viendo, con punto y coma y BOM para que el Excel en castellano lo abra bien.
