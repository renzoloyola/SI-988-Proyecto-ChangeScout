package com.app.changescout.backend

import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class ApifyAlternativaTest {
    private val gson = Gson()

    @Test fun entradaUsaBusquedaPaisYLimiteDelActorNuevo() {
        val config = ApifyConfig(null, "sourabhbgp/mercadolibre-scraper", 1000, 15, emptyList())
        val input = gson.toJsonTree(config.crearEntradaBusqueda("laptop hp", "pe", 100)).asJsonObject
        assertEquals("search", input["mode"].asString)
        assertEquals("laptop hp", input["searchQuery"].asString)
        assertEquals("PE", input["country"].asString)
        assertEquals(15, input["maxItems"].asInt)
        assertEquals("new", input["condition"].asString)
        assertFalse(input.has("searchTerm"))
    }

    @Test fun conservaFormatoDelActorAnterior() {
        val config = ApifyConfig(null, "scrapers_lat/mercadolibre-scraper", 1000, 15, listOf("RESIDENTIAL"))
        val input = gson.toJsonTree(config.crearEntradaBusqueda("mouse", "PE", 2)).asJsonObject
        assertEquals("mouse", input["searchTerm"].asString)
        assertEquals("pe", input["country"].asString)
        assertTrue(input.has("proxyConfiguration"))
    }

    @Test fun publicacionConProductIdNuloUsaItemYEnlaceDeLaOferta() {
        val item = gson.fromJson("""{"productId":null,"itemId":"MPE1087622060","catalogProductId":"MPE65737156","title":"Laptop HP","price":2449,"currency":"PEN","condition":"NewCondition","url":"https://example.org/catalogo","listingUrl":"https://example.org/oferta"}""", ApifyProductoDto::class.java)
        val publication = requireNotNull(item.toPublicacionResponse())
        assertEquals("MPE1087622060", publication.id)
        assertEquals("https://example.org/oferta", publication.url)
        assertEquals("new", publication.condition)
        assertEquals(2449.0, publication.price, 0.0)
    }

    @Test fun precioNoFinitoNoSeConvierteEnPublicacion() {
        val item = ApifyProductoDto("MPE1", "Laptop", Double.POSITIVE_INFINITY, "PEN", null, null)
        assertNull(item.toPublicacionResponse())
    }
}
