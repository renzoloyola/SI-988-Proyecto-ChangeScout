package com.app.changescout.data.auth

import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class RenovacionSesionTest {
    @Test fun respuestaTardiaNoRestauraSesionCerrada() {
        probarRespuestaTardia(200, cambiarUsuario = false)
    }

    @Test fun errorTardioNoCierraLaCuentaNueva() {
        probarRespuestaTardia(400, cambiarUsuario = true)
    }

    @Test fun tokenInvalidoCierraSesionPeroErrorTemporalLaConserva() {
        for (codigo in listOf(400, 401, 403, 500)) {
            MockWebServer().use { server ->
                server.enqueue(MockResponse().setResponseCode(codigo).setBody("{}"))
                server.start()
                val almacen = AlmacenMemoria()
                val repo = repositorio(server, almacen)
                assertNull(repo.refrescarTokenBloqueante())
                assertEquals(codigo == 500, almacen.obtenerSesion() != null)
            }
        }
    }

    @Test fun rechazoConTokenAnteriorReutilizaRenovacionSinOtraLlamada() {
        MockWebServer().use { server ->
            server.enqueue(respuesta(200))
            server.start()
            val almacen = AlmacenMemoria()
            val repo = repositorio(server, almacen)
            assertEquals("nuevo", repo.refrescarTokenBloqueante("anterior", 0))
            assertEquals("nuevo", repo.refrescarTokenBloqueante("anterior", 0))
            assertEquals(1, server.requestCount)
        }
    }

    private fun probarRespuestaTardia(codigo: Int, cambiarUsuario: Boolean) {
        val recibida = CountDownLatch(1)
        val continuar = CountDownLatch(1)
        val executor = Executors.newSingleThreadExecutor()
        MockWebServer().use { server ->
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    recibida.countDown()
                    check(continuar.await(5, TimeUnit.SECONDS))
                    return respuesta(codigo)
                }
            }
            server.start()
            val almacen = AlmacenMemoria()
            val repo = repositorio(server, almacen)
            try {
                val resultado = executor.submit<String?> { repo.refrescarTokenBloqueante() }
                assertTrue(recibida.await(5, TimeUnit.SECONDS))
                almacen.limpiar()
                if (cambiarUsuario) almacen.guardar(SupabaseSessionResponse("token-b", "refresh-b", SupabaseUserDto("b", "b@example.invalid")))
                continuar.countDown()
                assertNull(resultado.get(5, TimeUnit.SECONDS))
                assertEquals(if (cambiarUsuario) "b" else null, almacen.obtenerSesion()?.userId)
            } finally {
                continuar.countDown()
                executor.shutdownNow()
            }
        }
    }

    private fun repositorio(server: MockWebServer, almacen: AlmacenAutenticacion) = RepositorioSesionSupabase(
        Retrofit.Builder().baseUrl(server.url("/"))
            .addConverterFactory(GsonConverterFactory.create()).build().create(SupabaseAuthApi::class.java), almacen)

    private fun respuesta(codigo: Int) = MockResponse().setResponseCode(codigo)
        .setHeader("Content-Type", "application/json")
        .setBody("""{"access_token":"nuevo","refresh_token":"renovado","user":{"id":"a","email":"a@example.invalid"}}""")

    private class AlmacenMemoria : AlmacenAutenticacion {
        override val sesiones = MutableStateFlow<SesionUsuario?>(SesionUsuario("a", "a@example.invalid", "a"))
        private var version = 0L
        private var token: String? = "anterior"
        @Synchronized override fun versionActual() = version
        @Synchronized override fun obtenerToken() = token
        @Synchronized override fun obtenerRefreshToken() = token?.let { "refresh" }
        @Synchronized override fun obtenerSesion() = sesiones.value
        @Synchronized override fun guardar(sesion: SupabaseSessionResponse, nombreUsuarioLocal: String?, versionEsperada: Long?, renovacion: Boolean): SesionUsuario? {
            if (versionEsperada != null && versionEsperada != version) return null
            token = sesion.accessToken
            if (!renovacion) version++
            return SesionUsuario(requireNotNull(sesion.user?.id), requireNotNull(sesion.user.email), "test").also { sesiones.value = it }
        }
        @Synchronized override fun limpiar(versionEsperada: Long?) {
            if (versionEsperada != null && versionEsperada != version) return
            version++
            token = null
            sesiones.value = null
        }
    }
}
