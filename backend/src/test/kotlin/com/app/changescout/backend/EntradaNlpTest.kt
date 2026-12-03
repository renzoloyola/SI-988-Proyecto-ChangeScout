package com.app.changescout.backend

import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class EntradaNlpTest {
    private val gson = Gson()
    private val producto = NlpProductoRequest(1, "Consola", "consola nueva")
    private val publicacion = NlpPublicacionRequest("p", "Consola nueva", 100.0, "PEN", null, null)

    @Test fun rechazaJsonSinCamposONulosSinLanzarExcepcion() {
        for (json in listOf("{}", "null", "{\"producto\":{},\"publicaciones\":[null]}", "{\"producto\":null,\"publicaciones\":[]}")) {
            assertFalse(gson.fromJson(json, NlpFiltroRequest::class.java).esValida())
        }
    }

    @Test fun limitaTamanoCantidadYPrecios() {
        assertTrue(NlpFiltroRequest(producto, listOf(publicacion)).esValida())
        assertFalse(NlpFiltroRequest(producto, List(16) { publicacion }).esValida())
        assertFalse(NlpFiltroRequest(producto.copy(queryCompetencia = "x".repeat(81)), listOf(publicacion)).esValida())
        assertFalse(NlpFiltroRequest(producto, listOf(publicacion.copy(price = Double.POSITIVE_INFINITY))).esValida())
    }

    @Test fun descartaElementosNulosEnRespuestaDelModelo() {
        val decision = gson.fromJson("""{"idsValidos":[null,"p"],"descartes":[null,{}]}""", LlmDecisionNlpResponse::class.java)
        val resultado = decision.toFiltroResponse(listOf(publicacion), "test")
        assertEquals(1, resultado.competidoresValidos)
        assertTrue(resultado.razonesDescarte.isEmpty())
    }
}
