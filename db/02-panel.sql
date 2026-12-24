-- =============================================================================
--  GAUDI · esquema «panel»
--  Quién entra al panel de administración, qué puede hacer y qué hizo
-- =============================================================================
--
--      psql -U postgres -d gaudi -f db/02-panel.sql
--
--  POR QUÉ EXISTE ESTE ESQUEMA
--  ---------------------------
--  Hoy no hay nada de esto, y el propio código lo dice. En
--  src/app/admin/acciones.ts, encabezando las cuatro acciones que escriben en
--  la base:
--
--      «PENDIENTE ANTES DE PUBLICAR: estas cuatro funciones necesitan
--       comprobar que quien llama es un usuario del panel. Hoy no hay a quién
--       preguntárselo.»
--
--  A /admin se entra por la URL. Cualquiera que la conozca puede cambiar el
--  estado de un pedido, mover el stock o fijar un precio, y no queda registro
--  de quién fue. Estas tablas son el «a quién preguntárselo».
--
--  Se separa de `public` porque son dos cosas distintas: allí viven los datos
--  del negocio —productos, pedidos, clientes— y aquí quién tiene permiso para
--  tocarlos. Mezclarlas hace que `clientes` y `usuarios` acaben pareciendo lo
--  mismo, y no lo son: un cliente compra, un usuario del panel despacha.
--
--  QUÉ NO ESTÁ AQUÍ
--  ----------------
--  Las tablas de auditoría del negocio ya existen en `public` y se quedan
--  donde están: `cambios_de_pedido`, `movimientos_de_stock` y `cambios_de_precio`
--  registran qué cambió. Lo que les falta es a quién atribuirlo: hoy guardan
--  un `actor` de texto con el valor 'panel'. La sección 5 de este archivo
--  explica cómo se cierra ese hueco sin romper lo que ya hay.
-- =============================================================================

create schema if not exists panel;
create extension if not exists pgcrypto;

set search_path to panel, public;


-- =============================================================================
--  1. ROLES Y PERMISOS
-- =============================================================================
--
--  Permisos con nombre y no un campo `es_admin`. La diferencia se nota el día
--  que hay que dejar que el almacenero mueva stock pero no toque precios:
--  con un booleano hay que cambiar el código, con una lista basta una fila.

create table if not exists roles (
  id          uuid primary key default gen_random_uuid(),
  codigo      text not null unique check (codigo ~ '^[a-z_]{3,30}$'),
  nombre      text not null,
  descripcion text,
  -- Los roles del sistema no se borran ni se renombran desde la interfaz:
  -- quedarse sin ningún administrador es una puerta que se cierra por fuera.
  del_sistema boolean not null default false,
  creado_en   timestamptz not null default now()
);


create table if not exists permisos (
  codigo      text primary key check (codigo ~ '^[a-z_]+\.[a-z_]+$'),
  descripcion text not null
);

comment on table permisos is
  'Catálogo cerrado. Se nombran «recurso.accion» para que al leer una lista de permisos se entienda sin consultar nada.';


create table if not exists rol_permisos (
  rol_id        uuid not null references roles(id) on delete cascade,
  permiso_codigo text not null references permisos(codigo) on delete cascade,
  primary key (rol_id, permiso_codigo)
);


-- =============================================================================
--  2. USUARIOS
-- =============================================================================

create table if not exists usuarios (
  id             uuid primary key default gen_random_uuid(),
  email          text not null unique check (email ~ '^[^@[:space:]]+@[^@[:space:]]+\.[^@[:space:]]+$'),
  nombres        text not null,
  apellidos      text not null,

  /*
   * PBKDF2 con 150 000 iteraciones y sal por usuario, igual que las cuentas de
   * cliente de la tienda (`public.clientes`). Nunca la contraseña en claro, y
   * nunca un hash de propósito general como SHA-256 a secas: esos están
   * diseñados para ser rápidos, que es exactamente lo contrario de lo que se
   * quiere aquí.
   */
  password_hash  text not null,
  salt           text not null,
  -- Fuerza el cambio en el primer acceso. Las cuentas que crea un
  -- administrador nacen con una contraseña que él conoce.
  debe_cambiar   boolean not null default false,

  rol_id         uuid not null references roles(id) on delete restrict,
  telefono       text,
  activo         boolean not null default true,

  /*
   * Para frenar la fuerza bruta. `bloqueado_hasta` se llena tras varios
   * intentos fallidos seguidos; `intentos_fallidos` vuelve a cero con cada
   * acceso correcto.
   */
  intentos_fallidos integer not null default 0 check (intentos_fallidos >= 0),
  bloqueado_hasta   timestamptz,

  ultimo_acceso  timestamptz,
  creado_en      timestamptz not null default now(),
  creado_por     uuid references usuarios(id),
  actualizado_en timestamptz not null default now()
);

create index if not exists usuarios_activos on usuarios (rol_id) where activo;

comment on column usuarios.activo is
  'Desactivar en lugar de borrar. Un usuario borrado deja la bitácora llena de acciones sin autor, que es justo lo que la bitácora existe para evitar.';


-- =============================================================================
--  3. SESIONES
-- =============================================================================

create table if not exists sesiones (
  id            uuid primary key default gen_random_uuid(),
  usuario_id    uuid not null references usuarios(id) on delete cascade,

  /*
   * El hash del testigo de sesión, no el testigo. Si alguien se lleva un
   * volcado de esta tabla, no puede suplantar a nadie con lo que hay dentro:
   * tendría que invertir un SHA-256, y el testigo original nunca se guardó.
   */
  token_hash    char(64) not null unique,

  ip            inet,
  agente        text,
  creada_en     timestamptz not null default now(),
  expira_en     timestamptz not null,
  revocada_en   timestamptz,

  constraint sesion_expira_despues check (expira_en > creada_en)
);

-- Índice parcial: la consulta de cada petición mira solo las sesiones vivas.
create index if not exists sesiones_vivas
  on sesiones (usuario_id, expira_en) where revocada_en is null;


-- =============================================================================
--  4. BITÁCORA
-- =============================================================================
--
--  Qué hizo cada quién. No sustituye a las tablas de `public` que registran el
--  cambio en sí; registra el acto de administrar: quién entró, desde dónde,
--  qué tocó y si le dejaron.

create table if not exists bitacora (
  id            bigserial primary key,
  usuario_id    uuid references usuarios(id) on delete set null,
  -- Se copia el correo porque el usuario puede desactivarse o, con el tiempo,
  -- la fila puede desaparecer. Una línea de bitácora sin autor no sirve.
  usuario_email text,

  accion        text not null,     -- 'pedido.cambiar_estado', 'sesion.iniciar'
  recurso       text,              -- 'pedido', 'producto'
  recurso_id    text,              -- cuid de la tienda, por eso texto

  -- Antes y después. jsonb y no dos columnas por campo: lo que cambia depende
  -- del recurso, y una tabla con columna por campo posible es inmantenible.
  antes         jsonb,
  despues       jsonb,

  resultado     text not null default 'ok' check (resultado in ('ok','denegado','error')),
  detalle       text,
  ip            inet,
  ocurrido_en   timestamptz not null default now()
);

create index if not exists bitacora_por_usuario
  on bitacora (usuario_id, ocurrido_en desc);
create index if not exists bitacora_por_recurso
  on bitacora (recurso, recurso_id, ocurrido_en desc);
create index if not exists bitacora_denegados
  on bitacora (ocurrido_en desc) where resultado = 'denegado';

comment on index bitacora_denegados is
  'Los intentos denegados se consultan aparte y son pocos: un índice parcial los encuentra al instante sin cargar con el resto de la historia.';


-- La bitácora no se edita ni se borra. Una que admite correcciones no prueba
-- nada, y quien la necesita es precisamente quien sospecha de alguien con
-- acceso.
create or replace function fn_bitacora_solo_escritura() returns trigger as $$
begin
  raise exception 'La bitácora no admite % : solo se escribe.', tg_op;
end $$ language plpgsql;

drop trigger if exists tg_bitacora_solo_escritura on bitacora;
create trigger tg_bitacora_solo_escritura
  before update or delete on bitacora
  for each row execute function fn_bitacora_solo_escritura();


-- =============================================================================
--  5. EL PUENTE CON LAS TABLAS DE LA TIENDA
-- =============================================================================
--
--  `public.cambios_de_pedido`, `public.movimientos_de_stock` y
--  `public.cambios_de_precio` ya registran qué cambió, pero el autor es un
--  texto suelto con el valor 'panel'. No se tocan sus columnas desde aquí: son
--  de Prisma, y una migración suya revertiría el cambio sin avisar.
--
--  El puente se hace al revés y sin tocar nada: cuando el panel escriba uno de
--  esos registros, escribirá además una línea de bitácora con el mismo
--  `recurso_id`. Esta vista las junta.

/*
 * Las columnas van entre comillas porque Prisma las deja en camelCase: mapea
 * el nombre de la tabla con @@map pero no el de cada campo, así que en
 * Postgres son "orderId" y "createdAt", no order_id ni created_at. Sin las
 * comillas, Postgres las pasa a minúsculas y no encuentra ninguna.
 *
 * Y "from"/"to" van entrecomilladas por otro motivo: son palabras reservadas.
 */
create or replace view movimientos_con_autor as
select
  'pedido'::text                            as recurso,
  cp."orderId"                              as recurso_id,
  cp."from"::text || ' → ' || cp."to"::text as cambio,
  cp."createdAt"                            as ocurrido_en,
  b.usuario_email                           as autor,
  cp.actor                                  as actor_declarado
from public.cambios_de_pedido cp
left join lateral (
  select usuario_email
    from panel.bitacora
   where recurso = 'pedido'
     and recurso_id = cp."orderId"
     -- `createdAt` es timestamp sin zona (así lo crea Prisma) y `ocurrido_en`
     -- es timestamptz. Sin el cast, Postgres compara interpretando uno de los
     -- dos en la zona del servidor y la ventana se desplaza cinco horas.
     and ocurrido_en at time zone 'UTC'
         between cp."createdAt" - interval '5 seconds'
             and cp."createdAt" + interval '5 seconds'
   order by ocurrido_en limit 1
) b on true;

comment on view movimientos_con_autor is
  'Une los cambios de estado de pedido con la línea de bitácora que los acompaña. La ventana de cinco segundos es holgura para el desfase entre las dos escrituras; cuando el panel autentique de verdad, esta vista se sustituye por una columna usuario_id en la tabla de Prisma.';


-- =============================================================================
--  6. EL APP ANDROID
-- =============================================================================
--
--  El panel de administración también es una app Android (admin-android/). Hoy
--  solo lee: trae un volcado por HTTP y lo guarda en una base Room local. No
--  escribe en el servidor por dos motivos, y los dos están en este archivo:
--  las acciones del panel web son Server Actions y no una API, y no hay
--  autenticación a la que presentarse.
--
--  Estas tablas son la mitad del servidor de esa conversación.

create table if not exists dispositivos (
  id              uuid primary key default gen_random_uuid(),
  usuario_id      uuid not null references usuarios(id) on delete cascade,

  -- Identificador que genera el propio aparato en su primera ejecución y
  -- guarda en DataStore. No es el ANDROID_ID ni el IMEI: esos identifican al
  -- aparato para siempre y no hacen falta para esto.
  instalacion_id  text not null unique,

  nombre          text not null,          -- 'ZTE Blade V60 de Jeane'
  modelo          text,                   -- 'Z2350'
  version_android text,
  version_app     text,

  /*
   * El testigo con el que el aparato se autentica, hasheado. Mismo criterio
   * que en `sesiones`: un volcado de esta tabla no permite suplantar a nadie.
   * Es distinto de una sesión porque vive meses, no horas: pedirle la
   * contraseña al almacenero cada mañana es la forma más rápida de que acabe
   * anotada en un papel pegado al monitor.
   */
  token_hash      char(64) not null unique,

  activo          boolean not null default true,
  registrado_en   timestamptz not null default now(),
  ultimo_contacto timestamptz,
  revocado_en     timestamptz
);

create index if not exists dispositivos_activos
  on dispositivos (usuario_id) where activo;


create table if not exists sincronizaciones (
  id              bigserial primary key,
  dispositivo_id  uuid not null references dispositivos(id) on delete cascade,

  direccion       text not null check (direccion in ('bajada','subida')),
  -- 'catalogo', 'pedidos', 'movimientos': qué conjunto se sincronizó.
  conjunto        text not null,

  /*
   * Marca de agua. El aparato pide «lo que cambió desde esta fecha» y el
   * servidor responde solo con eso. Es lo que evita bajarse el catálogo
   * entero cada vez, que con 197 productos da igual y con veinte mil no.
   */
  desde           timestamptz,
  hasta           timestamptz not null default now(),

  filas_enviadas  integer not null default 0 check (filas_enviadas >= 0),
  filas_aplicadas integer not null default 0 check (filas_aplicadas >= 0),

  resultado       text not null default 'ok'
                  check (resultado in ('ok','parcial','error')),
  detalle         text,
  duracion_ms     integer check (duracion_ms >= 0),
  ocurrido_en     timestamptz not null default now()
);

create index if not exists sincronizaciones_por_dispositivo
  on sincronizaciones (dispositivo_id, ocurrido_en desc);


/*
 * La cola de lo que el móvil hizo sin cobertura.
 *
 * El almacenero cuenta stock en un pasillo donde no hay señal. La app apunta
 * los ajustes en su Room local y los sube cuando vuelve la red. Dos cosas
 * hacen falta para que eso no acabe en desastre:
 *
 *  · `clave_idempotencia` — el aparato la genera por cada acción. Si sube la
 *    misma dos veces porque se cortó la respuesta, la segunda no vuelve a
 *    aplicarse. Sin esto, un reintento resta el stock dos veces.
 *
 *  · `aplicado_en` separado de `recibido_en` — recibir no es aplicar. Un
 *    ajuste puede llegar y rechazarse porque dejaría el stock en negativo, y
 *    esa diferencia tiene que quedar registrada, no perderse.
 */
create table if not exists acciones_pendientes (
  id                  bigserial primary key,
  dispositivo_id      uuid not null references dispositivos(id) on delete cascade,
  clave_idempotencia  text not null,

  accion              text not null,    -- 'stock.ajustar', 'pedido.avanzar'
  recurso_id          text not null,
  carga               jsonb not null,

  -- Cuándo ocurrió en el aparato, que no es cuándo llegó aquí.
  ocurrido_en_aparato timestamptz not null,
  recibido_en         timestamptz not null default now(),
  aplicado_en         timestamptz,

  estado              text not null default 'pendiente'
                      check (estado in ('pendiente','aplicada','rechazada','duplicada')),
  error               text,

  constraint accion_idempotente unique (dispositivo_id, clave_idempotencia)
);

create index if not exists acciones_por_aplicar
  on acciones_pendientes (recibido_en) where estado = 'pendiente';


-- =============================================================================
--  7. EL CATÁLOGO DE PERMISOS
-- =============================================================================
--
--  Va aquí y no en los datos de prueba: no son datos, es parte del esquema.
--  Un permiso que el código comprueba y la base no conoce es un permiso que
--  nadie tiene nunca, y el fallo no se nota hasta que alguien no puede
--  trabajar.

insert into permisos (codigo, descripcion) values
  ('pedido.ver',          'Ver los pedidos y su detalle'),
  ('pedido.avanzar',      'Cambiar el estado de un pedido'),
  ('pedido.cancelar',     'Cancelar un pedido'),
  ('producto.ver',        'Ver el catálogo y el stock'),
  ('producto.crear',      'Dar de alta productos'),
  ('producto.editar',     'Editar la ficha de un producto'),
  ('stock.ajustar',       'Sumar o restar unidades de stock'),
  ('precio.fijar',        'Fijar el precio de venta de un producto'),
  ('cliente.ver',         'Ver los clientes y sus datos'),
  ('reporte.ver',         'Ver los reportes y el panel de inicio'),
  ('comprobante.ver',     'Ver los comprobantes emitidos'),
  ('comprobante.emitir',  'Emitir facturas y boletas'),
  ('comprobante.anular',  'Emitir notas de crédito y comunicaciones de baja'),
  ('usuario.ver',         'Ver los usuarios del panel'),
  ('usuario.gestionar',   'Crear, editar y desactivar usuarios'),
  ('bitacora.ver',        'Consultar la bitácora'),
  ('dispositivo.gestionar','Registrar y revocar aparatos móviles')
on conflict (codigo) do update set descripcion = excluded.descripcion;


-- Los tres roles del sistema. `del_sistema` los protege de la interfaz.
insert into roles (codigo, nombre, descripcion, del_sistema) values
  ('administrador', 'Administrador', 'Todo, incluida la gestión de usuarios.', true),
  ('vendedor',      'Vendedor',      'Pedidos, clientes y emisión de comprobantes. No toca precios ni usuarios.', true),
  ('almacenero',    'Almacenero',    'Stock y preparación de pedidos. No ve reportes ni precios de costo.', true)
on conflict (codigo) do nothing;


-- Administrador: todo lo que exista, ahora y en el futuro.
insert into rol_permisos (rol_id, permiso_codigo)
select r.id, p.codigo from roles r cross join permisos p
 where r.codigo = 'administrador'
on conflict do nothing;

insert into rol_permisos (rol_id, permiso_codigo)
select r.id, c.codigo
  from roles r
  join (values
    ('pedido.ver'), ('pedido.avanzar'), ('pedido.cancelar'),
    ('producto.ver'), ('cliente.ver'), ('reporte.ver'),
    ('comprobante.ver'), ('comprobante.emitir')
  ) as c(codigo) on true
 where r.codigo = 'vendedor'
on conflict do nothing;

insert into rol_permisos (rol_id, permiso_codigo)
select r.id, c.codigo
  from roles r
  join (values
    ('pedido.ver'), ('pedido.avanzar'),
    ('producto.ver'), ('stock.ajustar')
  ) as c(codigo) on true
 where r.codigo = 'almacenero'
on conflict do nothing;
