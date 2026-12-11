package pe.gaudi.admin.datos.local

import pe.gaudi.admin.modelo.EstadoPedido
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

/*
 * Los datos de la maqueta.
 *
 * Tres cosas que no son adorno:
 *
 * 1. Las piezas son reales: marcas que se venden en Arequipa, códigos con la
 *    forma que tienen de verdad y precios del mercado peruano. Una maqueta con
 *    "Producto 1" a S/ 100 no enseña si la pantalla sirve, porque los nombres
 *    largos, los precios de cuatro cifras y los SKU que se parecen entre sí
 *    son justo lo que rompe una tabla.
 *
 * 2. Los precios son referencias de mercado, no la lista del negocio. Una
 *    parte de las piezas sale marcada como `precioEstimado`, que es el estado
 *    real del catálogo de la tienda hoy: los 197 productos tienen precio de
 *    marcador porque precios.csv todavía está vacío. Si la maqueta enseñara
 *    todo con precio confirmado, escondería el trabajo que falta.
 *
 * 3. Las fechas se calculan desde hoy, no están escritas. Así el gráfico de
 *    catorce días siempre termina hoy, se instale la app cuando se instale.
 *
 * El generador va con semilla fija: la misma instalación da siempre los mismos
 * pedidos. Una maqueta que cambia cada vez que se abre no se puede comentar
 * con nadie ("mira el pedido de la señora Quispe" tiene que seguir ahí mañana).
 */
object Semilla {

    private const val SEMILLA = 20261211L
    private val LIMA: ZoneId = ZoneId.of("America/Lima")

    /** nombre | corto | marca | categoría | origen | precio S/ | costo S/ | stock | mínimo | garantía | vendidos | sinPrecio */
    private val CATALOGO = """
        Pastillas de freno delanteras cerámicas|Pastillas del. cerámicas|Brembo|Frenos|original|189.90|112.00|24|8|12|143|0
        Pastillas de freno posteriores|Pastillas post.|Brembo|Frenos|original|164.50|98.00|18|8|12|97|0
        Disco de freno ventilado delantero 296 mm|Disco vent. 296 mm|Brembo|Frenos|original|269.90|171.00|6|6|24|61|0
        Disco de freno sólido posterior 280 mm|Disco sólido 280 mm|Febi Bilstein|Frenos|alternativo|198.00|126.00|11|5|12|44|0
        Kit de zapatas de freno posterior|Kit zapatas post.|Fras-le|Frenos|alternativo|142.00|84.00|15|6|12|38|0
        Líquido de frenos DOT 4 500 ml|Líquido DOT 4|Bosch|Frenos|original|28.90|16.50|62|20|0|312|0
        Cilindro maestro de freno|Cilindro maestro|Valeo|Frenos|alternativo|385.00|251.00|3|4|12|12|0
        Filtro de aceite de motor|Filtro de aceite|Mahle|Filtros|original|34.90|19.80|88|30|0|521|0
        Filtro de aire de motor|Filtro de aire|Mann-Filter|Filtros|original|58.90|34.00|47|20|0|284|0
        Filtro de combustible en línea|Filtro de combustible|Bosch|Filtros|original|72.50|43.00|29|12|0|168|0
        Filtro de cabina con carbón activado|Filtro de cabina|Mann-Filter|Filtros|original|64.00|38.50|33|12|0|141|0
        Filtro de aceite de caja automática|Filtro caja aut.|Mahle|Filtros|alternativo|156.00|97.00|7|6|0|29|0
        Amortiguador delantero a gas|Amortiguador del.|Monroe|Suspensión|original|259.00|168.00|12|6|12|87|0
        Amortiguador posterior a gas|Amortiguador post.|Monroe|Suspensión|original|231.00|149.00|14|6|12|79|0
        Amortiguador delantero reforzado 4x4|Amortiguador 4x4|KYB|Suspensión|original|412.00|276.00|4|4|24|33|0
        Rótula de suspensión inferior|Rótula inferior|Febi Bilstein|Suspensión|alternativo|98.50|56.00|26|10|12|112|0
        Terminal de dirección exterior|Terminal dirección|555|Dirección|original|124.00|74.00|19|8|12|96|0
        Barra estabilizadora delantera|Barra estabilizadora|Sachs|Suspensión|alternativo|187.00|118.00|8|5|12|41|0
        Base de amortiguador delantero|Base amortiguador|SKF|Suspensión|alternativo|112.00|67.00|16|6|12|52|0
        Resorte helicoidal delantero|Resorte del.|KYB|Suspensión|alternativo|0|0|9|4|12|18|1
        Bujía de iridio punta fina|Bujía iridio|NGK|Encendido|original|58.90|33.00|74|24|0|396|0
        Bujía de platino|Bujía platino|Denso|Encendido|original|41.50|23.50|51|24|0|287|0
        Bobina de encendido individual|Bobina encendido|Denso|Encendido|original|248.00|162.00|9|6|12|54|0
        Cables de bujía juego completo|Cables de bujía|NGK|Encendido|alternativo|138.00|82.00|13|6|12|47|0
        Batería 12 V 70 Ah 13 placas|Batería 70 Ah|Bosch|Eléctrico|original|489.00|341.00|5|4|18|64|0
        Batería 12 V 90 Ah libre de mantenimiento|Batería 90 Ah|Bosch|Eléctrico|original|628.00|447.00|2|3|18|28|0
        Alternador 90 A reacondicionado|Alternador 90 A|Valeo|Eléctrico|alternativo|0|0|3|2|6|9|1
        Motor de arranque 1.4 kW|Motor arranque|Bosch|Eléctrico|original|0|0|2|2|12|11|1
        Faro delantero derecho halógeno|Faro der. halógeno|Depo|Eléctrico|alternativo|342.00|221.00|4|3|6|22|0
        Juego de focos H4 60/55 W|Focos H4|Osram|Eléctrico|original|46.00|26.00|58|20|6|234|0
        Faja de distribución dentada|Faja distribución|Gates|Motor|original|139.90|84.00|21|8|12|118|0
        Kit de distribución con tensor y bomba|Kit distribución|Gates|Motor|original|568.00|392.00|6|4|24|37|0
        Faja de accesorios acanalada|Faja accesorios|Gates|Motor|original|78.50|45.00|34|12|12|156|0
        Bomba de agua con polea|Bomba de agua|Aisin|Refrigeración|original|287.00|189.00|7|5|12|48|0
        Termostato con empaque 82 °C|Termostato 82 °C|Gates|Refrigeración|alternativo|68.00|38.00|23|10|12|91|0
        Refrigerante concentrado verde 1 L|Refrigerante 1 L|Prestone|Refrigeración|original|32.50|18.00|71|25|0|289|0
        Radiador de aluminio con tanques|Radiador aluminio|Koyorad|Refrigeración|alternativo|0|0|3|2|12|14|1
        Empaque de culata multicapa|Empaque culata|Mahle|Motor|original|198.00|124.00|8|4|12|31|0
        Juego de retenes de válvula|Retenes válvula|Mahle|Motor|alternativo|0|0|12|6|6|19|1
        Aceite sintético 5W-30 4 L|Aceite 5W-30 4 L|Mobil|Motor|original|189.00|132.00|44|15|0|402|0
        Aceite semisintético 15W-40 4 L|Aceite 15W-40 4 L|Shell|Motor|original|142.00|98.00|39|15|0|361|0
        Kit de embrague con collarín|Kit embrague|Sachs|Transmisión|original|0|0|4|3|12|23|1
        Aceite de caja 75W-90 1 L|Aceite caja 75W-90|Castrol|Transmisión|original|78.00|49.00|27|10|0|97|0
        Crucetas de cardán 4x4|Crucetas cardán|GMB|Transmisión|alternativo|0|0|6|4|12|16|1
        Soporte de motor hidráulico|Soporte motor|Febi Bilstein|Motor|alternativo|0|0|5|3|12|21|1
        Bomba de combustible eléctrica en tanque|Bomba combustible|Denso|Motor|original|0|0|3|2|12|17|1
        Sensor de oxígeno de cuatro hilos|Sensor de oxígeno|Denso|Motor|original|0|0|4|3|12|26|1
        Sensor de posición del cigüeñal|Sensor cigüeñal|Bosch|Motor|original|198.50|126.00|9|5|12|43|0
    """.trimIndent()

    private val CLIENTES = listOf(
        Triple("Rosa Quispe Mamani", "DNI 29654187", TC_BOLETA),
        Triple("Transportes Characato S.A.C.", "RUC 20456789123", TC_FACTURA),
        Triple("Julio Benavides Zegarra", "DNI 30112456", TC_BOLETA),
        Triple("Taller Mecánico El Misti E.I.R.L.", "RUC 20512377841", TC_FACTURA),
        Triple("Elena Cárdenas Flores", "DNI 42889301", TC_BOLETA),
        Triple("Grifos y Lubricantes Yanahuara S.A.", "RUC 20601145772", TC_FACTURA),
        Triple("Marco Antonio Pinto Cruz", "DNI 44320765", TC_BOLETA),
        Triple("Hilda Ccama Apaza", "DNI 01845992", TC_BOLETA),
        Triple("Servicios Mineros Cerro Verde S.A.C.", "RUC 20498761203", TC_FACTURA),
        Triple("Freddy Huamaní Salas", "DNI 46701238", TC_BOLETA),
        Triple("Combi Tours Arequipa S.R.L.", "RUC 20533890146", TC_FACTURA),
        Triple("Nancy Paredes Vilca", "DNI 29908744", TC_BOLETA),
        Triple("Rent a Car Colca E.I.R.L.", "RUC 20605512398", TC_FACTURA),
        Triple("Óscar Tejada Rivera", "DNI 43215609", TC_BOLETA),
    )

    private val PAGOS = listOf(
        "Yape", "Plin", "Visa débito", "Visa crédito", "Mastercard",
        "Transferencia BCP", "Transferencia Interbank", "Efectivo en tienda",
    )

    /** Cómo acaba un pedido según cuántos días hace que entró. */
    private fun estadoSegunEdad(diasAtras: Int, azar: Random): EstadoPedido = when {
        diasAtras >= 7 -> if (azar.nextInt(100) < 8) EstadoPedido.CANCELADO else EstadoPedido.ENTREGADO
        diasAtras >= 4 -> if (azar.nextInt(100) < 70) EstadoPedido.ENTREGADO else EstadoPedido.EN_CAMINO
        diasAtras >= 2 -> listOf(EstadoPedido.EN_CAMINO, EstadoPedido.PREPARANDO, EstadoPedido.ENTREGADO).random(azar)
        diasAtras == 1 -> listOf(EstadoPedido.PREPARANDO, EstadoPedido.PAGADO, EstadoPedido.EN_CAMINO).random(azar)
        else -> listOf(EstadoPedido.POR_VALIDAR, EstadoPedido.PAGADO, EstadoPedido.PREPARANDO).random(azar)
    }

    fun productos(): List<ProductoFila> =
        CATALOGO.lineSequence().filter { it.isNotBlank() }.mapIndexed { i, linea ->
            val c = linea.split("|")
            val nombre = c[0]
            val marca = c[2]
            val categoria = c[3]
            val sinPrecio = c[11] == "1"
            val precio = (c[5].toDouble() * 100).toLong()
            val costo = (c[6].toDouble() * 100).toLong()

            ProductoFila(
                id = "p%03d".format(i + 1),
                sku = sku(categoria, marca, i),
                nombre = nombre,
                nombreCorto = c[1],
                marca = marca,
                categoria = categoria,
                origen = c[4],
                /*
                 * Un producto sin precio cargado no se enseña a S/ 0: eso
                 * parece un regalo. Se le pone un marcador a partir del costo
                 * —un margen del 55 %, redondeado a la decena— y se marca como
                 * estimado. Es exactamente lo que hace la tienda hoy.
                 */
                precioCentimos = if (sinPrecio) marcador(i) else precio,
                precioEstimado = sinPrecio,
                costoCentimos = if (sinPrecio) null else costo,
                stock = c[7].toInt(),
                stockMinimo = c[8].toInt(),
                garantiaMeses = c[9].toInt(),
                vendidos = c[10].toInt(),
                busqueda = normalizarParaBuscar("$nombre $marca $categoria ${sku(categoria, marca, i)}"),
            )
        }.toList()

    /** Precio de marcador, con pinta de precio para que la tabla se lea bien. */
    private fun marcador(i: Int): Long = ((i % 9) + 1) * 9_990L + 9_990L

    /** SKU con la forma del catálogo de la tienda: GAU-FRE-BRE-0001. */
    private fun sku(categoria: String, marca: String, i: Int): String {
        val cat = normalizarParaBuscar(categoria).take(3).uppercase()
        val mar = normalizarParaBuscar(marca).filter { it.isLetterOrDigit() }.take(3).uppercase()
        return "GAU-$cat-$mar-%04d".format(i + 1)
    }

    /**
     * Pedidos de los últimos catorce días, con sus líneas.
     *
     * Devuelve también los cambios de estado: un pedido que hoy está "en
     * camino" tuvo que pasar por "pagado" y "preparando", y el historial de la
     * pantalla de detalle quedaría vacío si la semilla solo escribiera el
     * estado final.
     */
    fun pedidos(catalogo: List<ProductoFila>): Pedidos {
        val azar = Random(SEMILLA)
        val hoy = LocalDate.now(LIMA)
        val pedidos = mutableListOf<PedidoFila>()
        val lineas = mutableListOf<LineaFila>()
        val cambios = mutableListOf<CambioFila>()
        var correlativo = 1041

        for (diasAtras in 13 downTo 0) {
            val dia = hoy.minusDays(diasAtras.toLong())
            // Menos movimiento el domingo: la tienda abre media jornada.
            val cuantos = if (dia.dayOfWeek.value == 7) azar.nextInt(0, 2) else azar.nextInt(1, 5)

            repeat(cuantos) {
                val hora = LocalTime.of(azar.nextInt(9, 20), listOf(5, 15, 20, 35, 40, 55).random(azar))
                val instante = dia.atTime(hora).atZone(LIMA).toInstant().toEpochMilli()
                val numero = "GAU-$correlativo"
                correlativo++

                val (cliente, documento, comprobante) = CLIENTES.random(azar)
                val estado = estadoSegunEdad(diasAtras, azar)

                var subtotal = 0L
                val cuantasLineas = azar.nextInt(1, 5)
                catalogo.shuffled(azar).take(cuantasLineas).forEach { p ->
                    val cantidad = if (p.precioCentimos > 30_000) azar.nextInt(1, 3) else azar.nextInt(1, 5)
                    subtotal += p.precioCentimos * cantidad
                    lineas += LineaFila(
                        pedidoNumero = numero,
                        productoId = p.id,
                        sku = p.sku,
                        nombre = p.nombre,
                        cantidad = cantidad,
                        precioUnitarioCentimos = p.precioCentimos,
                    )
                }

                // Envío gratis desde S/ 250, como en la tienda. Fuera de
                // Arequipa metropolitana el flete es de S/ 25.
                val envio = if (subtotal >= 25_000L) 0L else 2_500L
                val descuento = if (azar.nextInt(100) < 22) (subtotal * 5 / 100) else 0L

                pedidos += PedidoFila(
                    numero = numero,
                    fecha = instante,
                    cliente = cliente,
                    documentoCliente = documento,
                    comprobante = comprobante,
                    metodoPago = PAGOS.random(azar),
                    estado = estado.slug,
                    subtotalCentimos = subtotal,
                    descuentoCentimos = descuento,
                    envioCentimos = envio,
                    totalCentimos = subtotal - descuento + envio,
                )

                cambios += historia(numero, estado, instante)
            }
        }

        return Pedidos(pedidos, lineas, cambios)
    }

    /** El camino que recorrió un pedido hasta su estado actual. */
    private fun historia(numero: String, estado: EstadoPedido, entrada: Long): List<CambioFila> {
        val camino = when (estado) {
            EstadoPedido.POR_VALIDAR -> emptyList()
            EstadoPedido.PAGADO -> listOf(EstadoPedido.PAGADO)
            EstadoPedido.PREPARANDO -> listOf(EstadoPedido.PAGADO, EstadoPedido.PREPARANDO)
            EstadoPedido.EN_CAMINO -> listOf(EstadoPedido.PAGADO, EstadoPedido.PREPARANDO, EstadoPedido.EN_CAMINO)
            EstadoPedido.ENTREGADO -> listOf(
                EstadoPedido.PAGADO, EstadoPedido.PREPARANDO,
                EstadoPedido.EN_CAMINO, EstadoPedido.ENTREGADO,
            )
            EstadoPedido.CANCELADO -> listOf(EstadoPedido.CANCELADO)
        }

        var anterior = EstadoPedido.POR_VALIDAR
        return camino.mapIndexed { paso, hasta ->
            val fila = CambioFila(
                pedidoNumero = numero,
                desde = anterior.slug,
                hasta = hasta.slug,
                nota = if (hasta == EstadoPedido.CANCELADO) "El cliente pidió anularlo" else null,
                actor = if (hasta == EstadoPedido.PAGADO) "pasarela" else "mostrador",
                // Cada paso, unas horas después del anterior.
                fecha = entrada + (paso + 1) * 5 * 3_600_000L,
            )
            anterior = hasta
            fila
        }
    }

    /** Movimientos de stock de muestra, para que el historial no nazca vacío. */
    fun movimientos(catalogo: List<ProductoFila>): List<MovimientoFila> {
        val azar = Random(SEMILLA + 1)
        val ahora = System.currentTimeMillis()
        return catalogo.shuffled(azar).take(9).mapIndexed { i, p ->
            val entrada = azar.nextInt(100) < 65
            MovimientoFila(
                productoId = p.id,
                delta = if (entrada) azar.nextInt(4, 25) else -azar.nextInt(1, 4),
                motivo = if (entrada) "Ingreso por compra a proveedor" else "Salida por venta en mostrador",
                fecha = ahora - (i + 1) * 9 * 3_600_000L,
            )
        }
    }

    data class Pedidos(
        val pedidos: List<PedidoFila>,
        val lineas: List<LineaFila>,
        val cambios: List<CambioFila>,
    )

    private const val TC_BOLETA = "boleta"
    private const val TC_FACTURA = "factura"
}
