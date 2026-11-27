package ar.edu.anden

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun Board(
    state: PanelState,
    refresh: () -> Unit,
    onToggleLowBattery: (Boolean) -> Unit,
    inspect: (Robot) -> Unit,
    onMarkReviewed: (String) -> Unit
) {
    MaterialTheme {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = refresh, enabled = !state.busy) { Text("Actualizar flota") }
                    FilterChip(
                        selected = state.lowBatteryOnly,
                        onClick = { onToggleLowBattery(!state.lowBatteryOnly) },
                        label = { Text("Solo batería baja") }
                    )
                }
                Text(if (state.busy) "Leyendo…" else state.status)
            }
            state.detail?.let { robot ->
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Ficha · ${robot.id}", style = MaterialTheme.typography.titleLarge)
                            Text("${robot.sector} · Batería ${robot.battery}%")
                            Text(
                                text = if (robot.reviewed) "Estado: Revisada" else "Estado: Pendiente de revisión",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Button(onClick = { onMarkReviewed(robot.id) }) {
                                Text(if (robot.reviewed) "Unidad revisada" else "Marcar como revisada")
                            }
                        }
                    }
                }
            }
            item { Text("Unidades (${state.rows.size})", style = MaterialTheme.typography.titleMedium) }
            items(state.rows, key = { it.id }) { robot ->
                OutlinedButton(onClick = { inspect(robot) }, modifier = Modifier.fillMaxWidth()) {
                    val marca = if (robot.reviewed) " · Revisada" else ""
                    Text("${robot.id} · ${robot.sector} · ${robot.battery}%$marca")
                }
            }
        }
    }
}