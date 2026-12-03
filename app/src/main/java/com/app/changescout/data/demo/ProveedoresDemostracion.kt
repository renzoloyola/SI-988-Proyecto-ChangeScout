package com.app.changescout.data.demo

import com.app.changescout.domain.model.*
import com.app.changescout.domain.repository.ProveedorFiltroNlp
import com.app.changescout.domain.repository.ProveedorMarketplace
import com.app.changescout.domain.repository.ProveedorTipoCambio
import java.time.Clock

/** Fixtures locales para la variante demo; no representan cotizaciones reales ni IA. */
class ProveedorTipoCambioDemostracion(private val clock: Clock) : ProveedorTipoCambio {
    override val nombreProveedor = "DEMO: tipo de cambio fijo, no es cotizacion actual"
    override suspend fun obtenerTasaVentaUsdPen() = ResultadoOperacion.Exito(
        CotizacionTipoCambio(3.75, nombreProveedor, clock.instant())
    )
}

class ProveedorMarketplaceDemostracion : ProveedorMarketplace {
    override val nombreProveedor = "DEMO: publicaciones ficticias"

    override suspend fun buscar(query: String, limit: Int): ResultadoOperacion<List<PublicacionMercado>> {
        val precios = listOf(190.0, 195.0, 200.0, 205.0, 210.0)
        val comparables = precios.mapIndexed { index, precio ->
            PublicacionMercado(
                "demo-nuevo-$index", "$query nuevo (ejemplo ${index + 1})", precio,
                Moneda.PEN, CondicionPublicacion.NUEVO, null, nombreProveedor
            )
        }
        val descartables = listOf(
            PublicacionMercado("demo-usado", "$query usado", 80.0,
                Moneda.PEN, CondicionPublicacion.USADO, null, nombreProveedor),
            PublicacionMercado("demo-accesorio", "Accesorio para $query", 15.0,
                Moneda.PEN, CondicionPublicacion.NUEVO, null, nombreProveedor)
        )
        return ResultadoOperacion.Exito((comparables + descartables).take(limit.coerceIn(0, 15)))
    }
}

class ProveedorFiltroDemostracion : ProveedorFiltroNlp {
    override val nombreProveedor = "DEMO: filtro local por reglas, sin IA"

    override suspend fun filtrar(
        publicaciones: List<PublicacionMercado>,
        producto: ProductoImportado
    ): ResultadoOperacion<ResultadoFiltroNlp> {
        val validas = publicaciones.filter {
            it.condicion == CondicionPublicacion.NUEVO &&
                it.moneda == Moneda.PEN && it.precio > 0.0 &&
                !it.titulo.startsWith("Accesorio", ignoreCase = true)
        }.map { PublicacionComparable(it.publicacionId, it.titulo, it.precio) }
        return ResultadoOperacion.Exito(ResultadoFiltroNlp(
            publicacionesValidas = validas,
            cantidadDescartadas = publicaciones.size - validas.size,
            razonesDescarte = listOf("Demostracion: excluir usados y accesorios"),
            precioPromedioRealPen = validas.takeIf { it.isNotEmpty() }?.map { it.precioPen }?.average(),
            competidoresValidos = validas.size,
            puntajeConfianza = null,
            trazaProveedor = "DATOS SIMULADOS: precios PEN 190,195,200,205,210; sin APIs ni IA"
        ))
    }
}
