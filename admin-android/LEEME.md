# GAUDI Admin · app Android

El panel de administración de GAUDI como aplicación nativa. Kotlin, Jetpack
Compose y Room, con datos sintéticos y una conexión opcional al sitio web.

Vive dentro del repositorio de la tienda, en `admin-android/`, porque las dos
mitades comparten vocabulario: los estados de pedido, los tipos de comprobante
y la forma de un producto son los mismos de `src/lib/types.ts`. Cuando cambie
uno hay que cambiar el otro, y tenerlos en repositorios distintos sería pedir
que se separen.

## Qué hace

Cuatro pestañas, que son las tres pantallas del panel web que hoy funcionan
contra Postgres, más los ajustes de la app:

- **Resumen.** Ventas de hoy contra ayer, pedidos pendientes desglosados,
  ticket promedio, productos bajo mínimo y el gráfico de catorce días. Debajo,
  la cola de trabajo —lo que hay que tocar hoy, con el botón de su paso
  siguiente— y lo que hay que reponer, con saltos de +1, +5 y +10.
- **Pedidos.** Filtros por estado con el recuento dentro de cada uno,
  agrupados por día. El detalle trae las líneas, el desglose del IGV, el
  historial de cambios y los botones para avanzar o cancelar.
- **Catálogo.** Búsqueda por nombre, SKU o marca —sin tildes y sin distinguir
  mayúsculas—, filtros de «bajo mínimo» y «sin precio», ajuste de stock con
  − / + y carga de precios. Un precio de marcador se enseña tachado: nadie
  debería cobrarlo.
- **Ajustes.** La dirección de la tienda, probar la conexión, traer datos y
  regenerar la maqueta.

## Cómo compilarla

Hace falta el SDK de Android y un JDK 17 o 21. Un JDK más nuevo no sirve:
Gradle 8.14 y el plugin de Android 8.7 no admiten Java 25 ni 26.

`local.properties` no se versiona —cada equipo tiene sus rutas—, así que en una
máquina nueva hay que crearlo antes del primer build, o Gradle corta con «SDK
location not found» sin decir qué falta:

```
sdk.dir=C:/ruta/al/Android/Sdk
org.gradle.java.home=C:/ruta/al/jdk-21
```

La segunda línea sobra si el `java` del sistema ya es un 17 o un 21. Después:

```
cd admin-android
./gradlew installDebug
```

Los intermedios de compilación salen a `C:/gaudi-build` y no a `build/`. El
motivo está en `gradle.properties`: el proyecto está dentro de una carpeta de
OneDrive, y dejar que el sincronizador persiga miles de archivos que se
reescriben en cada build vuelve la compilación lentísima y falla de vez en
cuando con un archivo bloqueado. Para cambiar la ruta, `gaudi.buildDir`.

## Cómo está armada

```
modelo/      El vocabulario. Soles en céntimos, estados, Producto, Pedido.
datos/
  local/     Room: entidades, consultas, la base y la semilla sintética.
  remoto/    El cliente HTTP de la tienda y el sincronizador.
  Repositorio.kt   La única puerta por la que la interfaz pide datos.
ui/          Compose: tema, navegación y una carpeta por pantalla.
```

Tres decisiones que conviene conocer antes de tocar nada:

**El dinero va en céntimos enteros.** `Soles` es un `value class` sobre `Long`.
La app es la cara móvil de un sistema que emite boletas y facturas, y en un
comprobante la suma de las líneas tiene que dar exactamente el total. Con
decimales en coma flotante, 19.90 × 3 da 59.699999999999996, y el redondeo que
lo tapa se acumula hasta que un pedido de veinte líneas descuadra en un
céntimo. Un céntimo de diferencia en una factura es un problema con SUNAT.

**La interfaz siempre lee de Room, nunca de la red.** También cuando los datos
vinieron del servidor: el sincronizador los deja en la base y las pantallas
leen de ahí. Un panel de almacén se usa donde la wifi llega mal, y una
pantalla que depende de que la petición conteste es una pantalla que se queda
en blanco justo cuando hace falta. Lo que falla sin red es el botón de traer,
no la app.

**Las lecturas son `Flow` y las escrituras devuelven `Resultado`.** Room vuelve
a ejecutar las consultas cuando cambia una tabla, así que ajustar un stock
repinta la lista, el contador de stock crítico y el resumen sin que nadie tire
de refrescar. Y las escrituras fallan de verdad —stock que quedaría negativo,
pedido que ya no está— con un mensaje en castellano que se enseña tal cual.

## La conexión con la tienda

**Lo que funciona.** Traer el catálogo y los pedidos, desde
`/api/volcado-datos`. Es el endpoint que ya existe en el proyecto web para
sembrar Postgres. Devuelve 404 fuera de desarrollo, a propósito: es el catálogo
completo con costos de reposición. Así que esta lectura sirve para trabajar con
datos reales en la red local, no en producción.

Desde un teléfono físico hay que poner la IP del PC en la wifi, no
`localhost`: para el teléfono, localhost es él mismo. La excepción de tráfico
sin cifrar para direcciones de red local está en
`res/xml/configuracion_de_red.xml`, y solo cubre eso.

**Lo que no está.** Escribir. Cambiar el estado de un pedido, ajustar un stock
o fijar un precio se queda en el teléfono. Para que llegue al servidor hacen
falta dos cosas que la tienda todavía no tiene:

1. Endpoints de administración. Las acciones ya existen como funciones de
   servidor en `src/app/admin/acciones.ts` (`avanzarPedido`, `ajustarStock`,
   `fijarPrecio`), pero son acciones de React, no una API que pueda llamar un
   cliente externo.
2. Autenticación. Hoy al panel web se entra por la URL, sin usuario — está
   anotado como pendiente en `acciones.ts` y en el README de la tienda. Abrir
   esas escrituras a la red antes de que haya a quién preguntarle si quien
   llama tiene permiso sería construir un agujero.

Cuando existan, la pieza que entra es una implementación más de
`Repositorio`, y ninguna pantalla se enterará. Eso es justamente para lo que
está esa interfaz.

## Pendientes antes de que esto sea un producto

- `BaseDatos` usa `fallbackToDestructiveMigration()`. En una app instalada eso
  borra datos ante cualquier cambio de esquema. Hay que escribir migraciones.
- No hay tema oscuro. Está decidido así por ahora, y el motivo está en
  `ui/tema/Tema.kt`: los seis colores de estado hay que revisarlos uno a uno
  para que «stock crítico» siga leyéndose como una alarma.
- No hay pruebas. Los sitios que las piden primero son `Soles` (el redondeo),
  `Semilla` (que las catorce fechas salgan bien) y `RepositorioLocal.ajustarStock`
  (que no deje el stock en negativo).
- El icono es un disco de freno vectorial hecho a mano. Cumple, pero si el
  negocio tiene un logotipo, va ahí.
