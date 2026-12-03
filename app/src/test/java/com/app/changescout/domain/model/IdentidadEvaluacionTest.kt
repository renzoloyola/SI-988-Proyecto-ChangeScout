package com.app.changescout.domain.model

import org.junit.Assert.*
import org.junit.Test

class IdentidadEvaluacionTest {
    private val producto = ProductoImportado(1, "Consola", "consola nueva",
        ComponentesCostoImportacion(100.0, 10.0, 1.0, 1.0), 5)

    @Test fun editarCostosInvalidaFichaPeroConservaMercadoComparable() {
        val editado = producto.copy(componentesCosto = producto.componentesCosto.copy(precioFobUsd = 120.0))
        assertNotEquals(producto.huellaFicha(), editado.huellaFicha())
        assertEquals(producto.contextoMercado("m", "n"), editado.contextoMercado("m", "n"))
    }

    @Test fun cambiarBusquedaOProveedorSeparaElHistorial() {
        assertNotEquals(producto.contextoMercado("m", "n"), producto.copy(queryCompetencia = "otra consola").contextoMercado("m", "n"))
        assertNotEquals(producto.contextoMercado("m", "n"), producto.contextoMercado("otro", "n"))
    }

    @Test fun stockYNotasNoAlteranLaLecturaUnitaria() {
        assertEquals(producto.huellaFicha(), producto.copy(cantidadDisponible = 2, notas = "nota").huellaFicha())
    }

    @Test fun rechazaNumerosNoFinitosDesbordamientoYBusquedaInvalida() {
        assertFalse(producto.componentesCosto.copy(precioFobUsd = Double.POSITIVE_INFINITY).tieneValoresValidos())
        assertFalse(producto.componentesCosto.copy(fleteUsd = Double.NaN).tieneValoresValidos())
        assertFalse(producto.componentesCosto.copy(precioFobUsd = Double.MAX_VALUE, fleteUsd = Double.MAX_VALUE).tieneValoresValidos())
        assertFalse(producto.copy(queryCompetencia = "a".repeat(81)).estaListoParaEvaluacion())
        assertFalse(producto.copy(queryCompetencia = "a\nb").estaListoParaEvaluacion())
    }
}
