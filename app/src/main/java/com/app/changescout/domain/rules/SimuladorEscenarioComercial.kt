package com.app.changescout.domain.rules

data class ResultadoEscenarioComercial(
    val costoUnitarioPen: Double,
    val margenNetoPct: Double,
    val gananciaLotePen: Double,
    val diferenciaMargenObjetivoPct: Double
)

/** Calcula en memoria escenarios de sensibilidad cambiaria y precio de venta sin red. */
object SimuladorEscenarioComercial {
    fun simular(
        costoTotalUsd: Double,
        tipoCambioUsdPen: Double,
        precioVentaPen: Double,
        cantidadDisponible: Int,
        margenObjetivoPct: Double,
        calculadora: CalculadoraLandedCost = CalculadoraLandedCost()
    ): ResultadoEscenarioComercial? {
        if (!costoTotalUsd.isFinite() || costoTotalUsd <= 0.0) return null
        if (!tipoCambioUsdPen.isFinite() || tipoCambioUsdPen <= 0.0) return null
        if (!precioVentaPen.isFinite() || precioVentaPen <= 0.0) return null
        if (cantidadDisponible <= 0) return null

        val costoPen = calculadora.calcularCostoTotalPen(
            costoTotalUsd = costoTotalUsd,
            tipoCambioVentaUsdPen = tipoCambioUsdPen
        )
        val margen = calculadora.calcularMargenNetoPct(
            precioPromedioRealPen = precioVentaPen,
            costoTotalPen = costoPen
        )
        val gananciaLote = (precioVentaPen - costoPen) * cantidadDisponible
        return ResultadoEscenarioComercial(
            costoUnitarioPen = costoPen,
            margenNetoPct = margen,
            gananciaLotePen = gananciaLote,
            diferenciaMargenObjetivoPct = margen - margenObjetivoPct
        )
    }
}
