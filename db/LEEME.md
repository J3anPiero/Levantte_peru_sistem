# La base de datos de GAUDI

Una sola base, `gaudi`, con tres esquemas: uno por sistema.

| Esquema | Sistema | Tablas | Quién lo gobierna |
| --- | --- | --- | --- |
| `public` | Tienda e-commerce | 17 | **Prisma**, con migraciones en `prisma/migrations/` |
| `facturacion` | Facturación electrónica SUNAT | 13 | Estos scripts SQL |
| `panel` | Panel de administración (web y Android) | 9 + 1 vista | Estos scripts SQL |

Son tres esquemas y no tres bases por una razón concreta: una consulta puede
cruzar un pedido de la tienda con su comprobante y con quién lo despachó, y la
copia de seguridad es una sola. El precio es que no están aislados entre sí;
si algún día la facturación se muda a su propio servicio, `facturacion` se
lleva entero y sin tocar nada, porque no tiene ni una clave foránea hacia
`public`.

## Ponerla en marcha

Desde pgAdmin 4: botón derecho sobre la base `gaudi` → *Query Tool* → abrir
cada archivo con el icono de carpeta y ejecutarlo con **F5**, en orden.

Desde la línea de órdenes:

```powershell
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d gaudi -f db\01-facturacion.sql
```

```powershell
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d gaudi -f db\02-panel.sql
```

```powershell
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d gaudi -f db\03-datos-de-prueba.sql
```

| Archivo | Qué hace |
| --- | --- |
| `01-facturacion.sql` | El esquema fiscal. Idempotente. |
| `02-panel.sql` | Usuarios, roles, bitácora y sincronización del móvil. Idempotente; incluye el catálogo de permisos, que es estructura y no datos. |
| `03-datos-de-prueba.sql` | Datos de demostración. Se puede repetir: vacía las tablas con `TRUNCATE` antes de volver a llenarlas, y se detiene si encuentra una empresa o un usuario que no sean los de prueba. |

La tienda no se toca: `public` la sigue administrando Prisma con `npx prisma
migrate deploy`. Los tres esquemas conviven porque Prisma solo mira el de su
cadena de conexión (`?schema=public`).

> **Cuidado con `prisma migrate reset`.** Comprobar su alcance antes de
> ejecutarlo: si llega a soltar la base entera, se lleva `facturacion` y
> `panel` por delante, y esos no los recrea ninguna migración de Prisma. Se
> recuperan volviendo a pasar estos tres scripts.

## Lo que hay dentro

### `facturacion`

Implementa el modelo de
[`docs/arquitectura-facturacion-electronica.md`](../docs/arquitectura-facturacion-electronica.md),
sección 2.

```
empresas ──┬── sucursales
           ├── certificados          (uno activo como mucho, por indice parcial)
           ├── series                (correlativo por serie y tipo de documento)
           ├── clientes
           └── comprobantes ──┬── comprobante_items
                              ├── comprobante_cuotas
                              ├── comprobantes_relacionados
                              └── comprobante_eventos
               resumenes ───── resumen_items
               envios_sunat   (la bandeja de salida con sus reintentos)
```

Lo que no se ve en el diagrama y es lo que de verdad importa:

- **`siguiente_correlativo(empresa, tipo, serie)`** bloquea la fila de la serie
  con `for update` y devuelve el número siguiente. Hay que llamarla dentro de
  la misma transacción que inserta el comprobante: si esa transacción se
  deshace, el número vuelve atrás y no queda ningún salto. SUNAT no admite
  saltos, y por eso no sirve una `SEQUENCE`, que no es transaccional.
- **`tg_comprobante_inmutable`** impide cambiar importe, correlativo, serie,
  fecha, cliente o hash de un comprobante que ya está aceptado, rechazado o
  anulado. Sí deja moverle el estado y añadirle el PDF o el CDR, que llegan
  después.
- **`tg_comprobante_no_se_borra`** deja borrar solo los borradores.
- **La regla de los S/ 700** es un `CHECK` de la tabla, no una comprobación del
  código: una boleta por encima de ese importe exige cliente identificado,
  pase lo que pase en la capa de aplicación.
- **`numero_completo`** (`F001-00000123`) es una columna generada por la base,
  para que no haya dos formas de componerla en el código.
- **`comprobante_items.valor_unitario` tiene diez decimales.** El catálogo
  guarda precios con IGV incluido y el valor sin IGV casi nunca cierra a dos:
  `32.90 / 1.18 = 27.8813559322…`. Redondear ahí produce diferencias de
  céntimos, y ese céntimo es lo que SUNAT observa.

### `panel`

```
roles ── rol_permisos ── permisos        (17 permisos, 3 roles del sistema)
usuarios ──┬── sesiones
           ├── bitacora                   (solo escritura, por trigger)
           └── dispositivos ──┬── sincronizaciones
                              └── acciones_pendientes
```

Existe porque hoy no hay nada: a `/admin` se entra por la URL y
[`src/app/admin/acciones.ts`](../src/app/admin/acciones.ts) lo dice en su
encabezado — *«necesitan comprobar que quien llama es un usuario del panel;
hoy no hay a quién preguntárselo»*.

`dispositivos`, `sincronizaciones` y `acciones_pendientes` son la mitad de
servidor que le falta al panel Android de `admin-android/`, que hoy solo lee.
`acciones_pendientes` lleva una `clave_idempotencia` por acción: sin ella, un
ajuste de stock que se reintenta porque se cortó la respuesta se aplicaría dos
veces.

## Los datos de prueba

**Todo es ficticio.** Los RUC llevan su dígito verificador correcto —módulo 11,
como lo calcula SUNAT— para que pasen las validaciones, pero no pertenecen a
ninguna empresa real.

- **Emisor**: GAUDI REPUESTOS S.A.C., RUC `20601234565`, en modo `BETA`.
- **Series**: `F001`/`B001` para la web, `F002`/`B002` para mostrador, `FC01`
  y `BC01` para notas de crédito, `FD01` para notas de débito.
- **Siete comprobantes** generados desde los seis pedidos que ya había en
  `public.pedidos`: tres facturas, tres boletas y una nota de crédito que
  anula la factura del pedido cancelado.
- **Tres usuarios del panel**, contraseña `gaudi2026`, los tres con
  `debe_cambiar` en true. Son de desarrollo:

  | Correo | Rol |
  | --- | --- |
  | `jeane@gaudi.pe` | administrador |
  | `ventas@gaudi.pe` | vendedor |
  | `almacen@gaudi.pe` | almacenero |

- **Un dispositivo**: el ZTE Blade V60 donde corre el panel Android, con su
  historial de sincronización y un ajuste de stock hecho sin cobertura.

**No hay certificado digital, y es deliberado.** Sin él no se puede firmar ni
emitir, que es exactamente lo que debe pasar mientras no se cargue uno de
verdad. Un certificado de mentira marcado como activo le haría creer al sistema
que puede firmar.

## El céntimo, y cómo se reparte

El caso que anticipaba la sección 6 del documento de arquitectura apareció en
cuanto se generaron los comprobantes. El pedido `LP-2026-004871` lleva S/
161.80 de descuento: la tienda lo calcula sobre precios **con** IGV incluido y
cobra S/ 675.20, mientras el comprobante declara valores **sin** IGV línea a
línea. Sumando el detalle directamente salían S/ 675.19.

Un céntimo, y no es cosmético: el importe declarado tiene que ser el cobrado, y
SUNAT compara la suma del detalle contra el total de la cabecera. Tampoco se
arregla forzando el total, porque eso solo mueve el descuadre al detalle.

El reparto que usa `03-datos-de-prueba.sql` lo resuelve en tres pasos:

1. Del importe cobrado se derivan base e IGV **una sola vez**:
   `base = redondear(total / 1.18)` e `igv = total − base`. Así base + IGV da el
   total exacto por construcción.
2. Esa base se reparte entre las líneas en proporción a lo que pesa cada una.
   Cada línea toma su parte truncada al céntimo, y **los céntimos sobrantes van
   a las líneas con mayor resto decimal** (reparto por restos mayores).
3. El IGV se reparte igual, en proporción a la base ya asignada.

El descuento de cada línea sale por diferencia, de modo que se mantiene la
identidad que el detalle declara:
`valor_venta = cantidad × valor unitario − descuento`.

Resultado sobre los seis comprobantes, comprobado:

| | |
| --- | --- |
| Comprobantes cuyo total coincide con el del pedido | 6 de 6 |
| Comprobantes donde la suma de las líneas es la cabecera | 6 de 6 |
| Líneas que rompen la identidad del `valor_venta` | 0 de 11 |
| Líneas cuyo IGV se desvía más de un céntimo del 18 % | 0 de 11 |

El desvío de un céntimo aparece en dos líneas de `F001-00000003` y es
inevitable: es el precio de que la suma cuadre, y entra dentro de la tolerancia
por línea que admite SUNAT. Lo que no admite —que el detalle no sume la
cabecera— ya no ocurre.

**El motor tributario de la aplicación tiene que hacer exactamente esto.** Está
escrito en SQL porque esta carga genera comprobantes y no puede generarlos mal,
pero el reparto es responsabilidad del motor, no de la base.

## Una cosa que la carga dejó a la vista

**Ninguno de los seis pedidos tiene RUC.**
`public.pedidos.customerDoc` está vacío en los seis, incluidos los tres de tipo
factura. Una factura sin RUC no existe, así que los scripts les asignaron uno
ficticio para poder generar la demostración. Mientras el formulario de la
tienda no pida el RUC al elegir factura, ninguna de esas ventas se puede
facturar de verdad.

## Verlo en pgAdmin 4

`pgAdmin 4` está en `C:\Program Files\PostgreSQL\18\pgAdmin 4`. Una vez
conectado al servidor local:

```
Servers → PostgreSQL 18 → Databases → gaudi → Schemas
```

Ahí aparecen los tres. Para mirar los comprobantes con su pedido al lado:

```sql
SELECT c.numero_completo, c.estado, c.importe_total,
       p.number AS pedido, p.status AS estado_del_pedido
  FROM facturacion.comprobantes c
  LEFT JOIN public.pedidos p ON p.id = c.pedido_id
 ORDER BY c.numero_completo;
```

## Lo que falta antes de facturar de verdad

1. Un certificado digital y las credenciales SOL, cifradas antes de guardarlas.
2. El RUC, la razón social y el domicilio fiscal reales. Hoy
   [`src/lib/site.ts`](../src/lib/site.ts) todavía dice `[RUC]`.
3. Que el formulario de la tienda pida el RUC cuando el cliente elige factura.
4. El motor tributario y el de UBL, con sus firmas. Son los pasos 2 y 3 del
   orden de construcción de la sección 7 del documento.
5. Enganchar la autenticación del panel a estas tablas: hoy existen los
   usuarios, pero `/admin` todavía no se los pide a nadie.
