package pe.gaudi.admin.ui.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pe.gaudi.admin.ui.comun.Rotulo
import pe.gaudi.admin.ui.comun.Tarjeta
import pe.gaudi.admin.ui.tema.Ambar
import pe.gaudi.admin.ui.tema.Apagado
import pe.gaudi.admin.ui.tema.Granate
import pe.gaudi.admin.ui.tema.Verde

@Composable
fun AjustesPantalla(
    estado: EstadoDeLosAjustes,
    alProbar: (String) -> Unit,
    alTraer: () -> Unit,
    alVolverALaMaqueta: () -> Unit,
) {
    // El campo se inicializa con lo guardado y luego vive por su cuenta: si se
    // reescribiera desde el estado en cada recomposición, el cursor saltaría al
    // final mientras se escribe.
    var direccion by remember(estado.direccion) { mutableStateOf(estado.direccion) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Tarjeta {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (estado.datosDeLaTienda) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = if (estado.datosDeLaTienda) Verde else Ambar,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(9.dp))
                Column {
                    Text(
                        if (estado.datosDeLaTienda) "Datos de la tienda" else "Datos de muestra",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        if (estado.datosDeLaTienda) {
                            "Lo que se ve salió del catálogo real."
                        } else {
                            "Piezas y pedidos inventados, no son ventas reales."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Apagado,
                    )
                }
            }
        }

        Tarjeta {
            Rotulo("Conexión con la tienda")
            Spacer(Modifier.height(8.dp))
            Text(
                "La dirección del sitio GAUDI en la red local. Desde un teléfono hay que " +
                    "poner la IP del PC, no «localhost»: para el teléfono, localhost es él mismo.",
                style = MaterialTheme.typography.bodySmall,
                color = Apagado,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = direccion,
                onValueChange = { direccion = it },
                label = { Text("Dirección") },
                placeholder = { Text("http://192.168.1.40:3000") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { alProbar(direccion) },
                    enabled = !estado.trabajando && direccion.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) {
                    if (estado.trabajando) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Probar")
                }
                Button(
                    onClick = alTraer,
                    enabled = !estado.trabajando,
                    modifier = Modifier.weight(1f),
                ) { Text("Traer datos") }
            }

            val prueba = estado.ultimaPrueba
            if (prueba != null) {
                Spacer(Modifier.height(9.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        if (estado.ultimaPruebaFallo) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = if (estado.ultimaPruebaFallo) Granate else Verde,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        prueba,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (estado.ultimaPruebaFallo) Granate else Verde,
                    )
                }
            }
        }

        Tarjeta {
            Rotulo("Qué se puede traer y qué no")
            Spacer(Modifier.height(8.dp))
            /*
             * Decirlo en la propia app y no solo en el repositorio. Quien
             * pruebe esto va a pulsar "Traer datos", va a ver que el catálogo
             * cambia, y la siguiente cosa que va a hacer es ajustar un stock
             * esperando que llegue al servidor. Si no se avisa aquí, se
             * entera cuando ya confió en ello.
             */
            Text(
                "Traer el catálogo y los pedidos funciona: los lee del volcado que la " +
                    "tienda expone en modo desarrollo.\n\n" +
                    "Lo que se cambia en la app —estados de pedido, stock, precios— se " +
                    "queda en el teléfono. Mandarlo al servidor necesita endpoints de " +
                    "administración que la tienda todavía no tiene, y autenticación: hoy " +
                    "al panel web se entra por la URL, sin usuario.",
                style = MaterialTheme.typography.bodySmall,
                color = Apagado,
            )
        }

        Tarjeta {
            Rotulo("Maqueta")
            Spacer(Modifier.height(8.dp))
            Text(
                "Vuelve a generar los datos inventados y borra los cambios hechos en la app.",
                style = MaterialTheme.typography.bodySmall,
                color = Apagado,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = alVolverALaMaqueta,
                enabled = !estado.trabajando,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Regenerar datos de muestra") }
        }

        Tarjeta {
            Rotulo("Acerca de")
            Spacer(Modifier.height(6.dp))
            Text("GAUDI Admin · 0.1 maqueta", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Panel de administración de GAUDI Repuestos, Arequipa.",
                style = MaterialTheme.typography.bodySmall,
                color = Apagado,
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}
