package com.app.changescout.privacy

import com.app.changescout.data.api.nlp.backend.toBackendNlpDto
import com.app.changescout.domain.model.ComponentesCostoImportacion
import com.app.changescout.domain.model.ProductoImportado
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class DatosMinimosTest {
    @Test fun a_enmascaraTextoExactoDelExamen() {
        val texto = "cliente ana@correo.com cel 987654321 dni 45678912"
        val resultado = Enmascarador.limpiar(texto)
        assertEquals("cliente [CORREO_OCULTO] cel [CELULAR_OCULTO] dni [DNI_OCULTO]",
            resultado)
        listOf("ana@correo.com", "987654321", "45678912").forEach {
            assertFalse(resultado.contains(it))
        }
    }

    @Test fun b_peticionExcluyeTodosLosCamposPrivados() {
        val entidad = ProductoImportado(
            id = 72L, nombre = "Audifonos", queryCompetencia = "audifonos",
            componentesCosto = ComponentesCostoImportacion(20.0, 1.0, 0.0, 0.0),
            cantidadDisponible = 5, margenObjetivoPct = 25.0,
            notas = "Nota privada de prueba")
        val json = Gson().toJsonTree(entidad.toBackendNlpDto()).asJsonObject
        assertEquals(setOf("nombre", "queryCompetencia"), json.keySet())
        assertEquals(entidad.nombre, json.get("nombre").asString)
        assertEquals(entidad.queryCompetencia, json.get("queryCompetencia").asString)
        listOf("id", "componentesCosto", "cantidadDisponible",
            "margenObjetivoPct", "notas").forEach { assertFalse(json.has(it)) }
        assertFalse(json.toString().contains("Nota privada de prueba"))
        // Esta entidad y petición no contienen coordenadas: no aplica redondeo.
        listOf("latitud", "longitud", "latitude", "longitude").forEach {
            assertFalse(json.has(it))
        }
    }
}
