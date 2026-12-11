package pe.gaudi.admin.ui.productos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pe.gaudi.admin.modelo.Producto
import pe.gaudi.admin.ui.comun.MarcaDeStock
import pe.gaudi.admin.ui.comun.MarcaSinPrecio
import pe.gaudi.admin.ui.comun.Tarjeta
import pe.gaudi.admin.ui.comun.Vacio
import pe.gaudi.admin.ui.tema.Ambar
import pe.gaudi.admin.ui.tema.Apagado
import pe.gaudi.admin.ui.tema.Granate
import pe.gaudi.admin.ui.tema.Linea
import pe.gaudi.admin.ui.tema.RojoSuave
import pe.gaudi.admin.ui.tema.Verde

@Composable
fun ProductosPantalla(
    estado: EstadoDeLosProductos,
    escrito: String,
    alEscribir: (String) -> Unit,
    alAlternarBajoMinimo: () -> Unit,
    alAlternarSinPrecio: () -> Unit,
    alAjustar: (Producto, Int) -> Unit,
    alFijarPrecio: (Producto, String) -> Unit,
) {
    var editando by remember { mutableStateOf<Producto?>(null) }

    Column {
        OutlinedTextField(
            value = escrito,
            onValueChange = alEscribir,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            placeholder = { Text("Buscar por nombre, SKU o marca") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (escrito.isNotEmpty()) {
                    IconButton(onClick = { alEscribir("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Borrar la búsqueda")
                    }
                }
            },
            singleLine = true,
        )

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            FilterChip(
                selected = estado.filtro.soloBajoMinimo,
                onClick = alAlternarBajoMinimo,
                label = { Text("Bajo mínimo") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = RojoSuave),
            )
            FilterChip(
                selected = estado.filtro.soloSinPrecio,
                onClick = alAlternarSinPrecio,
                label = { Text("Sin precio") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = RojoSuave),
            )
        }

        Text(
            text = when {
                !estado.listo -> " "
                estado.lista.size == 1 -> "1 producto"
                else -> "${estado.lista.size} productos"
            },
            style = MaterialTheme.typography.labelSmall,
            color = Apagado,
            modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp),
        )

        if (estado.listo && estado.lista.isEmpty()) {
            Vacio(
                titulo = "Nada que coincida",
                explicacion = if (escrito.isNotBlank()) {
                    "No hay piezas que coincidan con «$escrito». Prueba con el SKU o con menos palabras."
                } else {
                    "Quita los filtros para ver el catálogo completo."
                },
                icono = Icons.Filled.Inventory2,
            )
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 16.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            items(estado.lista, key = { it.id }) { producto ->
                FilaDeProducto(
                    producto = producto,
                    alAjustar = alAjustar,
                    alEditarPrecio = { editando = producto },
                )
            }
        }
    }

    val enEdicion = editando
    if (enEdicion != null) {
        DialogoDePrecio(
            producto = enEdicion,
            alCerrar = { editando = null },
            alGuardar = { valor ->
                editando = null
                alFijarPrecio(enEdicion, valor)
            },
        )
    }
}

@Composable
private fun FilaDeProducto(
    producto: Producto,
    alAjustar: (Producto, Int) -> Unit,
    alEditarPrecio: () -> Unit,
) {
    Tarjeta(
        relleno = 12.dp,
        acento = when {
            producto.agotado -> Granate.copy(alpha = 0.3f)
            producto.bajoMinimo -> Ambar.copy(alpha = 0.3f)
            else -> Linea
        },
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    producto.nombre,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${producto.sku} · ${producto.marca} · ${producto.origen.etiqueta}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Apagado,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // La fila de marcas solo existe si hay algo que marcar. Un
                // Row vacío con su Spacer delante suma altura en las 48
                // tarjetas para no enseñar nada en la mayoría.
                if (producto.bajoMinimo || producto.precioEstimado) {
                    Spacer(Modifier.height(5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        MarcaDeStock(producto.stock, producto.stockMinimo)
                        if (producto.precioEstimado) MarcaSinPrecio()
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            /*
             * El precio entero es el botón, en vez de un TextButton debajo.
             *
             * Un TextButton impone 40 dp de alto mínimo, y como esta columna
             * es la más alta de la fila, esos 40 dp estiraban toda la tarjeta
             * y dejaban un hueco muerto bajo el nombre. En el teléfono de la
             * tienda eso significaba ver tres productos de los cuarenta y
             * ocho sin desplazar. Tocando el bloque entero el área pulsable
             * sigue siendo holgada y la tarjeta encoge un tercio.
             */
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "Cambiar el precio", onClick = alEditarPrecio)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Text(
                    producto.precio.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    // Un precio que no es un precio no se enseña como si lo
                    // fuera: tachado y en gris, para que nadie lo cobre.
                    color = if (producto.precioEstimado) Apagado else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (producto.precioEstimado) TextDecoration.LineThrough else null,
                )
                Text(
                    if (producto.precioEstimado) "cargar precio" else "cambiar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                val margen = producto.margen
                if (margen != null) {
                    Text(
                        "margen ${Math.round(margen * 100)} %",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (margen < 0.2) Ambar else Verde,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Stock", style = MaterialTheme.typography.bodySmall, color = Apagado)
            Spacer(Modifier.width(10.dp))

            IconButton(
                onClick = { alAjustar(producto, -1) },
                enabled = producto.stock > 0,
                modifier = Modifier.size(34.dp),
            ) { Icon(Icons.Filled.Remove, contentDescription = "Restar una unidad") }

            Text(
                producto.stock.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = when {
                    producto.agotado -> Granate
                    producto.bajoMinimo -> Ambar
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.padding(horizontal = 8.dp),
            )

            IconButton(
                onClick = { alAjustar(producto, 1) },
                modifier = Modifier.size(34.dp),
            ) { Icon(Icons.Filled.Add, contentDescription = "Sumar una unidad") }

            Spacer(Modifier.width(6.dp))
            Text(
                "mín. ${producto.stockMinimo}",
                style = MaterialTheme.typography.labelSmall,
                color = Apagado,
            )
            Spacer(Modifier.weight(1f))
            // Los saltos de caja, para recibir mercadería sin pulsar diez veces.
            listOf(5, 10).forEach { cuantos ->
                TextButton(
                    onClick = { alAjustar(producto, cuantos) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) { Text("+$cuantos", style = MaterialTheme.typography.labelMedium) }
            }
        }
    }
}

@Composable
private fun DialogoDePrecio(
    producto: Producto,
    alCerrar: () -> Unit,
    alGuardar: (String) -> Unit,
) {
    // Si ya hay un precio decidido, se parte de él; si es un marcador, se parte
    // en blanco, porque arrastrar el marcador invita a confirmarlo sin mirar.
    var valor by remember {
        mutableStateOf(if (producto.precioEstimado) "" else producto.precio.soloCifra().replace(",", ""))
    }

    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(if (producto.precioEstimado) "Cargar precio" else "Cambiar precio") },
        text = {
            Column {
                Text(
                    producto.nombre,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    producto.sku,
                    style = MaterialTheme.typography.bodySmall,
                    color = Apagado,
                )
                producto.costo?.let { costo ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Costo de reposición: $costo",
                        style = MaterialTheme.typography.bodySmall,
                        color = Apagado,
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = valor,
                    onValueChange = { valor = it },
                    label = { Text("Precio de venta en soles") },
                    placeholder = { Text("189.90") },
                    prefix = { Text("S/ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "El precio incluye IGV, como en la tienda.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Apagado,
                )
            }
        },
        confirmButton = {
            Button(onClick = { alGuardar(valor) }, enabled = valor.isNotBlank()) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } },
    )
}
