-- =============================================================================
--  GAUDI · datos de prueba para «facturacion» y «panel»
-- =============================================================================
--
--      psql -U postgres -d gaudi -f db/03-datos-de-prueba.sql
--
--  TODO LO QUE HAY AQUÍ ES FICTICIO. El RUC del emisor, los de los clientes y
--  las contraseñas están inventados. Los RUC llevan el dígito verificador
--  correcto —módulo 11, como lo calcula SUNAT— para que pasen las validaciones
--  del sistema, pero no pertenecen a ninguna empresa real.
--
--  NO HAY CERTIFICADO DIGITAL, y es deliberado. Sin él no se puede firmar ni
--  emitir nada, que es exactamente lo que debe ocurrir mientras no se cargue
--  uno de verdad. Un certificado de mentira marcado como `activo` haría creer
--  al sistema que puede firmar.
--
--  Los comprobantes se generan a partir de los pedidos que ya están en
--  `public.pedidos`, de modo que la demostración cuadra con la tienda: el
--  mismo cliente, el mismo importe, las mismas líneas.
--
--  Se puede volver a ejecutar: empieza borrando lo que él mismo creó.
-- =============================================================================

set search_path to facturacion, public;

begin;

-- -----------------------------------------------------------------------------
--  0. Limpieza de una ejecución anterior
-- -----------------------------------------------------------------------------
--
--  Se usa TRUNCATE y no DELETE, y conviene entender por qué.
--
--  El esquema defiende los comprobantes con dos triggers de fila: uno impide
--  cambiar el importe de uno ya aceptado y otro impide borrarlo. Son
--  correctos y no se tocan. Pero una carga de datos de prueba tiene que poder
--  rehacerse, y con esos triggers puestos un DELETE no pasa.
--
--  TRUNCATE no dispara triggers de fila. No es un rodeo para saltarse la
--  protección: es una orden distinta, que exige su propio permiso, que no se
--  escribe por descuido y que vacía la tabla entera de una vez. Nadie borra
--  un comprobante «sin querer» con un TRUNCATE.
--
--  Aun así, antes de vaciar nada se comprueba que aquí dentro solo hay datos
--  de prueba. Si aparece una empresa que no es la ficticia, el script se
--  detiene en vez de llevarse por delante facturación de verdad.

do $$
declare v_ajenas integer;
begin
  select count(*) into v_ajenas
    from facturacion.empresas where ruc <> '20601234565';

  if v_ajenas > 0 then
    raise exception
      'Hay % empresa(s) que no son la de prueba en facturacion.empresas. Este script vacia el esquema entero y no va a ejecutarse sobre datos reales.',
      v_ajenas;
  end if;
end $$;

truncate table
  facturacion.empresas,
  facturacion.sucursales,
  facturacion.certificados,
  facturacion.series,
  facturacion.clientes,
  facturacion.comprobantes,
  facturacion.comprobante_items,
  facturacion.comprobante_cuotas,
  facturacion.comprobantes_relacionados,
  facturacion.resumenes,
  facturacion.resumen_items,
  facturacion.envios_sunat,
  facturacion.comprobante_eventos
  restart identity cascade;


-- -----------------------------------------------------------------------------
--  1. El emisor
-- -----------------------------------------------------------------------------

insert into empresas (
  ruc, razon_social, nombre_comercial,
  domicilio_fiscal, ubigeo, distrito, provincia, departamento,
  usuario_sol, clave_sol_cifrada, modo
) values (
  '20601234565',
  'GAUDI REPUESTOS S.A.C.',
  'GAUDI',
  'Av. Ejercito 710, Yanahuara',
  '040129',                       -- Yanahuara, Arequipa, Arequipa
  'Yanahuara', 'Arequipa', 'Arequipa',
  'MODDATOS',                     -- el usuario que SUNAT da para el entorno de pruebas
  -- Marcador, no una credencial. La columna es bytea y no admite nulo a
  -- propósito: obliga a poner algo y a que ese algo se note.
  convert_to('SIN CONFIGURAR - ver db/LEEME.md', 'UTF8'),
  'BETA'
);

insert into sucursales (empresa_id, codigo, nombre, direccion, ubigeo)
select id, '0000', 'Local y almacen Yanahuara', 'Av. Ejercito 710, Yanahuara', '040129'
  from empresas where ruc = '20601234565';


-- -----------------------------------------------------------------------------
--  2. Series
-- -----------------------------------------------------------------------------
--  Una serie por punto de emisión, como recomienda el documento: dos cajas
--  distintas nunca tocan la misma fila y el bloqueo del correlativo deja de
--  ser un cuello de botella.

insert into series (empresa_id, sucursal_id, caja, tipo_documento, serie)
select e.id, s.id, c.caja, c.tipo, c.serie
  from empresas e
  join sucursales s on s.empresa_id = e.id and s.codigo = '0000'
  join (values
    ('WEB',     '01'::char(2), 'F001'::char(4)),   -- facturas de la tienda
    ('WEB',     '03',          'B001'),            -- boletas de la tienda
    ('CAJA-01', '01',          'F002'),            -- facturas de mostrador
    ('CAJA-01', '03',          'B002'),            -- boletas de mostrador
    ('WEB',     '07',          'FC01'),            -- notas de credito de factura
    ('WEB',     '07',          'BC01'),            -- notas de credito de boleta
    ('WEB',     '08',          'FD01')             -- notas de debito de factura
  ) as c(caja, tipo, serie) on true
 where e.ruc = '20601234565';


-- -----------------------------------------------------------------------------
--  3. Clientes
-- -----------------------------------------------------------------------------
--  Los pedidos de `public.pedidos` no traen documento: `customerDoc` está
--  vacío en los seis. Para una boleta por debajo de S/ 700 eso es legal, pero
--  una factura SIN RUC no existe, así que aquí se les asigna uno ficticio.
--
--  Es, por sí mismo, un hallazgo: el formulario de la tienda no pide el RUC
--  cuando el cliente elige factura. Mientras no lo pida, ninguna de esas
--  ventas se puede facturar.

insert into clientes (empresa_id, tipo_doc, numero_doc, razon_social, direccion, email)
select e.id, c.tipo_doc, c.numero_doc, c.razon_social, c.direccion, c.email
  from empresas e
  join (values
    ('6'::char(1), '20514785237', 'AUTOPARTES NORTE E.I.R.L.',  'Av. Parra 455, Arequipa',      'compras@autopartesnorte.pe'),
    ('6',          '20609874121', 'TALLER RODRIGUEZ S.A.C.',    'Calle Mercaderes 120, Cercado','taller@rodriguez.pe'),
    ('6',          '10425879630', 'MENDOZA QUISPE CARLOS ALBERTO', 'Urb. La Marina D-4, Cayma', 'carlos.mendoza@correo.pe'),
    ('1',          '45872136',    'MARIA TORRES VARGAS',        null, null),
    ('1',          '41203658',    'LUIS PAREDES CHOQUE',        null, null),
    ('1',          '72458013',    'ANDREA QUISPE MAMANI',       null, null)
  ) as c(tipo_doc, numero_doc, razon_social, direccion, email) on true
 where e.ruc = '20601234565';


-- -----------------------------------------------------------------------------
--  4. Comprobantes, a partir de los pedidos de la tienda
-- -----------------------------------------------------------------------------
--  Las cabeceras entran con los totales en cero y se rellenan en el paso 6,
--  sumando las líneas. Es la regla que el documento subraya: los totales se
--  calculan sumando el detalle, nunca re-derivando desde el importe bruto.
--  Hacerlo al revés produce diferencias de uno o dos céntimos, y ese céntimo
--  es justo lo que SUNAT observa.

create temporary table _mapa (
  numero_pedido text primary key,
  tipo_doc      char(2),
  serie         char(4),
  doc_tipo      char(1),
  doc_numero    text,
  estado        facturacion.estado_comprobante
) on commit drop;

insert into _mapa values
  ('LP-2026-004866', '01', 'F001', '6', '20514785237', 'ACEPTADO'),
  ('LP-2026-004867', '03', 'B001', '1', '45872136',    'ACEPTADO'),
  ('LP-2026-004868', '03', 'B001', '1', '41203658',    'ACEPTADO'),
  ('LP-2026-004869', '03', 'B001', '1', '72458013',    'ACEPTADO'),
  ('LP-2026-004870', '01', 'F001', '6', '20609874121', 'EN_COLA'),
  ('LP-2026-004871', '01', 'F001', '6', '10425879630', 'ACEPTADO');

insert into comprobantes (
  empresa_id, sucursal_id, serie_id,
  tipo_documento, serie, correlativo,
  fecha_emision, hora_emision, moneda,
  cliente_id, cliente_snapshot,
  importe_total, monto_en_letras,
  forma_pago, estado, pedido_id,
  xml_hash_sha256, qr_texto, creado_en
)
select
  e.id, suc.id, ser.id,
  m.tipo_doc, m.serie,
  -- Correlativos consecutivos por serie, en orden de pedido. Aquí se escriben
  -- a mano porque es una carga; en marcha los entrega siguiente_correlativo().
  row_number() over (partition by m.serie order by p.number),
  p."createdAt"::date,
  p."createdAt"::time,
  'PEN',
  cl.id,
  jsonb_build_object(
    'tipo_doc',     cl.tipo_doc,
    'numero_doc',   cl.numero_doc,
    'razon_social', cl.razon_social,
    'direccion',    cl.direccion
  ),
  0, 'PENDIENTE DE CALCULO',
  /*
   * Entran como PENDIENTE_FIRMA y no con su estado final, aunque el mapa de
   * arriba ya lo sepa. El motivo es el trigger `tg_comprobante_inmutable`:
   * un comprobante ACEPTADO no admite que se le cambie el importe, y aquí los
   * importes se calculan en el paso 6, después de insertar el detalle.
   *
   * Es el propio sistema negándose a que lo manipulen, y la forma correcta de
   * tratarlo no es desactivar el trigger sino recorrer el ciclo de verdad:
   * primero el documento con sus líneas, después su estado.
   */
  'Contado', 'PENDIENTE_FIRMA', p.id,
  -- Un sha256 verosímil del XML que se habría firmado. No es el hash de nada
  -- real: sin certificado no hay XML firmado que resumir.
  encode(sha256(convert_to(p.number || m.serie, 'UTF8')), 'hex'),
  'https://ose.gaudi.pe/cpe/' || m.serie,
  p."createdAt"
from public.pedidos p
join _mapa m    on m.numero_pedido = p.number
join empresas e on e.ruc = '20601234565'
join sucursales suc on suc.empresa_id = e.id and suc.codigo = '0000'
join series ser on ser.empresa_id = e.id
               and ser.tipo_documento = m.tipo_doc
               and ser.serie = m.serie
join clientes cl on cl.empresa_id = e.id
                and cl.tipo_doc = m.doc_tipo
                and cl.numero_doc = m.doc_numero;

-- Las series quedan donde las dejó la carga, para que el siguiente comprobante
-- siga la cuenta en vez de chocar con el último.
update series s
   set correlativo = x.ultimo
  from (select serie, max(correlativo) as ultimo
          from comprobantes group by serie) x
 where s.serie = x.serie
   and s.empresa_id = (select id from empresas where ruc = '20601234565');


-- -----------------------------------------------------------------------------
--  5. El detalle
-- -----------------------------------------------------------------------------
--  Tres clases de línea, y cada una por un motivo:
--
--   a) Las piezas del pedido.
--   b) El flete, cuando lo hubo. Va como línea gravada y no como «otros
--      cargos»: el flete que se cobra al cliente integra la base imponible.
--   c) El descuento global del pedido, que se aplica como descuento sobre la
--      primera línea. En una implementación completa se reparte en proporción
--      entre todas; aquí se concentra para que la suma siga siendo exacta y se
--      vea de dónde sale.

-- a) Las piezas
insert into comprobante_items (
  comprobante_id, numero_orden, codigo_producto, descripcion, unidad_medida,
  cantidad, valor_unitario, precio_unitario,
  descuento_monto, valor_venta,
  tipo_afectacion, igv_base, igv_monto, total_item
)
select
  c.id,
  row_number() over (partition by c.id order by l.sku),
  l.sku,
  l.name,
  'NIU',
  l.qty,
  -- El catálogo guarda precios CON IGV. El valor unitario de UBL es sin IGV, y
  -- la división casi nunca cierra a dos decimales: 32.90 / 1.18 = 27.8813559322…
  -- De ahí los diez decimales de la columna.
  round(l."unitPrice" / 1.18, 10),
  l."unitPrice",
  0,
  round(l.qty * l."unitPrice" / 1.18, 2),
  '10',                                   -- catálogo 07: gravado, operación onerosa
  round(l.qty * l."unitPrice" / 1.18, 2),
  round(l.qty * l."unitPrice" / 1.18, 2) * 0.18,
  0                                        -- se cuadra abajo
from comprobantes c
join public.pedidos p on p.id = c.pedido_id
join public.lineas_de_pedido l on l."orderId" = p.id;

-- b) El flete
insert into comprobante_items (
  comprobante_id, numero_orden, descripcion, unidad_medida,
  cantidad, valor_unitario, precio_unitario,
  descuento_monto, valor_venta,
  tipo_afectacion, igv_base, igv_monto, total_item
)
select
  c.id,
  (select coalesce(max(numero_orden), 0) + 1
     from comprobante_items i where i.comprobante_id = c.id),
  'Envio a domicilio',
  'ZZ',                                    -- catálogo 03: servicio
  1,
  round(p.shipping / 1.18, 10),
  p.shipping,
  0,
  round(p.shipping / 1.18, 2),
  '10',
  round(p.shipping / 1.18, 2),
  round(p.shipping / 1.18, 2) * 0.18,
  0
from comprobantes c
join public.pedidos p on p.id = c.pedido_id
where p.shipping > 0;

-- c) El reparto exacto: descuento, base e IGV, al céntimo
--
--  El problema que resuelve este bloque.
--
--  La tienda calcula desde precios CON IGV incluido; el comprobante declara
--  valores SIN IGV, línea a línea. Las dos cuentas no coinciden sin más: para
--  el pedido LP-2026-004871, que lleva S/ 161.80 de descuento, la suma directa
--  de las líneas daba S/ 675.19 contra los S/ 675.20 que pagó el cliente.
--
--  Un céntimo, y no es cosmético: el importe declarado tiene que ser el
--  cobrado, y SUNAT compara la suma del detalle contra el total de la
--  cabecera. Tampoco se arregla forzando el total: eso solo mueve el
--  descuadre al detalle.
--
--  Lo que se hace es repartir por restos mayores, dos veces.
--
--   1. Del total bruto se derivan la base y el IGV del comprobante entero,
--      una sola vez:  base = redondear(total / 1.18), igv = total - base.
--      Así base + igv da el total exacto por construcción.
--   2. Esa base se reparte entre las líneas en proporción a lo que pesa cada
--      una. Cada línea se queda con su parte truncada al céntimo, y los
--      céntimos que sobran van a las líneas con mayor resto decimal.
--   3. El IGV se reparte igual, pero en proporción a la base ya asignada.
--
--  Con esto la suma de las líneas es el total, sin excepción y sin un
--  redondeo final que lo cuadre a la fuerza. El descuento de cada línea sale
--  por diferencia, de modo que se mantiene la identidad que el detalle
--  declara: valor_venta = cantidad × valor unitario − descuento.
--
--  El motor tributario de la aplicación tiene que hacer exactamente esto. Está
--  aquí en SQL porque esta carga genera comprobantes y no puede generarlos mal.

with objetivo as (
  -- Lo que hay que cuadrar: el importe que el cliente pagó.
  select c.id          as comprobante_id,
         p.total       as total_bruto,
         round(p.total / 1.18, 2)                     as base_total,
         p.total - round(p.total / 1.18, 2)           as igv_total
    from comprobantes c
    join public.pedidos p on p.id = c.pedido_id
   where c.tipo_documento in ('01','03')
),
pesos as (
  -- Cada línea pesa lo que vale con IGV, que es la proporción en que el
  -- cliente la pagó.
  select i.id, i.comprobante_id, i.numero_orden,
         round(i.cantidad * i.valor_unitario, 2)      as bruto_sin_igv,
         i.cantidad * i.precio_unitario               as peso,
         sum(i.cantidad * i.precio_unitario)
           over (partition by i.comprobante_id)       as peso_total
    from comprobante_items i
    join objetivo o on o.comprobante_id = i.comprobante_id
),

/* ---- primer reparto: la base ---- */
base_ideal as (
  select p.*, o.base_total,
         o.base_total * p.peso / p.peso_total as ideal
    from pesos p
    join objetivo o on o.comprobante_id = p.comprobante_id
),
base_piso as (
  select b.*,
         floor(b.ideal * 100) / 100                   as piso,
         b.ideal * 100 - floor(b.ideal * 100)         as resto
    from base_ideal b
),
base_repartida as (
  select bp.*,
         round((bp.base_total - sum(bp.piso) over (partition by bp.comprobante_id)) * 100)
           as centimos_sobrantes,
         -- El desempate por numero_orden hace el reparto reproducible: dos
         -- ejecuciones sobre los mismos datos dan el mismo comprobante.
         row_number() over (partition by bp.comprobante_id
                            order by bp.resto desc, bp.numero_orden)
           as turno
    from base_piso bp
),
base_final as (
  select id, comprobante_id, numero_orden, bruto_sin_igv,
         piso + case when turno <= centimos_sobrantes then 0.01 else 0 end as base
    from base_repartida
),

/* ---- segundo reparto: el IGV, sobre la base ya asignada ---- */
igv_ideal as (
  select f.*, o.igv_total,
         o.igv_total * f.base
           / nullif(sum(f.base) over (partition by f.comprobante_id), 0) as ideal
    from base_final f
    join objetivo o on o.comprobante_id = f.comprobante_id
),
igv_piso as (
  select g.*,
         floor(g.ideal * 100) / 100           as piso,
         g.ideal * 100 - floor(g.ideal * 100) as resto
    from igv_ideal g
),
igv_repartido as (
  select ip.*,
         round((ip.igv_total - sum(ip.piso) over (partition by ip.comprobante_id)) * 100)
           as centimos_sobrantes,
         row_number() over (partition by ip.comprobante_id
                            order by ip.resto desc, ip.numero_orden)
           as turno
    from igv_piso ip
),
reparto as (
  select id, comprobante_id, bruto_sin_igv, base,
         piso + case when turno <= centimos_sobrantes then 0.01 else 0 end as igv
    from igv_repartido
)
update comprobante_items i
   set descuento_monto = r.bruto_sin_igv - r.base,
       valor_venta     = r.base,
       igv_base        = r.base,
       igv_monto       = r.igv,
       total_item      = r.base + r.igv
  from reparto r
 where i.id = r.id;


-- -----------------------------------------------------------------------------
--  6. Los totales de cabecera, sumando el detalle
-- -----------------------------------------------------------------------------

update comprobantes c
   set total_gravadas   = t.base,
       total_igv        = t.igv,
       total_descuentos = t.descuento,
       importe_total    = t.total
  from (select comprobante_id,
               sum(igv_base)        as base,
               sum(igv_monto)       as igv,
               sum(descuento_monto) as descuento,
               sum(total_item)      as total
          from comprobante_items group by comprobante_id) t
 where c.id = t.comprobante_id;

-- El importe en letras. Se escribe desde la aplicación en marcha —el motor
-- tributario ya lo calcula—; aquí se rellena a partir del total que acaba de
-- quedar, para no dejar la columna con el marcador puesto arriba.
update comprobantes
   set monto_en_letras = 'SON: ' ||
       trim(to_char(trunc(importe_total), '999G999G999')) || ' CON ' ||
       lpad(((importe_total - trunc(importe_total)) * 100)::integer::text, 2, '0') ||
       '/100 SOLES';


-- Y ahora sí, el estado que a cada uno le corresponde. A partir de aquí los
-- que quedan en ACEPTADO ya no admiten cambios de fondo.
update comprobantes c
   set estado = m.estado
  from public.pedidos p
  join _mapa m on m.numero_pedido = p.number
 where c.pedido_id = p.id;


-- -----------------------------------------------------------------------------
--  7. Una nota de crédito
-- -----------------------------------------------------------------------------
--  El pedido LP-2026-004866 está cancelado en la tienda, y su factura ya fue
--  aceptada. Esa factura no se borra ni se corrige: se anula emitiendo una
--  nota de crédito que la deja sin efecto. Es el caso que más se malentiende,
--  y por eso está en los datos de prueba.

insert into comprobantes (
  empresa_id, sucursal_id, serie_id,
  tipo_documento, serie, correlativo,
  fecha_emision, hora_emision, moneda,
  cliente_id, cliente_snapshot,
  total_gravadas, total_igv, importe_total, monto_en_letras,
  motivo_nota_codigo, motivo_nota_sustento,
  estado, pedido_id, xml_hash_sha256
)
select
  f.empresa_id, f.sucursal_id, ser.id,
  '07', 'FC01', 1,
  f.fecha_emision + 1, f.hora_emision, f.moneda,
  f.cliente_id, f.cliente_snapshot,
  f.total_gravadas, f.total_igv, f.importe_total,
  f.monto_en_letras,
  '01',                                    -- catálogo 09: anulación de la operación
  'Anulacion de la operacion: el cliente desistio de la compra.',
  'ACEPTADO', f.pedido_id,
  encode(sha256(convert_to('NC' || f.numero_completo, 'UTF8')), 'hex')
from comprobantes f
join series ser on ser.empresa_id = f.empresa_id
              and ser.tipo_documento = '07' and ser.serie = 'FC01'
where f.pedido_id = (select id from public.pedidos where number = 'LP-2026-004866')
  and f.tipo_documento = '01';

update series set correlativo = 1
 where serie = 'FC01'
   and empresa_id = (select id from empresas where ruc = '20601234565');

-- El enlace con la factura que modifica. Sin esta fila la nota es inválida:
-- SUNAT exige saber qué documento se está afectando.
insert into comprobantes_relacionados
  (comprobante_id, tipo_documento, serie, correlativo, afectado_id)
select nc.id, f.tipo_documento, f.serie, f.correlativo, f.id
  from comprobantes nc
  join comprobantes f on f.pedido_id = nc.pedido_id and f.tipo_documento = '01'
 where nc.tipo_documento = '07';

-- Una línea de detalle: la nota anula el importe completo.
insert into comprobante_items (
  comprobante_id, numero_orden, descripcion, unidad_medida,
  cantidad, valor_unitario, precio_unitario,
  valor_venta, tipo_afectacion, igv_base, igv_monto, total_item
)
select nc.id, 1, 'Anulacion de la factura ' || f.numero_completo, 'ZZ',
       1, nc.total_gravadas, nc.importe_total,
       nc.total_gravadas, '10', nc.total_gravadas, nc.total_igv, nc.importe_total
  from comprobantes nc
  join comprobantes_relacionados r on r.comprobante_id = nc.id
  join comprobantes f on f.id = r.afectado_id
 where nc.tipo_documento = '07';


-- -----------------------------------------------------------------------------
--  8. Bitácora de estados y bandeja de envíos
-- -----------------------------------------------------------------------------

insert into comprobante_eventos (comprobante_id, estado_anterior, estado_nuevo, actor, detalle)
select id, null, 'PENDIENTE_FIRMA', 'sistema:carga-inicial',
       jsonb_build_object('origen', 'db/03-datos-de-prueba.sql')
  from comprobantes;

insert into comprobante_eventos (comprobante_id, estado_anterior, estado_nuevo, actor, detalle)
select id, 'PENDIENTE_FIRMA', estado, 'sistema:worker-envio',
       jsonb_build_object('nota', 'Estado final de la carga de prueba')
  from comprobantes where estado <> 'PENDIENTE_FIRMA';

-- Lo aceptado quedó con su envío resuelto; lo que sigue EN_COLA, pendiente y
-- con un intento fallido, para que el índice parcial de la bandeja tenga algo
-- que encontrar.
insert into envios_sunat
  (empresa_id, comprobante_id, operacion, estado, intentos,
   proximo_intento, ultimo_error, ultimo_error_codigo)
select empresa_id, id, 'sendBill',
       case when estado = 'ACEPTADO' then 'EXITO'::estado_envio else 'FALLIDO' end,
       case when estado = 'ACEPTADO' then 1 else 3 end,
       -- El reintento con espera creciente: tras tres intentos, media hora.
       case when estado = 'ACEPTADO' then now() else now() + interval '30 minutes' end,
       case when estado = 'ACEPTADO' then null
            else 'HTTP 500 desde el servicio de SUNAT. Reintento programado.' end,
       case when estado = 'ACEPTADO' then null else 'HTTP_500' end
  from comprobantes;


-- -----------------------------------------------------------------------------
--  9. El panel: usuarios, aparatos y bitácora
-- -----------------------------------------------------------------------------

set search_path to panel, public;

/*
 * Mismo motivo que arriba, y además uno propio: `bitacora.usuario_id` se pone
 * a nulo cuando se borra su usuario, y eso es un UPDATE sobre la bitácora,
 * que el trigger `tg_bitacora_solo_escritura` tampoco admite. Es coherente
 * —una bitácora que se deja editar no prueba nada—, así que se vacía con
 * TRUNCATE en vez de pelearse con ella.
 *
 * Y la misma precaución: si hay usuarios que no son los tres de prueba, el
 * script se detiene.
 */
do $$
declare v_ajenos integer;
begin
  select count(*) into v_ajenos
    from panel.usuarios where email not like '%@gaudi.pe';

  if v_ajenos > 0 then
    raise exception
      'Hay % usuario(s) del panel que no son de prueba. Este script vacia las tablas de usuarios y bitacora, y no va a ejecutarse sobre datos reales.',
      v_ajenos;
  end if;
end $$;

truncate table
  panel.usuarios,
  panel.sesiones,
  panel.bitacora,
  panel.dispositivos,
  panel.sincronizaciones,
  panel.acciones_pendientes
  restart identity cascade;

/*
 * Contraseña de los tres: «gaudi2026». PBKDF2-SHA512 con 150 000 iteraciones
 * y sal por usuario, igual que las cuentas de cliente de la tienda.
 *
 * Es una contraseña de prueba en un entorno de desarrollo y está escrita aquí
 * para que puedas entrar. `debe_cambiar` está en true en los tres: la primera
 * pantalla que verán al autenticarse de verdad es la de cambiarla.
 */
insert into usuarios (email, nombres, apellidos, password_hash, salt, rol_id, debe_cambiar, telefono)
select c.email, c.nombres, c.apellidos, c.hash, c.salt, r.id, true, c.telefono
  from (values
    ('jeane@gaudi.pe',    'Jeane',  'Govera',  'administrador',
     '3303a4cd462c6e1d3868f25e6506e1dd9f56d143ed4252a67e7fe58786ca0dff615e3eee24e42faac9ddf0db8cbe3ed9caf0ec0815618f9d43fb97a3de2d077b',
     '3b258777841c5fecce1aa26811e0b6e1', '959 000 001'),
    ('ventas@gaudi.pe',   'Rosa',   'Challco', 'vendedor',
     '55ba156825c71b27629d9dde5b397c7cf04aedff68aa33fd80722450e7a425b13b87a4335b7ed93505979344ff8098ea59f5d39f449e009ef9fdf2db47baa74a',
     '7e91c4a2d8b36f0591ca7e2b4d8f0a63', '959 000 002'),
    ('almacen@gaudi.pe',  'Victor', 'Huaman',  'almacenero',
     '194b97fdc267cb8f85e88c4e6a8be9d8afcf1801b7414700a2b2fddb72e8628acafeb6708a13f0fc74f6cf4d4bd3a8d7f8cf01f262e9eeab29a13e577a4c28e0',
     'c05e3b81f7a2d49603be5c1a8f2d7b04', '959 000 003')
  ) as c(email, nombres, apellidos, rol_codigo, hash, salt, telefono)
  join roles r on r.codigo = c.rol_codigo;


-- El aparato de pruebas: el ZTE donde corre el panel Android.
insert into dispositivos
  (usuario_id, instalacion_id, nombre, modelo, version_android, version_app, token_hash)
select u.id,
       'inst-zte-0001-demostracion',
       'ZTE Blade V60 Design',
       'Z2350', '13', '0.1-maqueta',
       encode(sha256(convert_to('token-de-prueba-no-sirve-para-entrar', 'UTF8')), 'hex')
  from usuarios u where u.email = 'almacen@gaudi.pe';

insert into sincronizaciones
  (dispositivo_id, direccion, conjunto, desde, hasta, filas_enviadas, filas_aplicadas, duracion_ms)
select d.id, 'bajada', c.conjunto, now() - interval '1 day', now() - interval '20 minutes',
       c.filas, c.filas, c.ms
  from dispositivos d
  join (values
    ('catalogo', 197, 1840),
    ('pedidos',    6,  210),
    ('movimientos', 14, 95)
  ) as c(conjunto, filas, ms) on true;

-- Un ajuste de stock hecho sin cobertura y subido después.
insert into acciones_pendientes
  (dispositivo_id, clave_idempotencia, accion, recurso_id, carga,
   ocurrido_en_aparato, aplicado_en, estado)
select d.id, 'a7f3c901-2e4b-4d8a-9c15-6b0e3f27d845',
       'stock.ajustar',
       (select id from public.productos order by sku limit 1),
       jsonb_build_object('delta', -2, 'motivo', 'Conteo en pasillo, sin senal'),
       now() - interval '3 hours', now() - interval '2 hours', 'aplicada'
  from dispositivos d limit 1;

insert into bitacora (usuario_id, usuario_email, accion, recurso, recurso_id, resultado, detalle, ip)
select u.id, u.email, b.accion, b.recurso, b.recurso_id, b.resultado, b.detalle, b.ip::inet
  from usuarios u
  join (values
    ('jeane@gaudi.pe',   'sesion.iniciar',       null,      null,              'ok',       'Acceso desde el panel web',            '192.168.1.14'),
    ('almacen@gaudi.pe', 'stock.ajustar',        'producto', null,             'ok',       'Conteo de pasillo desde el movil',     '192.168.1.37'),
    ('ventas@gaudi.pe',  'pedido.avanzar',       'pedido',  'LP-2026-004871',  'ok',       'pagado -> preparando',                 '192.168.1.22'),
    ('ventas@gaudi.pe',  'precio.fijar',         'producto', null,             'denegado', 'El rol vendedor no tiene precio.fijar','192.168.1.22')
  ) as b(email, accion, recurso, recurso_id, resultado, detalle, ip) on b.email = u.email;

commit;
