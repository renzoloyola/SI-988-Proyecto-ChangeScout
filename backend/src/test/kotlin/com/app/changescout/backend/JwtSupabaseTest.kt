package com.app.changescout.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.google.gson.Gson
import com.sun.net.httpserver.HttpServer
import io.ktor.client.request.get
import io.ktor.client.request.bearerAuth
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.InetSocketAddress
import java.security.KeyPairGenerator
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.time.Instant
import java.util.Base64
import java.util.Date

class JwtSupabaseTest {
    @Test fun verificaFirmaES256EmisorAudienciaRolYCaducidad() {
        val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val publicKey = pair.public as ECPublicKey
        fun coordinate(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(ByteArray(32).also { target ->
                val source = bytes.takeLast(32).toByteArray(); source.copyInto(target, 32 - source.size)
            })
        val jwks = Gson().toJson(mapOf("keys" to listOf(mapOf("kty" to "EC", "crv" to "P-256",
            "alg" to "ES256", "use" to "sig", "kid" to "fixture",
            "x" to coordinate(publicKey.w.affineX.toByteArray()), "y" to coordinate(publicKey.w.affineY.toByteArray())))))
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/jwks") { exchange ->
            val bytes = jwks.toByteArray(); exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong()); exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val issuer = "https://fixture.supabase.co/auth/v1"
        fun token(audience: String = "authenticated", role: String = "authenticated", expired: Boolean = false, emitidoPor: String = issuer) = JWT.create()
            .withKeyId("fixture").withIssuer(emitidoPor).withAudience(audience).withSubject("fixture-user")
            .withClaim("role", role).withExpiresAt(Date.from(Instant.now().plusSeconds(if (expired) -120 else 120)))
            .sign(Algorithm.ECDSA256(publicKey, pair.private as ECPrivateKey))
        try {
            testApplication {
                application { module(ApifyConfig(null, "test", 1000, 15, emptyList()),
                    NlpConfig(null, "test", "https://example.invalid", 1000, 15),
                    AuthConfig(true, issuer, "http://127.0.0.1:${server.address.port}/jwks", "authenticated")) }
                // Un query vacio llega a validacion solo si el JWT fue aceptado. No llama a Apify.
                assertEquals(HttpStatusCode.BadRequest, client.get("/marketplace/search") { bearerAuth(token()) }.status)
                for (invalid in listOf(token(audience = "otro"), token(role = "anon"), token(expired = true), token(emitidoPor = "https://otro.invalid"))) {
                    assertEquals(HttpStatusCode.Unauthorized, client.get("/marketplace/search") { bearerAuth(invalid) }.status)
                }
            }
        } finally { server.stop(0) }
    }
}
