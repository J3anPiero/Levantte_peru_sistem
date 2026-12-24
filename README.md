# GAUDI · Tienda virtual de repuestos

Frontend de la plataforma e-commerce de GAUDI, construido a partir de la propuesta de diseño.

## Stack

- Next.js 16 (App Router, Turbopack) + React 19 + TypeScript
- PostgreSQL 18 con Prisma 7. Ver [Base de datos](#base-de-datos)
- Tailwind CSS 4 con tokens de marca en `src/app/globals.css`
- Iconos: lucide-react · Tipografías: Sora (títulos) e Inter (texto) vía `next/font`

## Comandos

```bash
npm install
npm run dev        # http://localhost:3000
npm run build      # compilación de producción
npm run typecheck  # verificación de tipos

npm run precios          # carga src/data/precios.csv en el catálogo
npm run datos:vehiculos  # regenera marcas, modelos y nomenclatura desde data-source/
npm run datos:productos  # regenera el catálogo amplio

npm run db:migrate  # aplica cambios del esquema
npm run db:seed     # siembra la base (necesita `npm run dev` en otra terminal)
npm run db:studio   # navegador de tablas de Prisma
npm run db:reset    # borra, migra y siembra de cero
```

Antes de nada hay que copiar `.env.example` a `.env` y apuntar `DATABASE_URL` a un Postgres
levantado. Sin eso el sitio no arranca: el catálogo ya no vive en el repositorio.

## Identidad

- **Negro**: `#000000` en cabecera, pie y panel; `#09090b` y `#121215` para superficies oscuras.
- **Rojo de marca**: `#e10600`, con `#b60400` para estados activos y `#ff2a1f` para destellos.
- **Logo**: `public/marca/gaudi-logo.jpg` (logotipo completo) y `public/marca/gaudi-isotipo.jpg` (la G).
  Los archivos tienen fondo negro, por eso se componen con `mix-blend-mode: screen` sobre superficies
  negras. El modo de mezcla solo actúa dentro de su contexto de apilamiento: si un contenedor animado
  (por ejemplo con `transform`) envuelve la imagen, el resplandor que deba verse a través tiene que
  pintarse dentro de ese mismo contenedor.
- En tamaños pequeños el logotipo completo no se lee (las letras "AUDI" son negras sobre negro), por eso
  el componente `Logo` combina el isotipo con un logotipo tipográfico. `LogoArtwork` sirve el archivo
  original para usos grandes sobre negro.

## Ciudad sede

La tienda opera desde **Arequipa**. La ciudad vive en `src/lib/site.ts` (`city`, `metroArea`,
`address`) y de ahí la toman los textos de envío, el almacén, las preguntas frecuentes y el checkout,
así que para mudar la sede basta con cambiar esos campos. El reparto propio con entrega en 24 h es
`localShippingCost`; el resto del país va por courier con `provinceShippingCost`. La lista de
distritos del checkout es la de Arequipa y el departamento por defecto también.

## Animaciones

Definidas como tokens `--animate-*` en `globals.css`, con sus `@keyframes` en el mismo archivo:

| Token | Uso |
|---|---|
| `animate-fade-up`, `animate-fade-in` | entradas escalonadas del hero y las secciones |
| `animate-scale-in`, `animate-slide-right` | logo del hero, menús laterales |
| `animate-float`, `animate-glow` | isotipo flotante y resplandores rojos |
| `animate-marquee` | carrusel infinito de marcas compatibles |
| `animate-toast-in` | notificación al agregar al carrito |

El componente `Reveal` (`src/components/ui/reveal.tsx`) revela bloques al entrar en pantalla con
`IntersectionObserver` y acepta un `delay` para escalonar listas. Todo el sistema respeta
`prefers-reduced-motion`, que desactiva animaciones y transiciones.

## Estructura

```
src/
  app/
    (tienda)/            Tienda pública: inicio, catálogo, producto, carrito, checkout, pedido, corporativas
    admin/               Panel administrativo (dashboard, productos, pedidos y módulos planificados)
    icon.jpg             Favicon generado desde el isotipo
  components/
    layout/              Header, footer, menú móvil
    product/             Tarjeta, galería, pestañas, ilustraciones de repuestos, cantidad
    cart/                Proveedor del carrito (localStorage), notificación, botón agregar
    catalog/             Filtros con envío automático, ordenamiento
    checkout/            Indicador de pasos
    admin/               Shell, navegación y pastillas de estado
    ui/                  Logo, revelado al scroll, migas de pan, plantilla de contenido
  data/                  Catálogo de muestra: categorías, marcas, productos, pedidos, vehículos
  lib/                   Tipos, búsqueda y filtros, formato de precios, configuración del sitio
public/marca/            Archivos del logotipo
```

## Datos de muestra y qué reemplazar

- `src/lib/site.ts`: datos de la empresa (dirección, teléfono, WhatsApp, RUC, redes).
- `src/data/precios.csv`: la lista de precios del negocio, **hoy solo tiene la cabecera**: los 197
  productos llevan un precio de muestra. Ver [Precios](#precios).
- Los pedidos y las cifras del dashboard (`dailySales`, `salesByCategory`) son inventados: catorce
  días para que el panel enseñe una forma. `ventasPorDia` en `src/lib/pedidos-db.ts` ya calcula lo
  mismo desde la base y los reemplaza en cuanto entren ventas reales.
- Las imágenes de producto usan ilustraciones (`PartIllustration`) como marcador; añadir un campo
  `images` al producto y reemplazar en `product-card.tsx`, `gallery.tsx` y el carrito.
- Reseñas del inicio, cifras del hero y textos legales marcados con corchetes: completar con contenido real.
- El pago con tarjeta muestra el espacio para el formulario de la pasarela (Culqi, Niubiz o Mercado Pago).
  Nunca se capturan datos de tarjeta en este frontend.

## Búsqueda por voz

El buscador de la cabecera (`src/components/search/search-bar.tsx`) usa la Web Speech API con
`lang = "es-PE"`. El botón del micrófono solo aparece si el navegador la soporta, que hoy son los
basados en Chromium y Safari; en Firefox el buscador funciona igual pero sin micrófono. Mientras
escucha muestra el texto provisional y, al cerrar la frase, navega a `/catalogo?q=…`. Los errores de
permiso, de micrófono ausente y de red se traducen a un mensaje en español. El dictado necesita
conexión segura: funciona en `localhost` y en HTTPS, no en HTTP de red.

## Base automotriz (car-api)

El catálogo se apoya en la base del paquete **auto-parts-db** ([lifeofcapo/car-api](https://github.com/lifeofcapo/car-api),
licencia MIT), con los nombres de pieza ya traducidos al español. Pese al nombre, no es una API: es
un paquete de datos estáticos en JSON, sin servidor, endpoints ni base de datos.

Los JSON originales viven en `data-source/` y **no los importa la aplicación**. De ahí sale, con
`node scripts/generar-datos-vehiculos.mjs`, lo que sí se versiona y se usa:

| Generado | Contenido |
|---|---|
| `src/data/vehicles.ts` | 142 marcas y 2 387 modelos con su rango de años |
| `src/data/part-types.ts` | 1 521 tipos de pieza (nombre en español, slug en inglés) |

Tres decisiones que conviene conocer:

- **La base es europea y le faltan modelos que sí vendemos.** El script añade ocho del mercado
  peruano (Versa, Frontier, Sail, Onix, D-Max, Gol, Mazda 2 y Mazda 3); sin ellos, los repuestos que
  los declaran compatibles quedarían huérfanos y el buscador por placa no hallaría el vehículo.
- **La nomenclatura no es stock.** Tener el nombre de una pieza no significa tenerla en almacén.
  Solo los productos de `src/data/products.ts` tienen precio y stock; se enlazan a la nomenclatura
  con el campo `partType`. De 21 productos, 19 tienen equivalente exacto: la batería de 12 V y el kit
  de accesorios de pastillas no lo tienen (la base solo trae batería de alto voltaje).
- **`part-types.ts` pesa 110 KB y solo se usa desde el servidor** (`src/lib/parts-index.ts`), así que
  no viaja al navegador. `vehicles.ts` sí llega al cliente porque el selector lo necesita al instante.

### El catálogo de productos

`src/data/products.ts` combina dos orígenes, y la diferencia importa:

| Archivo | Qué es | OEM |
|---|---|---|
| `products-core.ts` | 21 fichas escritas a mano, con descripción propia | Verificado |
| `products-generated.ts` | 176 productos generados con `scripts/generar-productos.mjs` | Sin asignar |

En los generados, **el nombre de la pieza y la compatibilidad son reales**: el nombre sale de la
nomenclatura y la compatibilidad de las generaciones declaradas en la base, con su rango de años.
Las marcas de repuesto son fabricantes que existen y cada plantilla solo admite los que fabrican esa
familia, así que ninguna asigna filtros a Brembo.

**Lo que no es real y hay que reemplazar antes de publicar**: el stock es de muestra y los precios
son marcadores dentro de bandas de mercado (ver [Precios](#precios)).

**No se generan números OEM a propósito.** Inventar un número de parte es el error más caro de una
tienda de repuestos, porque hace que el cliente compre una pieza que no calza; se cargan desde el
catálogo del proveedor. Por eso `oem` queda sin definir en los 176 generados.

La generación es determinista: la misma entrada produce siempre el mismo archivo, así que el diff
solo cambia cuando cambian los datos o las reglas.

## Precios

El precio que trae un producto en `products-core.ts` o `products-generated.ts` **no es el precio del
negocio**: es un marcador sorteado dentro de la banda de su familia de pieza. El precio real se carga
aparte, por SKU, y pisa al marcador.

### Cómo se cargan

1. Abre `src/data/precios.csv` y agrega una fila por SKU:
   `sku,precio,precio_lista,costo`. Solo `sku` y `precio` son obligatorios; `precio_lista` es el
   tachado de la oferta y `costo` solo se ve en el panel.
2. Corre `npm run precios`. El script valida y escribe `src/data/price-list.ts`.
3. `src/data/products.ts` une la lista con el catálogo por SKU.

El script **falla sin escribir nada** y dice la línea exacta si un SKU no existe, está repetido, el
precio no es un número o el precio de lista es menor que el de venta. Avisa, sin bloquear, cuando el
precio queda por debajo del costo. Un precio mal cargado se cobra mal, así que no se tolera a medias.

Mientras un SKU no esté en el CSV, su producto queda con `priceEstimated: true`. La tienda no muestra
esa marca; el panel de productos sí, con un aviso de cuántos faltan, para que nadie publique creyendo
que los precios ya están.

Esta separación existe porque el catálogo grande se regenera: si los precios reales vivieran en los
archivos generados, cada regeneración los borraría.

### De dónde salen las bandas

Dieciséis de las treinta y nueve familias (85 de los 176 productos generados) tienen su banda tomada
de precios de venta al público publicados por tiendas peruanas y Mercado Libre Perú, consultados en
noviembre de 2026. La tabla con los rangos y los ejemplos concretos está en la cabecera de
`scripts/generar-productos.mjs`, junto a las plantillas marcadas con `banda: "mercado"`.

Las demás conservan una banda estimada. No hay precios peruanos publicados para alternadores,
arrancadores, bombas de agua, espejos ni sensores de autos livianos: las tiendas que los listan piden
cotización por placa o por código OEM.

Son precios de anuncio, no de compra verificada, y cambian por motor, año y marca. Sirven para que la
tienda se vea coherente mientras llega la lista del proveedor; **el margen y el precio final son una
decisión del negocio, no de este repositorio**.

### La nomenclatura

La página `/piezas` recorre la nomenclatura con buscador, índice alfabético y paginación, marcando lo
que hay en stock. Cada tipo con stock enlaza a `/catalogo?pieza=<slug>`; el parámetro se llama `pieza`
y no `tipo` porque ese último ya lo ocupa el filtro de original contra alternativo.

## Base de datos

PostgreSQL con Prisma, dentro de este mismo proyecto: un repositorio, un despliegue, y las páginas
consultan la base directamente sin una API intermedia.

### Qué vive dónde

Es la decisión que más conviene entender antes de tocar nada:

| | Dónde | Por qué |
|---|---|---|
| Productos, stock, precios, pedidos | **Base de datos** | Cambia todos los días y lo escribe el panel |
| Categorías y marcas | `src/data` | Es taxonomía: define URL, iconos y textos. Cambiarla es un cambio de producto que pasa por revisión, no algo que se teclee un martes |
| Tipos de pieza (1 521) | Ambos | Se genera desde `data-source/`; la siembra la copia a la base para que las claves foráneas funcionen |

Las categorías y las marcas se siembran igualmente en Postgres, porque los conteos por faceta se
calculan en SQL y necesitan la clave foránea. La fuente sigue siendo el archivo.

### Cómo levantarla

```bash
createdb gaudi                 # o CREATE DATABASE gaudi desde psql
cp .env.example .env           # y ajusta DATABASE_URL
npm run db:migrate
npm run dev                    # en una terminal
npm run db:seed                # en otra
```

La siembra lee `/api/volcado-datos`, una ruta que solo existe en desarrollo y que expone los datos
de `src/data` ya procesados —precio real aplicado y marca de precio estimado incluidas—. Suena
indirecto y lo es, pero la alternativa era montar un compilador de TypeScript solo para leer unos
archivos que el servidor de desarrollo ya sabe resolver. Es idempotente: borra el catálogo y lo
vuelve a escribir.

### Decisiones del esquema

- **El dinero es `Decimal(10,2)`, nunca coma flotante.** `0.1 + 0.2` no da `0.3` en binario y una
  tienda no puede permitirse ese redondeo. `src/lib/db.ts` lo convierte a `number` al salir, en un
  solo sitio, porque el resto del código ya trabajaba así.
- **Los identificadores son los que ya había** (`frenos`, `g-ca-11183`, `LP-FR-04592`). Cambiarlos
  por UUID habría roto cada enlace publicado a cambio de nada.
- **El saldo de la billetera no se guarda**: es la suma de los movimientos. Un saldo almacenado y
  una lista de movimientos siempre acaban discrepando, y entonces no se sabe cuál de los dos miente.
- **Una línea de pedido guarda el nombre y el SKU copiados**, y su `productId` es opcional. Si una
  pieza se descataloga, el pedido no puede perder la línea: un comprobante no se reescribe.
- **Todo cambio de stock, precio o estado deja rastro** en `movimientos_de_stock`,
  `cambios_de_precio` y `cambios_de_pedido`. Sin eso, «¿quién canceló este pedido?» no tiene
  respuesta, y es justo la pregunta que alguien acaba haciendo.

### Frescura de las páginas

Cuando el catálogo estaba en el repositorio, prerrenderizarlo todo era gratis y correcto. Con la
base, una página congelada en el build anuncia un stock que ya no existe:

| Página | Modo |
|---|---|
| Catálogo, ficha de producto, panel | En cada visita |
| Portada | Se rehace cada minuto |
| Marcas | Cada cinco minutos |
| Institucionales | Estáticas, no leen la base |

La ficha de producto perdió su `generateStaticParams` por ese motivo.

### El cliente ya no se descarga el catálogo

El carrito, los favoritos y el buscador por placa son componentes de navegador, y los tres
resolvían identificadores contra el catálogo importado: **197 productos viajaban en el paquete de
cualquiera que abriera la portada**, tuviera o no algo en el carrito. Ahora piden lo que necesitan:

- `/api/productos?ids=…` devuelve productos sueltos, con un tope de 100 por petición para que no sea
  una forma cómoda de volcar el catálogo entero.
- `/api/despiece?marca=&modelo=&anio=` hace el cruce del buscador por placa en el servidor.
- `src/lib/usar-productos.ts` cachea por identificador, así la cabecera, el carrito y el resumen del
  checkout no piden tres veces lo mismo.

`src/lib/catalog.ts` quedó con solo las funciones puras —`fitsVehicle`, `stockState`,
`describeFit`— precisamente para no volver a arrastrar el catálogo al navegador por la puerta de
atrás. Las consultas están en `catalogo-db.ts`, `pedidos-db.ts` y `despiece-db.ts`, los tres
marcados con `server-only`.

### Lo que el panel ya escribe

Dos controles dejaron de ser maquetas:

- **El estado de un pedido** se cambia desde la tabla, con un desplegable. Guarda el cambio y la
  línea de historial en una transacción.
- **El stock** se ajusta de a una unidad desde la lista de productos. Usa `increment`, no
  leer-y-escribir: si dos personas reponen la misma pieza a la vez, leer primero haría que una de
  las dos sumas se perdiera sin que nadie se entere.

`src/app/admin/acciones.ts` tiene además `fijarPrecio`, lista pero todavía sin control en pantalla.

> **Antes de publicar:** esas acciones no comprueban quién las llama, porque el panel aún no tiene
> autenticación —se entra escribiendo `/admin`—. Cualquiera que conozca la URL puede cambiar un
> estado o un stock. La autenticación tiene que entrar antes que el dominio público.

### Lo que falta por mover

- `src/lib/parts-index.ts` sigue contando sobre el catálogo del repositorio. Afecta solo a los
  conteos de `/piezas` y hoy coinciden, pero se desviarán en cuanto el panel cree o retire productos.
- Las cuentas de cliente siguen en el navegador, no en la tabla `clientes`. Moverlas significa
  sesiones de servidor, que es un trabajo con su propia decisión detrás.
- `cupones`, `direcciones` y `movimientos_billetera` existen como tablas y están vacías: el carrito
  todavía resuelve los cupones con una lista en el código.

## Buscador por placa y desguace

En `/placa` se escribe la placa, se identifica el vehículo, se despieza por sistemas y se listan
las piezas del catálogo que le corresponden, marcando cuáles tienen stock.

- `src/lib/plate.ts` valida los formatos peruanos (ABC-123 y A1B-234) y arma el VIN. El dígito
  verificador se calcula con el algoritmo ISO 3779, así que los VIN generados pasan la validación del
  estándar en lugar de ser cadenas al azar.
- `src/data/plates.ts` es el padrón **sintético**: ocho vehículos elegidos para cubrir los modelos con
  piezas en el catálogo, más un Chevrolet Sail sin repuestos específicos para ver el comportamiento
  cuando solo hay piezas universales. No contiene VIN: los códigos con los que se arman viven en
  `src/data/plates-vin.ts`, que es `server-only`.

### El VIN no sale del servidor

La ficha enseña **solo los cuatro últimos caracteres** del número de serie, y esa es también toda la
información que viaja en el JSON de `/api/placa`. Son tres cortes distintos, porque hay tres formas
de que se escape:

| Por dónde se escapaba | Qué lo corta |
| --- | --- |
| La respuesta de la API y la pantalla | `sinVin()` en `src/lib/plate-provider.ts`, antes de la caché |
| El paquete que descarga el navegador | `src/data/plates-vin.ts` con `server-only`, que separa los códigos del padrón público |
| Un volcado de la base | AES-256-GCM en `src/lib/cifrado.ts`; la columna `placas.vin_cifrado` |

El tercero es el único sitio donde cifrar significa algo. Cifrar un dato que el navegador tiene que
descifrar para pintarlo no protege nada, porque la clave viajaría con él; lo que protege es que el
número completo no salga. La clave va en `VIN_ENCRYPTION_KEY` (32 bytes en hexadecimal) y es
obligatoria: sin ella la siembra falla en vez de guardar los VIN en claro.

El segundo corte es el que menos se ve y el que más fácil se deshace. Mientras `wmi`, `vds`, `plant`
y `serial` estuvieron en `src/data/plates.ts` —que importa el buscador, un componente de cliente—,
los diecisiete caracteres se rearmaban desde la consola del navegador por mucho que la ficha
enseñara cuatro. El `server-only` convierte ese descuido en un error de compilación.
- `src/lib/plate-provider.ts` decide de dónde salen los datos y `src/app/api/placa/[placa]/route.ts`
  los sirve. Ver [De dónde salen los datos de la placa](#de-dónde-salen-los-datos-de-la-placa).
- `src/lib/teardown.ts` define las siete zonas del despiece y las cruza con el catálogo. Una pieza sin
  compatibilidades declaradas (líquido de frenos, por ejemplo) se marca como universal en vez de
  descartarse.
- `src/components/plate/vehicle-art.tsx` dibuja el vehículo. Ver [Imagen del vehículo](#imagen-del-vehículo).
- `src/components/plate/car-diagram.tsx` coloca los puntos del despiece sobre ese dibujo. Son botones
  HTML sobre el SVG, no elementos del dibujo, para que funcionen con teclado y lector de pantalla.

### Imagen del vehículo

Cuando la placa devuelve un vehículo, la ficha lo muestra dibujado: `VehicleArt` elige entre cuatro
siluetas (sedán, hatchback, SUV y pickup) según el campo `bodyType` y la pinta con el `color` del
padrón. Las mismas siluetas aparecen en miniatura en las placas de prueba y, en su variante de
esquema, en el despiece: así una Hilux se despieza con forma de pickup y no con la silueta de sedán
que antes servía para todos.

**Son ilustraciones, no fotografías, y la interfaz lo dice.** Una foto del modelo exacto exigiría
licenciarla y verificarla por marca, modelo y año; una foto equivocada en una tienda de repuestos
termina en una pieza que no calza. Lo que sí es verificable es lo que trae el padrón —carrocería y
color—, y eso es lo que se dibuja: alcanza para confirmar de un vistazo que la placa trajo el
vehículo correcto.

Dos detalles del dibujo que conviene conocer antes de tocarlo:

- **El eje delantero está clavado en `x = 105` y el suelo en `y = 150`.** Los puntos del despiece
  viven en `teardown.ts` con coordenadas fijas sobre el mismo lienzo de 400 × 190, así que una
  silueta que mueva la rueda delantera deja el punto de frenos en el aire. El eje trasero sí se
  mueve: ninguna zona lo usa de referencia y una doble cabina es más larga.
- **El fondo de la ilustración es claro a propósito.** La mitad del padrón son autos blancos o plata
  y la otra mitad negros o grafito; sobre negro, los oscuros desaparecen.

**Ninguna placa ni VIN corresponde a un vehículo real.** En producción la consulta debe resolverse
contra el servicio oficial (en Perú, SUNARP o el MTC): son datos personales de terceros y su
tratamiento exige convenio y base legal, además de registrar el consentimiento de quien consulta.

### De dónde salen los datos de la placa

La consulta no la hace el navegador: va a `/api/placa/[placa]`, y es esa ruta la que llama al
proveedor. Tres razones, en orden de importancia: el token del proveedor se queda en el servidor —es
un token que se cobra por consulta—, la caché sirve a todos los visitantes en vez de a uno solo, y un
límite por IP solo tiene sentido donde se ve la IP. La ruta cachea media hora en memoria del proceso
(500 placas, lo más viejo se cae primero), nunca guarda un error y acepta 20 consultas por minuto y
por IP.

El proveedor se elige con una variable de entorno. Sin configurar nada responde el padrón sintético,
así que quien clone el repositorio puede probar el flujo completo sin contratar nada:

```
PLATE_PROVIDER=padron          # por defecto: el padrón del repositorio
PLATE_PROVIDER=proveedor       # una API de consulta vehicular
PLATE_API_URL=https://ejemplo.pe/v1/placa/{placa}
PLATE_API_TOKEN=...
PLATE_API_LABEL=Nombre del proveedor
```

`{placa}` se sustituye por la placa normalizada. La respuesta se traduce a `VehicleRecord` en
`mapProviderVehicle`, que prueba varios nombres de campo (`marca`/`brand`/`make`, `anioModelo`/`anio`/
`year`, `serie`/`vin`…) porque los proveedores peruanos devuelven los mismos datos con nombres
distintos y ninguno publica un esquema estable. **Ese mapeo se escribió a partir de la forma
documentada de los endpoints, no de respuestas observadas:** al contratar el servicio hay que mirar
una respuesta real y ajustarlo. Es el único sitio que habría que tocar.

Si faltan marca, modelo o año, la consulta se considera fallida. El catálogo se filtra por esos tres
campos, y una ficha coja es peor que un «no encontrado» honesto.

### Por qué no se consulta SUNARP directamente

La pregunta aparece sola, así que conviene dejarla contestada: **el portal de SUNARP no se puede
consultar desde el servidor.** Su formulario está protegido con Cloudflare Turnstile —el campo oculto
`cf-turnstile-response` junto a «Verificación de seguridad»—, que solo emite su token tras comprobar
que hay una persona en un navegador real, y ese token va atado a esa sesión y a ese dominio. No es un
obstáculo que se rodee con una cabecera: es el mecanismo funcionando como debe, y saltárselo no es
una opción. Las vías legítimas a esos datos son dos: un proveedor con API, o la consulta que hace el
propio usuario en la página oficial.

### El puente manual hacia SUNARP

Esa segunda vía es `src/components/plate/sunarp-bridge.tsx`, y aparece cuando una placa no está en el
padrón o el proveedor falla. En los dos casos la pantalla es la misma a propósito: lo útil que
podemos ofrecer no es una disculpa, es la consulta oficial.

1. **«Copiar placa y abrir SUNARP»** deja la placa en el portapapeles y abre
   `consultavehicular.sunarp.gob.pe` en una pestaña nueva. El visitante pega, resuelve la
   verificación y busca. La consulta es gratuita y no pide registro. Si el portapapeles falla
   —permiso denegado, contexto no seguro—, la página se abre igual: la placa está escrita arriba.
2. **Un formulario para copiar el resultado**: marca, modelo y año son obligatorios porque el
   catálogo se filtra por ellos; color, carrocería, motor y número de serie son opcionales. El VIN,
   si se escribe, pasa por el dígito verificador antes de aceptarse y acto seguido se recorta a sus
   cuatro últimos caracteres: el número completo no entra en el estado de React ni sobrevive al
   envío del formulario. Nada de esto se envía a ningún servidor ni queda asociado a la cuenta.

Un vehículo que entra por aquí queda marcado como **declarado por el usuario**, y el aviso al pie de
la ficha lo dice con esas palabras: no lo hemos verificado, sirve para filtrar el catálogo y no como
constancia de nada. Son tres orígenes con tres niveles de confianza distintos —padrón de
demostración, proveedor y declaración del usuario— y cada uno tiene su propio aviso. En una tienda de
repuestos, presentar como comprobado un dato que nadie comprobó termina en una pieza que no calza.

La consulta oficial no informa combustible ni transmisión, así que `engine`, `fuel` y `transmission`
son opcionales en `VehicleRecord` y la ficha **omite las filas vacías** en vez de escribir «—». Lo
mismo con la carrocería y el color: si faltan, el pie de la ilustración avisa de que el dibujo es
genérico en lugar de decir «el color registrado (sin color registrado)». Y cuando no hay número de
serie, el panel negro explica dónde encontrarlo en el resultado de SUNARP.

## Cuentas y billetera con cashback

`src/lib/wallet.ts` define el programa en dos constantes, y de ahí sale todo lo que se muestra:

| Constante | Valor | Qué es |
|---|---|---|
| `CASHBACK_RATE` | **1%** | Sobre el monto de los repuestos ya con descuentos, sin el envío |
| `CASHBACK_CAP` | S/ 80 | Tope por pedido; al 1% recién muerde pasando los S/ 8 000 |

Es una sola tasa para todos. Hubo tres niveles —2.5%, 5% y 7% según el tipo de cuenta, el tamaño
del pedido y la proporción de repuestos alternativos— y el negocio los unificó. El tipo de cuenta
(`persona` o `mecanico`) se sigue guardando para la boleta o factura, pero ya no cambia lo que se
devuelve. Para volver a diferenciar hay que reponer la rama en `resolveCashback`.

Dos reglas de negocio quedaron fijadas en el código y conviene revisarlas: el saldo se aplica
primero a los repuestos y después al envío, y el cashback se calcula sobre el dinero realmente
pagado, descontando el saldo usado, para que la billetera no se retroalimente.

### Entrar como cliente

En `/cuenta` hay un botón **Entrar con la cuenta de prueba**, y los mismos datos se pueden escribir
a mano: `cliente@demo.gaudi.pe` / `clientedemo`. Viene con S/ 9.06 de saldo y tres movimientos para
que el área de cliente no se vea vacía.

La cuenta se define en `src/data/demo-account.ts` y `auth-provider.tsx` la siembra la primera vez
que se abre el sitio en cada navegador. Hace falta porque las cuentas viven en `localStorage`: una
creada en un equipo no existe en otro, así que sin esto no hay forma de enseñar el área de cliente
a nadie. **Se borra cuando entre el backend**, junto con el botón del formulario: una contraseña
publicada en el repositorio solo es admisible mientras no haya servidor ni datos de nadie detrás.

**Esto es una capa de demostración.** Las cuentas viven en `localStorage` del navegador. Las
contraseñas se derivan con PBKDF2 (150 mil iteraciones, SHA-256, sal por usuario) y nunca se guardan
en claro, pero cualquiera con las herramientas de desarrollo puede leer o editar el saldo. No es
seguridad real. Al conectar la API, `src/components/auth/auth-provider.tsx` debe pasar a llamar al
backend y el saldo debe calcularse y validarse en el servidor.

## Favoritos

`src/components/favorites/` guarda una lista de identificadores de producto en `localStorage`
(`gaudi-favorites-v1`) y la expone en `/favoritos`. El corazón aparece sobre cada tarjeta del
catálogo y en la ficha; la cabecera lleva el contador.

Se guardan identificadores y no productos a propósito: el catálogo se regenera, y una copia del
producto quedaría desactualizada en precio y stock. Al leer se descartan los que ya no existen, para
que un repuesto descatalogado no rompa la página.

Como el carrito, es por navegador y no viaja con la cuenta. Cuando entre el backend, la lista
debería colgar del usuario para que se vea también desde el celular.

## El catálogo: cuadrícula y lista

`/catalogo` se ve en rejilla de tarjetas o en filas, y la vista viaja en la URL
(`?vista=lista`), no en el estado del componente: así se puede enlazar y compartir, el botón atrás
funciona, y los filtros y la paginación la conservan. La fila (`ProductRow`) existe para comparar:
en una rejilla hay que saltar la vista entre tarjetas para enfrentar dos precios, y en una fila los
importes caen en la misma columna.

## El panel: qué funciona y qué no

El panel de `/admin` lee y escribe en la base, pero no está terminado. La diferencia entre lo que
funciona y lo que no es visible, no hay que adivinarla:

- **Escribe en la base**: el estado de un pedido y el stock de un producto, ambos con su registro de
  auditoría. Ver [Lo que el panel ya escribe](#lo-que-el-panel-ya-escribe).
- **Lee de la base**: las tablas de pedidos y productos, el stock crítico y los contadores por
  estado. Las cifras del gráfico de ventas siguen siendo inventadas, porque todavía no hay ventas.
- **Funciona sin servidor**: los dos botones de exportar, que arman el CSV en el navegador con
  `ExportCsvButton` (separador `;` y BOM, porque el destino es Excel en español).
- **Reservado para la fase 2**: crear o editar productos, importar CSV, ver el detalle de un pedido,
  el buscador del panel y las notificaciones. Se muestran deshabilitados y con el motivo en el
  tooltip (`PendingAction`). Un botón que se deja pulsar y no hace nada se lee como un panel roto;
  uno deshabilitado que explica por qué, como un panel a medio construir, que es lo que es.
- **No tiene autenticación.** Se entra escribiendo `/admin`: no hay usuario, ni contraseña, ni
  middleware. El nombre «Administrador» de la cabecera está escrito a mano. Mientras el panel solo
  enseñaba datos de muestra daba igual; ahora escribe en la base, así que la autenticación tiene que
  entrar antes de que esto toque un dominio público.

## Cupones de prueba

`FRENOS20` (20 % en frenos) y `BIENVENIDO10` (10 % general), definidos en `cart-provider.tsx`.

## Facturación electrónica

El plano arquitectónico del sistema de emisión SUNAT (UBL 2.1) está en
[docs/arquitectura-facturacion-electronica.md](docs/arquitectura-facturacion-electronica.md):
componentes, DDL de PostgreSQL, máquina de estados del comprobante, estrategia de correlativos y
contratos REST. Todavía no hay código: ese documento es el acuerdo previo.

## Siguientes fases

1. API (NestJS + PostgreSQL) con los módulos de catálogo, pedidos, inventario, clientes y pagos.
2. Autenticación de clientes y del panel, con roles.
3. Integraciones: pasarela de pago, couriers, facturación electrónica SUNAT, correo transaccional.
