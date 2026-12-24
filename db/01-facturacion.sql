-- =============================================================================
--  GAUDI · esquema «facturacion»
--  Facturación electrónica SUNAT (UBL 2.1)
-- =============================================================================
--
--  Implementa el modelo de docs/arquitectura-facturacion-electronica.md, §2.
--  Se ejecuta tal cual desde el Query Tool de pgAdmin 4, conectado a la base
--  `gaudi`, o desde la línea de órdenes:
--
--      psql -U postgres -d gaudi -f db/01-facturacion.sql
--
--  Es idempotente mientras no se hayan creado las tablas: todo lleva
--  `if not exists`. Para rehacerlo desde cero, `drop schema facturacion
--  cascade;` primero —y antes de eso, leer el aviso sobre inmutabilidad del
--  final de este archivo—.
--
--  POR QUÉ ESTE ESQUEMA NO LO GOBIERNA PRISMA
--  ------------------------------------------
--  Las tablas de la tienda viven en `public` y las administra Prisma con sus
--  migraciones. Estas no. Dos motivos:
--
--  1. El documento de arquitectura sitúa la facturación en un microservicio
--     aparte (PHP, por las bibliotecas de firma XML y UBL que no existen con
--     la misma madurez en Node). Ese servicio es el dueño de estas tablas.
--  2. Aquí hay cosas que Prisma no sabe declarar: columnas generadas,
--     restricciones CHECK con expresiones, índices parciales y triggers. Son
--     justo las que impiden emitir un comprobante inválido, así que
--     renunciar a ellas para ganar un ORM sería el peor negocio posible.
--
--  Prisma mira solo el esquema de su cadena de conexión (`?schema=public`),
--  de modo que convive con este sin enterarse. La excepción es
--  `prisma migrate reset`: comprobar su alcance antes de ejecutarlo.
--
--  TRES REGLAS QUE ATRAVIESAN TODO EL ARCHIVO
--  ------------------------------------------
--  · Todo importe es NUMERIC, jamás float. Un céntimo de deriva binaria es un
--    comprobante observado por SUNAT.
--  · Todo identificador propio es uuid. La excepción es `comprobantes.pedido_id`,
--    que apunta a la tienda y allí los identificadores son texto (cuid).
--  · Lo que se declaró, declarado está. De ahí los snapshots y los triggers de
--    inmutabilidad del final.
-- =============================================================================

create schema if not exists facturacion;

-- gen_random_uuid() es parte del núcleo desde PostgreSQL 13, pero pgcrypto se
-- pide igual: el día que este esquema se restaure en un servidor más viejo, el
-- error aparece aquí y no a mitad de la primera inserción.
create extension if not exists pgcrypto;

set search_path to facturacion, public;


-- =============================================================================
--  1. EMISOR, SUCURSALES Y CERTIFICADOS
-- =============================================================================

create table if not exists empresas (
  id                 uuid primary key default gen_random_uuid(),

  -- Los cuatro prefijos que SUNAT asigna: 10 persona natural con negocio,
  -- 15 y 17 casos de sucesión y no domiciliados, 20 persona jurídica.
  ruc                char(11) not null unique
                     check (ruc ~ '^(10|15|17|20)[0-9]{9}$'),
  razon_social       text not null,
  nombre_comercial   text,

  domicilio_fiscal   text not null,
  ubigeo             char(6) not null check (ubigeo ~ '^[0-9]{6}$'),
  urbanizacion       text,
  distrito           text not null,
  provincia          text not null,
  departamento       text not null,

  usuario_sol        text not null,
  -- Cifrada, nunca en claro. Misma política que el VIN en la tienda
  -- (src/lib/cifrado.ts): la base no guarda secretos legibles.
  clave_sol_cifrada  bytea not null,

  modo               text not null default 'BETA'
                     check (modo in ('BETA','PRODUCCION')),

  -- OSE: Operador de Servicios Electrónicos, el intermediario privado que
  -- valida en lugar de SUNAT. Si está activo hace falta su dirección.
  ose_activo         boolean not null default false,
  ose_endpoint       text,

  creado_en          timestamptz not null default now(),

  constraint ose_con_endpoint
    check (not ose_activo or ose_endpoint is not null)
);

comment on table empresas is
  'El emisor. Normalmente una sola fila, pero la tabla admite varias para que un contador lleve más de un RUC sin montar otra instalación.';
comment on column empresas.modo is
  'BETA apunta al entorno de pruebas de SUNAT; PRODUCCION emite comprobantes con valor fiscal. Cambiarlo no es un detalle de configuración.';


create table if not exists sucursales (
  id          uuid primary key default gen_random_uuid(),
  empresa_id  uuid not null references empresas(id) on delete restrict,
  -- Código de establecimiento anexo tal como figura en la ficha RUC.
  codigo      text not null,
  nombre      text not null,
  direccion   text not null,
  ubigeo      char(6) not null check (ubigeo ~ '^[0-9]{6}$'),

  constraint sucursal_unica unique (empresa_id, codigo)
);


create table if not exists certificados (
  id             uuid primary key default gen_random_uuid(),
  empresa_id     uuid not null references empresas(id) on delete restrict,
  alias          text not null,

  -- El .pfx y su clave, cifrados con la llave maestra. Quien tenga acceso de
  -- lectura a esta tabla no debe poder firmar con ellos.
  pfx_cifrado    bytea not null,
  clave_cifrada  bytea not null,

  emisor         text not null,
  numero_serie   text not null,
  valido_desde   timestamptz not null,
  valido_hasta   timestamptz not null,
  activo         boolean not null default false,
  creado_en      timestamptz not null default now(),

  constraint certificado_vigencia_coherente check (valido_hasta > valido_desde)
);

-- Un solo certificado activo por empresa. Dos activos es un fallo silencioso:
-- la mitad de los comprobantes se firmaría con el que ya caducó.
create unique index if not exists certificados_un_activo
  on certificados (empresa_id) where activo;

comment on table certificados is
  'El certificado es la bomba de relojería del sistema: cuando vence no falla un poco, deja de emitirse todo. Hay que alertar a los 60, 30 y 7 días de valido_hasta.';


-- =============================================================================
--  2. SERIES Y CORRELATIVOS
-- =============================================================================

create table if not exists series (
  id              uuid primary key default gen_random_uuid(),
  empresa_id      uuid not null references empresas(id) on delete restrict,
  sucursal_id     uuid references sucursales(id),

  -- Una serie por caja. 'CAJA-01', 'CAJA-02', 'WEB'. SUNAT lo permite y es lo
  -- que evita que dos terminales se peleen por la misma fila al cobrar a la vez.
  caja            text,

  -- 01 factura · 03 boleta · 07 nota de crédito · 08 nota de débito
  tipo_documento  char(2) not null check (tipo_documento in ('01','03','07','08')),
  serie           char(4) not null,
  correlativo     integer not null default 0 check (correlativo >= 0),
  activa          boolean not null default true,

  constraint serie_unica unique (empresa_id, tipo_documento, serie),

  -- La letra inicial no es cosmética: SUNAT la valida. Las notas heredan la
  -- letra del documento que modifican (F… si afecta a una factura, B… si a una
  -- boleta), y por eso admiten las dos.
  constraint serie_prefijo check (
    (tipo_documento = '01'         and serie ~ '^F[0-9A-Z]{3}$') or
    (tipo_documento = '03'         and serie ~ '^B[0-9A-Z]{3}$') or
    (tipo_documento in ('07','08') and serie ~ '^[FB][0-9A-Z]{3}$')
  )
);

comment on column series.correlativo is
  'El último número entregado, no el siguiente. Arranca en 0 porque el primer comprobante de una serie es el 1.';


-- =============================================================================
--  3. CLIENTES
-- =============================================================================
--
--  No son los mismos que `public.clientes` de la tienda, y la diferencia
--  importa. Allí una persona es quien tiene cuenta y compra; aquí es a quien
--  se le emite un comprobante, que puede no tener cuenta —la mitad de las
--  boletas de mostrador— o ser una empresa que nunca entró a la web.

create table if not exists clientes (
  id            uuid primary key default gen_random_uuid(),
  empresa_id    uuid not null references empresas(id) on delete restrict,

  -- Catálogo 06 de SUNAT: 0 sin documento · 1 DNI · 4 carné de extranjería
  -- 6 RUC · 7 pasaporte · A cédula diplomática
  tipo_doc      char(1) not null check (tipo_doc in ('0','1','4','6','7','A')),
  numero_doc    text not null,
  razon_social  text not null,
  direccion     text,
  email         text,
  telefono      text,
  creado_en     timestamptz not null default now(),

  constraint cliente_unico unique (empresa_id, tipo_doc, numero_doc),
  constraint cliente_ruc check (tipo_doc <> '6' or numero_doc ~ '^[0-9]{11}$'),
  constraint cliente_dni check (tipo_doc <> '1' or numero_doc ~ '^[0-9]{8}$')
);


-- =============================================================================
--  4. COMPROBANTES
-- =============================================================================

do $$ begin
  create type estado_comprobante as enum (
    'BORRADOR',
    'PENDIENTE_FIRMA',
    'FIRMADO',
    'EN_COLA',
    'ENVIADO',
    'ACEPTADO',
    'ACEPTADO_CON_OBSERVACIONES',
    'RECHAZADO',
    'BAJA_PENDIENTE',
    'ANULADO'
  );
exception when duplicate_object then null; end $$;


create table if not exists comprobantes (
  id                 uuid primary key default gen_random_uuid(),
  empresa_id         uuid not null references empresas(id) on delete restrict,
  sucursal_id        uuid references sucursales(id),
  serie_id           uuid not null references series(id),

  tipo_documento     char(2) not null
                     check (tipo_documento in ('01','03','07','08')),
  serie              char(4) not null,

  /*
   * Nulo mientras es BORRADOR, y solo entonces.
   *
   * El documento de arquitectura dice las dos cosas: que el correlativo es
   * `not null`, y que «BORRADOR no tiene correlativo» porque un carrito
   * abandonado no puede quemar un número. Las dos no caben a la vez. Manda la
   * segunda, que es la regla fiscal: el número se asigna en la misma
   * transacción que crea el documento definitivo, así que nunca hay un número
   * reservado sin documento, y por tanto nunca hay saltos.
   */
  correlativo        integer check (correlativo > 0),

  -- "F001-00000123": como lo nombran SUNAT, el cliente y el contador. Generada
  -- por la base para que no haya dos formas de escribirlo en la aplicación.
  numero_completo    text generated always as
                     (serie || '-' || lpad(correlativo::text, 8, '0')) stored,

  fecha_emision      date not null,
  hora_emision       time not null,
  fecha_vencimiento  date,
  moneda             char(3) not null default 'PEN',
  tipo_operacion     char(4) not null default '0101',   -- catálogo 51

  cliente_id         uuid not null references clientes(id),

  /*
   * Copia congelada del cliente en el momento de emitir. Si mañana corrige su
   * dirección, el comprobante ya emitido NO cambia: lo que se declaró es lo
   * que se declaró. Es jsonb y no columnas sueltas porque lo que se congela
   * es el documento entero, no una selección que habría que ampliar cada vez
   * que SUNAT pide un campo más.
   */
  cliente_snapshot   jsonb not null,

  total_gravadas     numeric(14,2) not null default 0,
  total_exoneradas   numeric(14,2) not null default 0,
  total_inafectas    numeric(14,2) not null default 0,
  total_gratuitas    numeric(14,2) not null default 0,
  total_exportacion  numeric(14,2) not null default 0,
  total_descuentos   numeric(14,2) not null default 0,
  total_igv          numeric(14,2) not null default 0,
  total_isc          numeric(14,2) not null default 0,
  total_icbper       numeric(14,2) not null default 0,
  total_otros_cargos numeric(14,2) not null default 0,
  importe_total      numeric(14,2) not null check (importe_total >= 0),
  monto_en_letras    text not null,

  forma_pago         text not null default 'Contado'
                     check (forma_pago in ('Contado','Credito')),
  monto_pendiente    numeric(14,2),

  motivo_nota_codigo    char(2),      -- catálogo 09 (crédito) / 10 (débito)
  motivo_nota_sustento  text,

  estado             estado_comprobante not null default 'BORRADOR',

  xml_firmado_uri    text,
  xml_hash_sha256    char(64),
  -- ds:DigestValue. Obligatorio en la representación impresa, así que no es un
  -- dato interno de la firma: hay que conservarlo.
  digest_value       text,
  cdr_uri            text,
  pdf_uri            text,
  qr_texto           text,

  sunat_codigo       text,
  sunat_descripcion  text,
  sunat_notas        jsonb,           -- observaciones, códigos 4000 en adelante
  ticket             text,            -- solo resúmenes y bajas

  enviado_en         timestamptz,
  resuelto_en        timestamptz,

  /*
   * El pedido de la tienda, si lo hubo. Es `text` y no `uuid`: en `public` los
   * identificadores los genera Prisma con cuid(), que es una cadena como
   * "cm4x8k2p00001abcd". El documento de arquitectura lo declaraba uuid y
   * nunca habría casado con una sola fila.
   *
   * Sin clave foránea a propósito. La facturación está pensada para poder
   * mudarse a su propio servicio —y a su propia base— sin tocar el esquema; un
   * FK entre esquemas lo ataría a vivir aquí para siempre. Un pedido tampoco
   * se borra nunca en esta aplicación, así que el enlace no queda colgando.
   */
  pedido_id          text,

  creado_en          timestamptz not null default now(),
  actualizado_en     timestamptz not null default now(),

  constraint comprobante_unico
    unique (empresa_id, tipo_documento, serie, correlativo),

  -- Solo el borrador va sin número; en cuanto deja de serlo, lo tiene.
  constraint borrador_sin_correlativo check (
    (estado =  'BORRADOR' and correlativo is null) or
    (estado <> 'BORRADOR' and correlativo is not null)
  ),

  constraint nota_con_motivo check (
    tipo_documento not in ('07','08') or motivo_nota_codigo is not null
  ),
  constraint credito_con_monto check (
    forma_pago <> 'Credito' or monto_pendiente is not null
  ),

  /*
   * La regla de los S/ 700 vive en la base y no solo en el código: una boleta
   * por encima de ese importe exige identificar al cliente. Puesta aquí,
   * sobrevive a cualquier fallo de la capa de aplicación y a cualquier script
   * que inserte por su cuenta.
   */
  constraint boleta_sobre_700_identificada check (
    tipo_documento <> '03'
    or importe_total <= 700
    or ((cliente_snapshot->>'tipo_doc') in ('1','4','6','7','A')
        and length(coalesce(cliente_snapshot->>'razon_social','')) > 0)
  )
);

create index if not exists comprobantes_por_estado
  on comprobantes (empresa_id, estado);
create index if not exists comprobantes_del_dia
  on comprobantes (empresa_id, fecha_emision);
create index if not exists comprobantes_pedido
  on comprobantes (pedido_id) where pedido_id is not null;


-- =============================================================================
--  5. DETALLE, CUOTAS Y DOCUMENTOS RELACIONADOS
-- =============================================================================

create table if not exists comprobante_items (
  id               uuid primary key default gen_random_uuid(),
  comprobante_id   uuid not null references comprobantes(id) on delete cascade,
  numero_orden     integer not null check (numero_orden > 0),

  codigo_producto  text,
  codigo_sunat     text,                              -- catálogo 25 (UNSPSC)
  descripcion      text not null,
  unidad_medida    char(3) not null default 'NIU',    -- catálogo 03

  cantidad         numeric(12,3) not null check (cantidad > 0),

  /*
   * Diez decimales, y no es exageración. El catálogo de GAUDI guarda precios
   * con IGV incluido, y el valor sin IGV casi nunca es exacto a dos
   * decimales: 32.90 / 1.18 = 27.8813559322…
   *
   * Redondear aquí produce diferencias de céntimos en el total, y ese céntimo
   * es exactamente lo que SUNAT observa. Los totales se suman desde estas
   * líneas; no se re-derivan nunca desde el importe bruto.
   */
  valor_unitario   numeric(18,10) not null check (valor_unitario >= 0),
  precio_unitario  numeric(18,10) not null,           -- con IGV, informativo

  descuento_monto  numeric(14,2) not null default 0 check (descuento_monto >= 0),
  valor_venta      numeric(14,2) not null,            -- cantidad × unitario − descuento

  tipo_afectacion  char(2) not null,                  -- catálogo 07
  igv_base         numeric(14,2) not null default 0,
  igv_monto        numeric(14,2) not null default 0,
  igv_porcentaje   numeric(5,2)  not null default 18.00,
  isc_monto        numeric(14,2) not null default 0,

  -- Impuesto al consumo de bolsas plásticas: una cantidad por un factor en
  -- soles que el Estado actualiza cada año.
  icbper_cantidad  integer       not null default 0,
  icbper_factor    numeric(6,2)  not null default 0,
  icbper_monto     numeric(14,2) not null default 0,

  total_item       numeric(14,2) not null,

  constraint item_orden_unico unique (comprobante_id, numero_orden)
);


create table if not exists comprobante_cuotas (
  id              uuid primary key default gen_random_uuid(),
  comprobante_id  uuid not null references comprobantes(id) on delete cascade,
  numero          integer not null check (numero between 1 and 999),
  monto           numeric(14,2) not null check (monto > 0),
  fecha_vence     date not null,

  constraint cuota_unica unique (comprobante_id, numero)
);

-- La suma de las cuotas tiene que igualar el monto pendiente. Se comprueba al
-- cierre de la transacción y no en cada fila: de otro modo sería imposible
-- insertar la primera cuota de tres sin que saltara.
create or replace function fn_valida_cuotas() returns trigger
language plpgsql
-- El search_path se fija aquí, en la definición. Sin esto la función resuelve
-- los nombres con el del cliente que la dispara, y una sesión que no tenga
-- `facturacion` en su ruta —cualquier sesión normal— falla con «no existe la
-- relación». De paso cierra la puerta a que alguien anteponga un esquema con
-- tablas suyas y secuestre la consulta.
set search_path = facturacion, pg_temp
as $$
declare
  v_pendiente numeric(14,2);
  v_suma      numeric(14,2);
begin
  select monto_pendiente into v_pendiente
    from facturacion.comprobantes where id = new.comprobante_id;

  -- Al contado no hay cuotas que cuadrar.
  if v_pendiente is null then return new; end if;

  select coalesce(sum(monto), 0) into v_suma
    from facturacion.comprobante_cuotas where comprobante_id = new.comprobante_id;

  if v_suma <> v_pendiente then
    raise exception 'Las cuotas suman % y el monto pendiente es %', v_suma, v_pendiente;
  end if;
  return new;
end $$;

drop trigger if exists tg_valida_cuotas on comprobante_cuotas;
create constraint trigger tg_valida_cuotas
  after insert or update on comprobante_cuotas
  deferrable initially deferred
  for each row execute function fn_valida_cuotas();


-- El documento que una nota modifica, y también guías de remisión y anticipos.
create table if not exists comprobantes_relacionados (
  id              uuid primary key default gen_random_uuid(),
  comprobante_id  uuid not null references comprobantes(id) on delete cascade,
  tipo_documento  char(2) not null,
  serie           char(4) not null,
  correlativo     integer not null,

  -- Enlace fuerte si el documento afectado también vive aquí. Puede ser nulo:
  -- una nota puede modificar un comprobante emitido antes de este sistema.
  afectado_id     uuid references comprobantes(id),

  constraint relacionado_unico
    unique (comprobante_id, tipo_documento, serie, correlativo)
);


-- =============================================================================
--  6. RESÚMENES DIARIOS Y COMUNICACIONES DE BAJA
-- =============================================================================
--
--  Boletas y facturas no se anulan igual, y confundirlo produce rechazos que
--  cuesta entender:
--
--    · Factura o nota  →  comunicación de baja (RA).
--    · Boleta          →  resumen diario (RC) con condición 3, o nota de crédito.

do $$ begin
  create type tipo_resumen as enum ('RC','RA');
exception when duplicate_object then null; end $$;

do $$ begin
  create type estado_resumen as enum (
    'BORRADOR','FIRMADO','EN_COLA','TICKET_PENDIENTE',
    'ACEPTADO','ACEPTADO_CON_OBSERVACIONES','RECHAZADO'
  );
exception when duplicate_object then null; end $$;


create table if not exists resumenes (
  id                uuid primary key default gen_random_uuid(),
  empresa_id        uuid not null references empresas(id) on delete restrict,
  tipo              tipo_resumen not null,
  identificador     text not null,        -- RC-20261127-1 / RA-20261127-1

  fecha_generacion  date not null,        -- el día en que se envía
  fecha_referencia  date not null,        -- el día de los documentos incluidos
  correlativo_dia   integer not null check (correlativo_dia > 0),

  estado            estado_resumen not null default 'BORRADOR',
  ticket            text,
  xml_firmado_uri   text,
  cdr_uri           text,
  sunat_codigo      text,
  sunat_descripcion text,
  creado_en         timestamptz not null default now(),

  constraint resumen_unico unique (empresa_id, tipo, identificador)
);


create table if not exists resumen_items (
  id              uuid primary key default gen_random_uuid(),
  resumen_id      uuid not null references resumenes(id) on delete cascade,
  comprobante_id  uuid not null references comprobantes(id),
  -- 1 adicionar · 2 modificar · 3 anular
  condicion       smallint not null check (condicion in (1,2,3)),

  constraint resumen_item_unico unique (resumen_id, comprobante_id)
);


-- =============================================================================
--  7. BANDEJA DE ENVÍOS Y BITÁCORA
-- =============================================================================

do $$ begin
  create type estado_envio as enum
    ('PENDIENTE','EN_PROCESO','EXITO','FALLIDO','AGOTADO');
exception when duplicate_object then null; end $$;


create table if not exists envios_sunat (
  id                  bigserial primary key,
  empresa_id          uuid not null references empresas(id) on delete restrict,
  comprobante_id      uuid references comprobantes(id),
  resumen_id          uuid references resumenes(id),

  operacion           text not null check (operacion in
                      ('sendBill','sendSummary','getStatus','getStatusCdr')),
  estado              estado_envio not null default 'PENDIENTE',

  intentos            integer not null default 0,
  max_intentos        integer not null default 12,
  proximo_intento     timestamptz not null default now(),
  ultimo_error        text,
  ultimo_error_codigo text,

  request_uri         text,        -- el .zip enviado, tal cual se envió
  response_uri        text,        -- el CDR o el SOAP Fault, tal cual llegó

  creado_en           timestamptz not null default now(),
  actualizado_en      timestamptz not null default now(),

  -- O comprobante o resumen, nunca los dos ni ninguno.
  constraint envio_un_objeto
    check (num_nonnulls(comprobante_id, resumen_id) = 1)
);

-- Índice parcial: el worker solo mira lo que está por despachar, no la
-- historia entera. Con cien mil envíos resueltos, esta diferencia es la que
-- hace que la consulta siga tardando lo mismo.
create index if not exists envios_por_despachar
  on envios_sunat (proximo_intento)
  where estado in ('PENDIENTE','FALLIDO');


create table if not exists comprobante_eventos (
  id               bigserial primary key,
  comprobante_id   uuid not null references comprobantes(id),
  estado_anterior  estado_comprobante,
  estado_nuevo     estado_comprobante not null,
  actor            text not null,   -- 'usuario:uuid' | 'sistema:worker-envio'
  detalle          jsonb,
  ocurrido_en      timestamptz not null default now()
);

create index if not exists eventos_por_comprobante
  on comprobante_eventos (comprobante_id, ocurrido_en desc);


-- =============================================================================
--  8. EL ASIGNADOR DE CORRELATIVOS
-- =============================================================================
--
--  El problema: dos cajas cobran a la vez y ambas piden el siguiente número de
--  F001. Si las dos leen 122 y las dos escriben 123, hay dos facturas con el
--  mismo número y eso ya no tiene arreglo limpio.
--
--  Lo que NO sirve:
--
--    · SEQUENCE de PostgreSQL — no es transaccional: un ROLLBACK quema el
--      número y deja un salto, y SUNAT exige correlatividad sin saltos.
--    · MAX(correlativo) + 1 — condición de carrera de manual.
--    · Un contador en Redis — puede perder escrituras en una caída, y el
--      correlativo no admite «casi siempre».
--
--  Lo que se usa: bloqueo pesimista de la fila de la serie, dentro de la misma
--  transacción que guarda el comprobante. Serializa SOLO esa serie: F001 y
--  F002 no se estorban. El bloqueo dura dos INSERT locales, sin una sola
--  llamada de red dentro —no se firma ni se envía ahí—, así que aguanta
--  decenas de cajas.

create or replace function siguiente_correlativo(
  p_empresa_id     uuid,
  p_tipo_documento char(2),
  p_serie          char(4)
) returns integer
language plpgsql
-- Mismo motivo que arriba: las tablas se nombran con su esquema y el
-- search_path queda fijado en la propia función. La aplicación la llama desde
-- su pool de conexiones, que no tiene por qué saber nada de `facturacion`.
set search_path = facturacion, pg_temp
as $$
declare
  v_nuevo  integer;
  v_activa boolean;
begin
  -- FOR UPDATE: cualquier otra transacción que pida esta misma serie espera
  -- aquí hasta que esta termine. Es el punto entero de la función.
  select activa into v_activa
    from facturacion.series
   where empresa_id = p_empresa_id
     and tipo_documento = p_tipo_documento
     and serie = p_serie
   for update;

  if not found then
    raise exception 'No existe la serie % para el tipo de documento %',
      p_serie, p_tipo_documento;
  end if;
  if not v_activa then
    raise exception 'La serie % está dada de baja', p_serie;
  end if;

  update facturacion.series
     set correlativo = correlativo + 1
   where empresa_id = p_empresa_id
     and tipo_documento = p_tipo_documento
     and serie = p_serie
  returning correlativo into v_nuevo;

  return v_nuevo;
end $$;

comment on function siguiente_correlativo is
  'Llamar SIEMPRE dentro de la misma transacción que inserta el comprobante. Si la transacción se deshace, el número vuelve atrás y no queda ningún salto.';


-- =============================================================================
--  9. INMUTABILIDAD
-- =============================================================================
--
--  Un comprobante aceptado es un hecho declarado ante la administración
--  tributaria. No se edita. Si está mal, se emite una nota de crédito o una
--  comunicación de baja: eso es justo lo que SUNAT espera que ocurra.

create or replace function fn_comprobante_inmutable() returns trigger as $$
begin
  if old.estado in ('ACEPTADO','ACEPTADO_CON_OBSERVACIONES','RECHAZADO','ANULADO') then
    -- Después de un estado terminal solo pueden moverse el estado —por ejemplo
    -- ACEPTADO → ANULADO cuando SUNAT acepta la baja— y los artefactos que
    -- llegan más tarde, como el PDF o el CDR.
    if (new.importe_total, new.correlativo, new.serie, new.cliente_snapshot,
        new.fecha_emision, new.xml_hash_sha256)
       is distinct from
       (old.importe_total, old.correlativo, old.serie, old.cliente_snapshot,
        old.fecha_emision, old.xml_hash_sha256)
    then
      raise exception
        'El comprobante % está en estado % y no admite cambios de fondo',
        old.numero_completo, old.estado;
    end if;
  end if;

  new.actualizado_en := now();
  return new;
end $$ language plpgsql;

drop trigger if exists tg_comprobante_inmutable on comprobantes;
create trigger tg_comprobante_inmutable
  before update on comprobantes
  for each row execute function fn_comprobante_inmutable();


-- Un comprobante emitido tampoco se borra. El `on delete cascade` de los ítems
-- existe para los borradores, que sí se tiran; esto impide que alguien use esa
-- misma puerta con un documento ya declarado.
create or replace function fn_comprobante_no_se_borra() returns trigger as $$
begin
  if old.estado <> 'BORRADOR' then
    raise exception
      'El comprobante % no se puede borrar: está en estado %. Para dejarlo sin efecto se emite una nota de crédito o una comunicación de baja.',
      old.numero_completo, old.estado;
  end if;
  return old;
end $$ language plpgsql;

drop trigger if exists tg_comprobante_no_se_borra on comprobantes;
create trigger tg_comprobante_no_se_borra
  before delete on comprobantes
  for each row execute function fn_comprobante_no_se_borra();


-- En el almacén de archivos hace falta lo mismo por otra vía: Object Lock en
-- modo COMPLIANCE y cinco años de retención. El xml_hash_sha256 de aquí es lo
-- que permite demostrar, años después, que el archivo recuperado es el mismo
-- que se firmó.
