package com.app.changescout.data.api.apisnet

import com.app.changescout.domain.model.ErrorOperacion
import com.app.changescout.domain.model.ResultadoOperacion
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProveedorTipoCambioApisNetTest {
    private val ahora = Instant.parse("2026-06-04T12:00:00Z")
    private val clock = Clock.fixed(ahora, ZoneOffset.UTC)

    @Test
    fun obtenerTasaVentaUsdPen_conRespuestaValida_retornaVentaSunatYCacheaElDia() = runBlocking {
        val api = FakeApisNetTipoCambioApi { fecha ->
            require(fecha == null)
            response(fecha = "2026-06-04", venta = 3.422)
        }
        val cache = TipoCambioCacheMemoria(clock)
        val proveedor = ProveedorTipoCambioApisNet(api, cache, clock)

        val primeraConsulta = proveedor.obtenerTasaVentaUsdPen()
        val segundaConsulta = proveedor.obtenerTasaVentaUsdPen()

        assertTrue(primeraConsulta is ResultadoOperacion.Exito)
        assertTrue(segundaConsulta is ResultadoOperacion.Exito)
        assertEquals(1, api.llamadas)
        assertEquals(1, cache.cantidadEntradas())
        assertEquals(
            3.422,
            (segundaConsulta as ResultadoOperacion.Exito).data.tasaVentaUsdPen,
            0.0001
        )
    }

    @Test
    fun obtenerTasaVentaUsdPen_siHoyFallaConsultaAyerYRetornaDatosObsoletos() = runBlocking {
        val api = FakeApisNetTipoCambioApi { fecha ->
            if (fecha == null) throw IOException("sin red")
            require(fecha == "2026-06-03")
            response(fecha = "2026-06-03", venta = 3.414)
        }
        val proveedor = ProveedorTipoCambioApisNet(
            api = api,
            cache = TipoCambioCacheMemoria(clock),
            clock = clock
        )

        val resultado = proveedor.obtenerTasaVentaUsdPen()

        assertTrue(resultado is ResultadoOperacion.DatosObsoletos)
        val datosObsoletos = resultado as ResultadoOperacion.DatosObsoletos
        assertEquals(3.414, datosObsoletos.data.tasaVentaUsdPen, 0.0001)
        assertTrue(datosObsoletos.causa is ErrorOperacion.ProveedorNoDisponible)
        assertEquals(2, api.llamadas)
    }

    @Test
    fun obtenerTasaVentaUsdPen_siNoHayVentaValida_retornaRespuestaInvalida() = runBlocking {
        val api = FakeApisNetTipoCambioApi {
            response(fecha = "2026-06-04", venta = null)
        }
        val proveedor = ProveedorTipoCambioApisNet(
            api = api,
            cache = TipoCambioCacheMemoria(clock),
            clock = clock
        )

        val resultado = proveedor.obtenerTasaVentaUsdPen()

        assertTrue(resultado is ResultadoOperacion.Fallo)
        assertTrue((resultado as ResultadoOperacion.Fallo).error is ErrorOperacion.RespuestaInvalida)
    }

    @Test
    fun cacheMemoria_retieneMaximoTreintaDias() {
        val cache = TipoCambioCacheMemoria(clock)
        repeat(31) { index ->
            val fecha = java.time.LocalDate.parse("2026-05-05").plusDays(index.toLong())
            cache.guardar(
                fecha = fecha,
                cotizacion = com.app.changescout.domain.model.CotizacionTipoCambio(
                    tasaVentaUsdPen = 3.4 + index,
                    nombreFuente = "test",
                    obtenidoEn = ahora
                )
            )
        }

        assertEquals(30, cache.cantidadEntradas())
    }

    @Test fun fechaAnteriorAlMargenDeTresDiasProduceAdvertencia() = runBlocking {
        val api = FakeApisNetTipoCambioApi { response(fecha = "2026-05-30", venta = 3.4) }
        val resultado = ProveedorTipoCambioApisNet(api, TipoCambioCacheMemoria(clock), clock).obtenerTasaVentaUsdPen()
        assertTrue(resultado is ResultadoOperacion.DatosObsoletos)
        assertTrue((resultado as ResultadoOperacion.DatosObsoletos).data.nombreFuente.contains("2026-05-30"))
    }

    @Test fun fechaMalformadaNoSeReemplazaPorLaFechaActual() = runBlocking {
        val api = FakeApisNetTipoCambioApi { response(fecha = "sin-fecha", venta = 3.4) }
        assertTrue(ProveedorTipoCambioApisNet(api, TipoCambioCacheMemoria(clock), clock).obtenerTasaVentaUsdPen() is ResultadoOperacion.Fallo)
    }

    @Test fun tipoCambioPersistidoSobreviveReinicioYRespaldaFalloDeRed() = runBlocking {
        val almacenFalso = FakeAlmacenTipoCambio()
        val apiInicial = FakeApisNetTipoCambioApi { response(fecha = "2026-06-04", venta = 3.74) }
        val cacheInicial = TipoCambioCacheMemoria(clock, almacenFalso)
        val primerResultado = ProveedorTipoCambioApisNet(apiInicial, cacheInicial, clock).obtenerTasaVentaUsdPen()
        assertTrue(primerResultado is ResultadoOperacion.Exito)
        assertTrue(almacenFalso.guardados.isNotEmpty())

        // Nuevo proceso: cache fresca leida desde almacen local y API con fallo de red
        val cacheReiniciada = TipoCambioCacheMemoria(clock, almacenFalso)
        val apiCaida = FakeApisNetTipoCambioApi { throw java.io.IOException("Sin internet") }
        val respaldo = ProveedorTipoCambioApisNet(apiCaida, cacheReiniciada, clock).obtenerTasaVentaUsdPen()

        val exito = respaldo as ResultadoOperacion.Exito
        assertEquals(3.74, exito.data.tasaVentaUsdPen, 0.0001)
        assertEquals(0, apiCaida.llamadas)

        // Dos dias despues sin red: usa ultima tasa persistida como DatosObsoletos
        val clockDosDiasDespues = Clock.fixed(Instant.parse("2026-06-06T12:00:00Z"), ZoneOffset.UTC)
        val respaldoPosterior = ProveedorTipoCambioApisNet(
            api = apiCaida,
            cache = TipoCambioCacheMemoria(clockDosDiasDespues, almacenFalso),
            clock = clockDosDiasDespues
        ).obtenerTasaVentaUsdPen()
        val obsoletos = respaldoPosterior as ResultadoOperacion.DatosObsoletos
        assertEquals(3.74, obsoletos.data.tasaVentaUsdPen, 0.0001)
    }

    private class FakeAlmacenTipoCambio : AlmacenTipoCambio {
        var guardados: Map<java.time.LocalDate, com.app.changescout.domain.model.CotizacionTipoCambio> = emptyMap()
        override fun cargar() = guardados
        override fun guardar(entradas: Map<java.time.LocalDate, com.app.changescout.domain.model.CotizacionTipoCambio>) {
            guardados = entradas
        }
    }

    private fun response(
        fecha: String,
        venta: Double?,
        moneda: String = "USD"
    ): ApisNetTipoCambioResponse {
        return ApisNetTipoCambioResponse(
            origen = "SUNAT",
            compra = 3.4,
            venta = venta,
            moneda = moneda,
            fecha = fecha
        )
    }

    private class FakeApisNetTipoCambioApi(
        private val responder: (String?) -> ApisNetTipoCambioResponse
    ) : ApisNetTipoCambioApi {
        var llamadas: Int = 0
            private set

        override suspend fun obtenerTipoCambioSunat(
            fecha: String?
        ): ApisNetTipoCambioResponse {
            llamadas++
            return responder(fecha)
        }
    }
}
