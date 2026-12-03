package com.app.changescout.app

import com.app.changescout.domain.model.EvaluacionComercial
import com.app.changescout.domain.model.ResultadoOperacion
import com.app.changescout.domain.usecase.EvaluarTendenciaProductoUseCase
import com.app.changescout.data.auth.AlmacenSesion
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Singleton
class EvaluadorProductoEnSegundoPlano @Inject constructor(
    @param:AppScope private val appScope: CoroutineScope,
    private val evaluarTendenciaProductoUseCase: EvaluarTendenciaProductoUseCase,
    private val almacenSesion: AlmacenSesion
) {
    private val trabajos = mutableMapOf<Long, Pair<Long, Job>>()

    init {
        appScope.launch {
            almacenSesion.sesiones.collect {
                synchronized(this@EvaluadorProductoEnSegundoPlano) {
                    trabajos.values.filter { it.first != almacenSesion.versionActual() }
                        .forEach { it.second.cancel() }
                }
            }
        }
    }
    private val _productosEnEjecucion = MutableStateFlow<Set<Long>>(emptySet())
    val productosEnEjecucion: StateFlow<Set<Long>> = _productosEnEjecucion.asStateFlow()

    private val _resultados = MutableSharedFlow<ResultadoEvaluacionSegundoPlano>(extraBufferCapacity = 16)
    val resultados: SharedFlow<ResultadoEvaluacionSegundoPlano> = _resultados.asSharedFlow()

    @Synchronized
    fun evaluar(productoId: Long): Boolean {
        if (productoId <= 0L || productoId in _productosEnEjecucion.value) return false

        _productosEnEjecucion.value = _productosEnEjecucion.value + productoId
        val version = almacenSesion.versionActual()
        val trabajo = appScope.launch(start = CoroutineStart.LAZY) {
            try {
                val resultado = evaluarTendenciaProductoUseCase(productoId)
                currentCoroutineContext().ensureActive()
                if (almacenSesion.versionActual() != version) return@launch
                _resultados.emit(
                    ResultadoEvaluacionSegundoPlano(
                        productoId = productoId,
                        resultado = resultado
                    )
                )
            } finally {
                synchronized(this@EvaluadorProductoEnSegundoPlano) {
                    trabajos.remove(productoId)
                    _productosEnEjecucion.update { productos -> productos - productoId }
                }
            }
        }
        trabajos[productoId] = version to trabajo
        trabajo.start()
        return true
    }
}

data class ResultadoEvaluacionSegundoPlano(
    val productoId: Long,
    val resultado: ResultadoOperacion<EvaluacionComercial>
)
