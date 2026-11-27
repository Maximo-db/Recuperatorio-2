package ar.edu.anden

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PanelState(
    val allRows: List<Robot> = emptyList(),
    val lowBatteryOnly: Boolean = false,
    val selectedId: String? = null,
    val busy: Boolean = false,
    val status: String = ""
) {
    val rows: List<Robot>
        get() = if (lowBatteryOnly) allRows.filter { it.battery < 30 } else allRows

    val detail: Robot?
        get() = selectedId?.let { id -> allRows.find { it.id == id } }
}

class PanelModel(
    app: Application,
    private val savedState: SavedStateHandle
) : AndroidViewModel(app) {
    private val repo = FleetRepository(app)
    private val current = MutableStateFlow(
        PanelState(
            lowBatteryOnly = savedState.get<Boolean>("lowBatteryOnly") ?: false,
            selectedId = savedState.get<String>("selectedId")
        )
    )
    val state = current.asStateFlow()

    init { load(false) }

    fun toggleLowBattery(enabled: Boolean) {
        savedState["lowBatteryOnly"] = enabled
        current.update { it.copy(lowBatteryOnly = enabled) }
    }

    fun inspect(robot: Robot) {
        savedState["selectedId"] = robot.id
        current.update { it.copy(selectedId = robot.id) }
    }

    fun closeDetail() {
        savedState["selectedId"] = null
        current.update { it.copy(selectedId = null) }
    }

    fun markReviewed(id: String) {
        viewModelScope.launch {
            val rows = withContext(Dispatchers.IO) { repo.markReviewed(id) }
            current.update { it.copy(allRows = rows) }
        }
    }

    fun load(remote: Boolean) {
        if (current.value.busy) return
        current.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val rows = withContext(Dispatchers.IO) { if (remote) repo.refresh() else repo.local() }
                val currentSelected = current.value.selectedId
                val stillExists = currentSelected != null && rows.any { it.id == currentSelected }
                val nextSelectedId = if (stillExists) currentSelected else null
                savedState["selectedId"] = nextSelectedId

                current.update {
                    it.copy(
                        allRows = rows,
                        selectedId = nextSelectedId,
                        status = if (remote) "Actualización recibida" else "Copia local"
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (invalid: InvalidFleetException) {
                current.update {
                    it.copy(status = invalid.message ?: "Ronda rechazada: batería fuera de rango (0..100%)")
                }
            } catch (error: Exception) {
                current.update { it.copy(status = "Lectura fallida. Podés reintentar.") }
            } finally {
                current.update { it.copy(busy = false) }
            }
        }
    }

    override fun onCleared() { repo.close() }
}