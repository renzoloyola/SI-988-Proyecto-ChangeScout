package com.app.changescout.domain.usecase

import com.app.changescout.domain.model.ProductoImportado
import com.app.changescout.domain.model.ProductoRadarItem
import com.app.changescout.domain.model.EvaluacionComercial
import com.app.changescout.domain.model.EstadoEvaluacion
import com.app.changescout.domain.model.huellaFicha
import com.app.changescout.domain.repository.RepositorioEvaluacionComercial
import com.app.changescout.domain.repository.RepositorioProductoImportado
import com.app.changescout.domain.rules.PoliticaObsolescenciaEvaluacion
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import javax.inject.Inject

class ObservarRadarProductosUseCase @Inject constructor(
    private val repositorioProducto: RepositorioProductoImportado,
    private val repositorioEvaluacion: RepositorioEvaluacionComercial,
    private val politicaObsolescencia: PoliticaObsolescenciaEvaluacion,
    private val clock: Clock
) {
    operator fun invoke(): Flow<List<ProductoRadarItem>> {
        return combine(
            repositorioProducto.observarTodos(),
            repositorioEvaluacion.observarUltimosDeTodos(),
            instantes(clock)
        ) { productos, evaluaciones, now ->
            val evaluacionesPorProducto = evaluaciones.associateBy { it.productoId }
            productos.map { producto ->
                ProductoRadarItem(
                    producto = producto,
                    ultimaEvaluacion = evaluacionesPorProducto[producto.id]?.conEstadoActual(
                        politicaObsolescencia = politicaObsolescencia,
                        now = now,
                        producto = producto
                    )
                )
            }
        }
    }
}

class ObservarDetalleProductoUseCase @Inject constructor(
    private val repositorioProducto: RepositorioProductoImportado
) {
    operator fun invoke(productoId: Long): Flow<ProductoImportado?> {
        return repositorioProducto.observarPorId(productoId)
    }
}

class ObservarUltimaEvaluacionUseCase @Inject constructor(
    private val repositorioEvaluacion: RepositorioEvaluacionComercial,
    private val politicaObsolescencia: PoliticaObsolescenciaEvaluacion,
    private val clock: Clock,
    private val repositorioProducto: RepositorioProductoImportado
) {
    operator fun invoke(productoId: Long): Flow<EvaluacionComercial?> {
        return combine(repositorioEvaluacion.observarUltimo(productoId),
            repositorioProducto.observarPorId(productoId), instantes(clock)) { evaluacion, producto, now ->
                evaluacion?.conEstadoActual(
                    politicaObsolescencia = politicaObsolescencia,
                    now = now,
                    producto = producto
                )
            }
    }
}

class ObservarHistorialEvaluacionesProductoUseCase @Inject constructor(
    private val repositorioEvaluacion: RepositorioEvaluacionComercial,
    private val politicaObsolescencia: PoliticaObsolescenciaEvaluacion,
    private val clock: Clock
) {
    operator fun invoke(productoId: Long, limite: Int = LIMITE_HISTORIAL_PRODUCTO): Flow<List<EvaluacionComercial>> {
        require(productoId > 0L) { "Producto no valido para consultar historial." }
        return combine(repositorioEvaluacion.observarHistorial(productoId, limite), instantes(clock)) { historial, now ->
            historial.map { it.conEstadoActual(politicaObsolescencia, now) }
        }
    }

    private companion object {
        const val LIMITE_HISTORIAL_PRODUCTO = 30
    }
}

class GuardarProductoImportadoUseCase @Inject constructor(
    private val repositorioProducto: RepositorioProductoImportado
) {
    suspend operator fun invoke(producto: ProductoImportado): Long {
        validar(producto)
        return repositorioProducto.upsert(producto)
    }

    private fun validar(producto: ProductoImportado) {
        require(producto.nombre.isNotBlank()) { "Ingresa un nombre para el producto." }
        require(producto.queryCompetencia.isNotBlank()) {
            "Ingresa un query de competencia para el radar."
        }
        require(producto.nombre.length <= 160) { "El nombre admite hasta 160 caracteres." }
        require(producto.queryCompetencia.length <= 80 && producto.queryCompetencia.none { it.isISOControl() }) {
            "La busqueda admite hasta 80 caracteres y no debe incluir saltos de linea."
        }
        require(producto.cantidadDisponible > 0) { "La cantidad disponible debe ser mayor a cero." }
        require(producto.margenObjetivoPct > 0.0 && producto.margenObjetivoPct < 100.0) {
            "El margen objetivo debe estar entre 0 y 100."
        }
        require(producto.componentesCosto.tieneValoresValidos()) {
            "Revisa los componentes de costo: FOB debe ser mayor a cero y los demas cargos no pueden ser negativos."
        }
        producto.notas?.let { notas ->
            require(notas.length <= 500) { "Las notas admiten hasta 500 caracteres." }
        }
    }
}

class EliminarProductoImportadoUseCase @Inject constructor(
    private val repositorioProducto: RepositorioProductoImportado
) {
    suspend operator fun invoke(productoId: Long) {
        require(productoId > 0L) { "Producto no valido para eliminar." }
        repositorioProducto.eliminar(productoId)
    }
}

private fun EvaluacionComercial.conEstadoActual(
    politicaObsolescencia: PoliticaObsolescenciaEvaluacion,
    now: java.time.Instant,
    producto: ProductoImportado? = null
): EvaluacionComercial {
    val fichaCambio = producto != null && huellaFicha != producto.huellaFicha()
    return copy(
        estadoEvaluacion = if (fichaCambio) EstadoEvaluacion.OBSOLETO else politicaObsolescencia.resolverEstado(this, now)
    )
}

private fun instantes(clock: Clock): Flow<java.time.Instant> = flow {
    while (true) {
        emit(clock.instant())
        delay(60_000)
    }
}
