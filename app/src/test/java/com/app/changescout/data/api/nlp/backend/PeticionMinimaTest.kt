package com.app.changescout.data.api.nlp.backend

import com.app.changescout.domain.model.*
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import org.junit.Assert.*
import org.junit.Test

class PeticionMinimaTest {
 @Test fun enviaSoloCamposNecesariosPorHttp() = runBlocking {
  val server = MockWebServer()
  server.start()
  try {
   server.enqueue(MockResponse().setBody("{}"))
   val api = Retrofit.Builder().baseUrl(server.url("/"))
    .addConverterFactory(GsonConverterFactory.create()).build().create(BackendNlpApi::class.java)
   val producto = ProductoImportado(72, "Audífonos", "audifonos", ComponentesCostoImportacion(20.0, 1.0, 0.0, 0.0), 5, notas="Nota privada")
   api.filtrarPublicaciones(BackendNlpRequest(producto.toBackendNlpDto(), emptyList()))
   val request = server.takeRequest()
   val body = request.body.readUtf8()
   val json = com.google.gson.JsonParser.parseString(body).asJsonObject
   assertEquals("/nlp/filter", request.path)
   assertEquals(setOf("nombre", "queryCompetencia"), json.getAsJsonObject("producto").keySet())
   assertFalse(body.contains("Nota privada"))
   println("HTTP capturado por MockWebServer: " + request.path + " " + body)
  } finally { server.shutdown() }
 }
}
