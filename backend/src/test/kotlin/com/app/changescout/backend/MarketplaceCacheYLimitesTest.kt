package com.app.changescout.backend

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MarketplaceCacheYLimitesTest {
    private val configConToken = ApifyConfig(
        token = "token-pruebas",
        actorId = "sourabhbgp/mercadolibre-scraper",
        timeoutMillis = 2_000L,
        maxItems = 15,
        proxyGroups = emptyList()
    )

    @Test
    fun limiteConsultasPersonalizadoPermiteOchoSolicitudesSeparadasPorRuta() {
        val limiteMarketplace = LimiteConsultas(maxActivos = 2, maxPorUsuario = 8, maxTotal = 32)
        val limiteNlp = LimiteConsultas(maxActivos = 3, maxPorUsuario = 10, maxTotal = 40)

        repeat(8) {
            assertTrue(limiteMarketplace.adquirir("user-1"))
            limiteMarketplace.liberar()
            assertTrue(limiteNlp.adquirir("user-1"))
            limiteNlp.liberar()
        }

        assertFalse(limiteMarketplace.adquirir("user-1"))
        assertTrue(limiteNlp.adquirir("user-1"))
        limiteNlp.liberar()
    }

    @Test
    fun deduplicaPublicacionesPorIdConservandoOrden() {
        val dtos = listOf(
            ApifyProductoDto("MPE-1", "Mouse Gamer", 89.0, "PEN", "https://example.com/1", null),
            ApifyProductoDto("MPE-1", "Mouse Gamer Duplicado", 90.0, "PEN", "https://example.com/1b", null),
            ApifyProductoDto("MPE-2", "Mouse Inalambrico", 110.0, "PEN", "https://example.com/2", null)
        )

        val resultado = dtos.toMarketplacePublicaciones()

        assertEquals(2, resultado.size)
        assertEquals(listOf("MPE-1", "MPE-2"), resultado.map { it.id })
    }

    @Test
    fun reutilizaCacheVigenteEvitaLlamadasYUsaRespaldoStaleSiProveedorFalla() = runBlocking {
        var ahoraMs = 1_000L
        val llamadas = AtomicInteger(0)
        val statusCode = AtomicInteger(200)
        val cuerpo = AtomicReference(
            """
            [
              {"listingId":"MPE-100","title":"Teclado Mecanico","price":199.0,"currency":"PEN","url":"https://ml.example/100"}
            ]
            """.trimIndent()
        )
        val server = crearServidorPrueba(llamadas, statusCode, cuerpo)
        val client = httpClient(2_000L)
        try {
            val service = ApifyMarketplaceService(
                client = client,
                config = configConToken,
                cacheTtlMillis = 1_000L,
                staleMaxAgeMillis = 10_000L,
                maxEntradasCache = 2,
                ahoraMillis = { ahoraMs },
                baseUrl = "http://127.0.0.1:${server.address.port}"
            )

            val primera = service.buscar("Teclado   Mecanico ", "PE", 10)
            val segundaNormalizada = service.buscar("teclado mecanico", "PE", 10)

            assertEquals(1, llamadas.get())
            assertEquals("MPE-100", primera.single().id)
            assertEquals(primera, segundaNormalizada)

            // Expira cache fresca, pero el proveedor falla con HTTP 500 -> debe devolver respaldo stale
            ahoraMs += 2_000L
            statusCode.set(500)
            cuerpo.set("""{"error":"upstream"}""")

            val respaldo = service.buscar("teclado mecanico", "PE", 10)
            assertEquals(2, llamadas.get())
            assertEquals("MPE-100", respaldo.single().id)

            // Expira tambien el respaldo stale -> ahora si debe propagar error HTTP 500
            ahoraMs += 15_000L
            try {
                service.buscar("teclado mecanico", "PE", 10)
                fail("Se esperaba excepcion cuando vence el respaldo stale")
            } catch (_: io.ktor.client.plugins.ServerResponseException) {
                // Esperado
            }

            // Si el actor responde 200 con error en dataset y no hay respaldo vigente -> ApifyActorException
            statusCode.set(200)
            cuerpo.set("""[{"error":"blocked"}]""")
            try {
                service.buscar("teclado mecanico", "PE", 10)
                fail("Se esperaba ApifyActorException ante error del actor")
            } catch (_: ApifyActorException) {
                // Esperado
            }
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun evictaEntradaMasAntiguaCuandoSuperaMaximoEnMemoria() = runBlocking {
        var ahoraMs = 5_000L
        val llamadas = AtomicInteger(0)
        val statusCode = AtomicInteger(200)
        val cuerpo = AtomicReference(
            """[{"listingId":"MPE-1","title":"Item","price":50.0,"currency":"PEN","url":"https://ml.example/1"}]"""
        )
        val server = crearServidorPrueba(llamadas, statusCode, cuerpo)
        val client = httpClient(2_000L)
        try {
            val service = ApifyMarketplaceService(
                client = client,
                config = configConToken,
                cacheTtlMillis = 60_000L,
                staleMaxAgeMillis = 60_000L,
                maxEntradasCache = 2,
                ahoraMillis = { ahoraMs },
                baseUrl = "http://127.0.0.1:${server.address.port}"
            )

            service.buscar("prod-a", "PE", 10)
            service.buscar("prod-b", "PE", 10)
            // Toca prod-a para que prod-b quede como menos reciente
            service.buscar("prod-a", "PE", 10)
            // Inserta prod-c -> evicta prod-b
            service.buscar("prod-c", "PE", 10)
            assertEquals(3, llamadas.get())

            // prod-a sigue en cache
            service.buscar("prod-a", "PE", 10)
            assertEquals(3, llamadas.get())

            // prod-b fue evictada -> vuelve a consultar
            service.buscar("prod-b", "PE", 10)
            assertEquals(4, llamadas.get())
        } finally {
            client.close()
            server.stop(0)
        }
    }

    private fun crearServidorPrueba(
        llamadas: AtomicInteger,
        statusCode: AtomicInteger,
        cuerpo: AtomicReference<String>
    ): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            llamadas.incrementAndGet()
            val bytes = cuerpo.get().toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
            exchange.sendResponseHeaders(statusCode.get(), bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        return server
    }
}
