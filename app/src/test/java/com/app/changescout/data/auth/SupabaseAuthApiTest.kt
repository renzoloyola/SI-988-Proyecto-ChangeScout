package com.app.changescout.data.auth

import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class SupabaseAuthApiTest {
    private lateinit var server: MockWebServer
    private lateinit var api: SupabaseAuthApi
    private val publicKey = "sb_publishable_test_fixture"
    private val response = """{"access_token":"fixture-access","refresh_token":"fixture-refresh","user":{"id":"fixture-user","email":"demo@example.invalid"}}"""

    @Before fun setUp() {
        server = MockWebServer()
        server.start()
        api = Retrofit.Builder().baseUrl(server.url("/"))
            .addConverterFactory(GsonConverterFactory.create()).build().create(SupabaseAuthApi::class.java)
    }
    @After fun tearDown() { server.shutdown() }

    @Test fun login_enviaClavePublicaSinTratarlaComoJWT() = runBlocking {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(response))
        val session = api.iniciarSesion(publicKey, request = SupabaseAuthRequest("demo@example.invalid", "fixture-password"))
        val request = server.takeRequest()
        assertEquals("/auth/v1/token?grant_type=password", request.path)
        assertEquals(publicKey, request.getHeader("apikey"))
        assertNull(request.getHeader("Authorization"))
        val body = Gson().fromJson(request.body.readUtf8(), SupabaseAuthRequest::class.java)
        assertEquals("demo@example.invalid", body.email)
        assertEquals("fixture-access", session.accessToken)
        assertEquals("fixture-user", session.user?.id)
    }

    @Test fun signup_conservaNombreYPermiteRespuestaSinSesionHastaConfirmarCorreo() = runBlocking {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json")
            .setBody("""{"id":"fixture-user","email":"demo@example.invalid"}"""))
        val session = api.crearCuenta(publicKey, SupabaseAuthRequest(
            "demo@example.invalid", "fixture-password", mapOf("name" to "Renzo")
        ))
        val request = server.takeRequest()
        assertEquals("/auth/v1/signup", request.path)
        assertEquals(publicKey, request.getHeader("apikey"))
        assertNull(request.getHeader("Authorization"))
        assertTrue(request.body.readUtf8().contains("Renzo"))
        assertNull(session.accessToken)
    }

    @Test fun refresh_enviaRefreshTokenSinBearerDeClavePublica() {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(response))
        val result = api.refrescarSesionBloqueante(publicKey, request = SupabaseRefreshRequest("fixture-refresh")).execute()
        val request = server.takeRequest()
        assertEquals("/auth/v1/token?grant_type=refresh_token", request.path)
        assertEquals(publicKey, request.getHeader("apikey"))
        assertNull(request.getHeader("Authorization"))
        assertTrue(request.body.readUtf8().contains("refresh_token"))
        assertTrue(result.isSuccessful)
    }

    @Test fun recover_enviaApikeyYCorreoAlEndpointRecover() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200))
        val result = api.recuperarContrasena(publicKey, SupabaseRecoverRequest("demo@example.invalid"))
        val request = server.takeRequest()
        assertEquals("/auth/v1/recover", request.path)
        assertEquals(publicKey, request.getHeader("apikey"))
        assertNull(request.getHeader("Authorization"))
        assertTrue(request.body.readUtf8().contains("demo@example.invalid"))
        assertTrue(result.isSuccessful)
    }
}
