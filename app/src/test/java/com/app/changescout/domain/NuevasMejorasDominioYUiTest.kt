package com.app.changescout.domain

import com.app.changescout.data.local.entity.EvaluacionComercialEntity
import com.app.changescout.domain.model.ComponentesCostoImportacion
import com.app.changescout.domain.model.DetalleMercadoEvaluacion
import com.app.changescout.domain.model.EstadoEvaluacion
import com.app.changescout.domain.model.EvaluacionComercial
import com.app.changescout.domain.model.OfertaMercadoEvaluada
import com.app.changescout.domain.model.ProductoImportado
import com.app.changescout.domain.model.ProductoRadarItem
import com.app.changescout.domain.model.VeredictoComercial
import com.app.changescout.domain.rules.CalculadoraLandedCost
import com.app.changescout.domain.rules.SimuladorEscenarioComercial
import com.app.changescout.domain.usecase.RespaldoInventarioSerializer
import com.app.changescout.ui.viewmodel.EstadoUiFormularioProducto
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NuevasMejorasDominioYUiTest {

    @Test
    fun respaldoJson_roundtripSanitizaQueryYConservaNotasSinPii() {
        val producto = ProductoImportado(
            id = 42L,
            nombre = "Audifonos ANC Pro",
            queryCompetencia = "audifonos anc bluetooth",
            componentesCosto = ComponentesCostoImportacion(
                precioFobUsd = 45.5,
                fleteUsd = 6.0,
                seguroUsd = 1.5,
                arancelesUsd = 4.0,
                otrosCargosUsd = 2.0
            ),
            cantidadDisponible = 15,
            margenObjetivoPct = 25.0,
            notas = "Lote prioritario para campana"
        )

        val json = RespaldoInventarioSerializer.exportarJson(listOf(producto))
        assertFalse(json.contains("usuarioId"))
        assertFalse(json.contains("\"id\""))

        val conSaltoInyectado = json.replace("audifonos anc bluetooth", "audifonos anc\\nbluetooth")
        val importados = RespaldoInventarioSerializer.importarJson(conSaltoInyectado)

        assertEquals(1, importados.size)
        val recuperado = importados.single()
        assertEquals(0L, recuperado.id)
        assertEquals("Audifonos ANC Pro", recuperado.nombre)
        assertEquals("audifonos anc bluetooth", recuperado.queryCompetencia)
        assertEquals(59.0, recuperado.componentesCosto.totalUsd(), 0.0001)
        assertEquals(15, recuperado.cantidadDisponible)
        assertEquals(25.0, recuperado.margenObjetivoPct, 0.0001)
        assertEquals("Lote prioritario para campana", recuperado.notas)
    }

    @Test(expected = IllegalArgumentException::class)
    fun respaldoJson_rechazaArchivoVacio() {
        RespaldoInventarioSerializer.importarJson("   ")
    }

    @Test
    fun respaldoCsv_neutralizaFormulasYEscapaComasYSaltos() {
        val producto = ProductoImportado(
            id = 1L,
            nombre = "=HYPERLINK(\"http://ejemplo.test\",\"Click\")",
            queryCompetencia = "teclado mecanico",
            componentesCosto = ComponentesCostoImportacion(
                precioFobUsd = 30.0,
                fleteUsd = 5.0,
                seguroUsd = 0.0,
                arancelesUsd = 0.0
            ),
            cantidadDisponible = 8,
            margenObjetivoPct = 20.0,
            notas = "Caja, Fragil\nRevisar sello"
        )
        val evaluacion = EvaluacionComercial(
            evaluacionId = 10L,
            productoId = 1L,
            costoTotalUsd = 35.0,
            costoTotalPen = 133.0,
            tipoCambioVentaUsdPen = 3.80,
            precioPromedioRealPen = 200.0,
            competidoresValidos = 4,
            margenNetoPct = 33.5,
            metricasTendencia = null,
            veredicto = VeredictoComercial.SALUDABLE,
            estadoEvaluacion = EstadoEvaluacion.VIGENTE,
            evaluadoEn = Instant.parse("2026-06-04T12:00:00Z"),
            versionAlgoritmo = "v1",
            trazaProveedor = "modelo=test"
        )

        val csv = RespaldoInventarioSerializer.exportarCsv(
            listOf(ProductoRadarItem(producto = producto, ultimaEvaluacion = evaluacion))
        )
        val lineas = csv.trim().lines()
        assertEquals(2, lineas.size)
        assertTrue(lineas[1].startsWith("\"'=HYPERLINK("))
        assertTrue(lineas[1].contains("\"Caja, Fragil Revisar sello\""))
        assertTrue(lineas[1].contains(",SALUDABLE,"))
    }

    @Test
    fun simuladorEscenarioComercial_calculaMargenGananciaYRechazaEntradasInvalidas() {
        val calculadora = CalculadoraLandedCost()
        val escenario = SimuladorEscenarioComercial.simular(
            costoTotalUsd = 100.0,
            tipoCambioUsdPen = 3.80,
            precioVentaPen = 500.0,
            cantidadDisponible = 10,
            margenObjetivoPct = 20.0,
            calculadora = calculadora
        )
        assertNotNull(escenario)
        val resultado = escenario!!
        assertEquals(380.0, resultado.costoUnitarioPen, 0.0001)
        val margenEsperado = calculadora.calcularMargenNetoPct(500.0, 380.0)
        assertEquals(margenEsperado, resultado.margenNetoPct, 0.0001)
        assertEquals(1200.0, resultado.gananciaLotePen, 0.0001)
        assertEquals(margenEsperado - 20.0, resultado.diferenciaMargenObjetivoPct, 0.0001)

        assertNull(SimuladorEscenarioComercial.simular(0.0, 3.8, 500.0, 10, 20.0))
        assertNull(SimuladorEscenarioComercial.simular(100.0, 0.0, 500.0, 10, 20.0))
        assertNull(SimuladorEscenarioComercial.simular(100.0, 3.8, -10.0, 10, 20.0))
        assertNull(SimuladorEscenarioComercial.simular(100.0, 3.8, 500.0, 0, 20.0))
    }

    @Test
    fun evaluacionEntity_roundtripDetalleMercadoPreservaEnlacesHttpSeguros() {
        val evaluacion = EvaluacionComercial(
            evaluacionId = 5L,
            productoId = 7L,
            costoTotalUsd = 120.0,
            costoTotalPen = 456.0,
            tipoCambioVentaUsdPen = 3.80,
            precioPromedioRealPen = 600.0,
            margenObjetivoPct = 20.0,
            precioVentaSugeridoPen = 570.0,
            brechaPrecioSugeridoMercadoPct = 5.0,
            competidoresValidos = 2,
            margenNetoPct = 24.0,
            metricasTendencia = null,
            veredicto = VeredictoComercial.SALUDABLE,
            estadoEvaluacion = EstadoEvaluacion.VIGENTE,
            evaluadoEn = Instant.parse("2026-06-04T12:00:00Z"),
            versionAlgoritmo = "v1",
            trazaProveedor = "modelo=test",
            detalleMercado = DetalleMercadoEvaluacion(
                ofertasValidas = listOf(
                    OfertaMercadoEvaluada("pub-1", "Audifono A", 590.0, "https://example.com/a"),
                    OfertaMercadoEvaluada("pub-2", "Audifono B", 610.0, "javascript:alert(1)")
                ),
                cantidadDescartadas = 3,
                razonesDescarte = listOf("Usado", "Repuesto"),
                puntajeConfianza = 0.91
            )
        )

        val entity = EvaluacionComercialEntity.fromDomain(evaluacion, usuarioId = "u-1")
        val restaurada = entity.toDomain()

        assertNotNull(restaurada.detalleMercado)
        val detalle = restaurada.detalleMercado!!
        assertEquals(2, detalle.ofertasValidas.size)
        assertEquals("https://example.com/a", detalle.ofertasValidas[0].permalink)
        assertNull(detalle.ofertasValidas[1].permalink)
        assertEquals(3, detalle.cantidadDescartadas)
        assertEquals(listOf("Usado", "Repuesto"), detalle.razonesDescarte)
        assertEquals(0.91, detalle.puntajeConfianza!!, 0.0001)
    }

    @Test
    fun estadoUiFormularioProducto_validaCamposYCalculaCostoYLoteUsd() {
        val valido = EstadoUiFormularioProducto(
            nombre = "Tablet Android",
            precioFobUsd = "120",
            fleteUsd = "15",
            seguroUsd = "5",
            arancelesUsd = "10",
            otrosCargosUsd = "2",
            cantidadDisponible = "4",
            margenObjetivoPct = "25",
            queryCompetencia = "tablet 10 pulgadas",
            notas = "Importacion Q4"
        )
        assertNull(valido.errorNombre)
        assertNull(valido.errorPrecioFob)
        assertNull(valido.errorQuery)
        assertNull(valido.errorNotas)
        assertEquals(152.0, valido.costoUnitarioUsdEstimado!!, 0.0001)
        assertEquals(608.0, valido.capitalTotalUsdEstimado!!, 0.0001)
        assertTrue(valido.puedeEnviar)

        val fobInvalido = valido.copy(precioFobUsd = "-5")
        assertNotNull(fobInvalido.errorPrecioFob)
        assertFalse(fobInvalido.puedeEnviar)

        val queryLarga = valido.copy(queryCompetencia = "q".repeat(81))
        assertNotNull(queryLarga.errorQuery)
        assertFalse(queryLarga.puedeEnviar)

        val notasLargas = valido.copy(notas = "n".repeat(501))
        assertNotNull(notasLargas.errorNotas)
        assertFalse(notasLargas.puedeEnviar)
    }
}
