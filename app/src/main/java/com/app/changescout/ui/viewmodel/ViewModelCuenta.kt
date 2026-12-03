package com.app.changescout.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.changescout.data.auth.RepositorioSesionSupabase
import com.app.changescout.domain.model.EstadoEvaluacion
import com.app.changescout.domain.model.ProductoRadarItem
import com.app.changescout.domain.repository.RepositorioProductoImportado
import com.app.changescout.domain.usecase.GuardarProductoImportadoUseCase
import com.app.changescout.domain.usecase.ObservarRadarProductosUseCase
import com.app.changescout.domain.usecase.RespaldoInventarioSerializer
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class EstadoUiCuenta(
    val email: String = "",
    val nombreUsuario: String = "",
    val desactualizados: Int = 0,
    val lecturasCaducadas: List<LecturaCaducadaUi> = emptyList(),
    val ultimaLectura: String = "Sin lecturas todavia",
    val estaCargando: Boolean = true,
    val mensajeError: String? = null,
    val totalProductos: Int = 0,
    val procesandoRespaldo: Boolean = false,
    val mensajeRespaldo: String? = null,
    val esErrorRespaldo: Boolean = false
)

@Immutable
data class LecturaCaducadaUi(
    val productoId: Long,
    val producto: String,
    val fecha: String,
    val antiguedad: String
)

@HiltViewModel
class ViewModelCuenta @Inject constructor(
    private val observarRadarProductosUseCase: ObservarRadarProductosUseCase,
    repositorioSesion: RepositorioSesionSupabase,
    private val repositorioProducto: RepositorioProductoImportado,
    private val guardarProductoImportadoUseCase: GuardarProductoImportadoUseCase
) : ViewModel() {
    private val sesion = repositorioSesion.sesionActual()
    private val email = sesion?.email.orEmpty()
    private val nombreUsuario = sesion?.nombreUsuario.orEmpty()
    private var ultimoRadar: List<ProductoRadarItem> = emptyList()
    private val _uiState = MutableStateFlow(
        EstadoUiCuenta(email = email, nombreUsuario = nombreUsuario)
    )
    val uiState: StateFlow<EstadoUiCuenta> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observarRadarProductosUseCase()
                .catch { error ->
                    _uiState.update {
                        it.copy(
                            estaCargando = false,
                            mensajeError = error.message ?: "No se pudo cargar el resumen de cuenta."
                        )
                    }
                }
                .collect { radar ->
                    ultimoRadar = radar
                    _uiState.update { estado ->
                        crearResumenCuenta(
                            email = email,
                            nombreUsuario = nombreUsuario,
                            radar = radar,
                            ahora = Instant.now()
                        ).copy(
                            mensajeError = estado.mensajeError,
                            procesandoRespaldo = estado.procesandoRespaldo,
                            mensajeRespaldo = estado.mensajeRespaldo,
                            esErrorRespaldo = estado.esErrorRespaldo
                        )
                    }
                }
        }
    }

    suspend fun generarContenidoExportacionJson(): String {
        val radar = ultimoRadar.ifEmpty { observarRadarProductosUseCase().first() }
        return RespaldoInventarioSerializer.exportarJson(radar.map { it.producto })
    }

    suspend fun generarContenidoExportacionCsv(): String {
        val radar = ultimoRadar.ifEmpty { observarRadarProductosUseCase().first() }
        return RespaldoInventarioSerializer.exportarCsv(radar)
    }

    fun importarRespaldoJson(rawJson: String) {
        if (_uiState.value.procesandoRespaldo) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(procesandoRespaldo = true, mensajeRespaldo = null, esErrorRespaldo = false)
            }
            runCatching {
                val candidatos = RespaldoInventarioSerializer.importarJson(rawJson)
                val existentes = repositorioProducto.observarTodos().first()
                    .associateBy { prod -> claveProducto(prod.nombre, prod.queryCompetencia) }
                var nuevos = 0
                var actualizados = 0
                candidatos.forEach { producto ->
                    val idExistente = existentes[claveProducto(producto.nombre, producto.queryCompetencia)]?.id
                    if (idExistente != null) {
                        actualizados++
                    } else {
                        nuevos++
                    }
                    guardarProductoImportadoUseCase(producto.copy(id = idExistente ?: 0L))
                }
                nuevos to actualizados
            }.onSuccess { (nuevos, actualizados) ->
                _uiState.update {
                    it.copy(
                        procesandoRespaldo = false,
                        mensajeRespaldo = "Respaldo importado: $nuevos nuevos y $actualizados actualizados.",
                        esErrorRespaldo = false
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        procesandoRespaldo = false,
                        mensajeRespaldo = error.message ?: "No se pudo importar el respaldo.",
                        esErrorRespaldo = true
                    )
                }
            }
        }
    }

    fun reportarResultadoRespaldo(mensaje: String, esError: Boolean = false) {
        _uiState.update {
            it.copy(
                procesandoRespaldo = false,
                mensajeRespaldo = mensaje,
                esErrorRespaldo = esError
            )
        }
    }

    private fun claveProducto(nombre: String, query: String): String {
        return "${nombre.trim().lowercase(Locale.ROOT)}|${query.trim().lowercase(Locale.ROOT)}"
    }
}

fun crearResumenCuenta(
    email: String,
    nombreUsuario: String,
    radar: List<ProductoRadarItem>,
    ahora: Instant
): EstadoUiCuenta {
    val ultima = radar
        .mapNotNull { item -> item.ultimaEvaluacion?.let { evaluacion -> item.producto.nombre to evaluacion } }
        .maxByOrNull { (_, evaluacion) -> evaluacion.evaluadoEn }
    val caducadas = radar
        .mapNotNull { item ->
            val evaluacion = item.ultimaEvaluacion
            if (evaluacion?.estadoEvaluacion == EstadoEvaluacion.OBSOLETO) {
                LecturaCaducadaUi(
                    productoId = item.producto.id,
                    producto = item.producto.nombre,
                    fecha = evaluacion.evaluadoEn.aFechaCuenta(),
                    antiguedad = evaluacion.evaluadoEn.aTextoRelativo(ahora)
                )
            } else {
                null
            }
        }
        .sortedBy { it.producto }

    return EstadoUiCuenta(
        email = email,
        nombreUsuario = nombreUsuario,
        desactualizados = caducadas.size,
        lecturasCaducadas = caducadas,
        ultimaLectura = ultima?.let { (producto, evaluacion) ->
            "$producto, ${evaluacion.evaluadoEn.aTextoRelativo(ahora)}"
        } ?: "Sin lecturas todavia",
        estaCargando = false,
        totalProductos = radar.size
    )
}

private fun Instant.aFechaCuenta(): String {
    return FORMATTER_FECHA_CUENTA.format(this)
}

private val FORMATTER_FECHA_CUENTA: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault())

private fun Instant.aTextoRelativo(ahora: Instant): String {
    val segundos = ((ahora.toEpochMilli() - toEpochMilli()) / 1000).coerceAtLeast(0)
    return when {
        segundos < 60 -> "hace menos de un minuto"
        segundos < 3_600 -> "hace ${segundos / 60} min"
        segundos < 86_400 -> "hace ${segundos / 3_600} h"
        else -> "hace ${segundos / 86_400} dias"
    }
}
