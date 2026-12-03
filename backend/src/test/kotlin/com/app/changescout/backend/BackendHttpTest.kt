package com.app.changescout.backend

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import org.junit.Assert.assertEquals
import org.junit.Test

class BackendHttpTest {
    private val apify = ApifyConfig(null, "test/actor", 1000, 15, emptyList())
    private val nlp = NlpConfig(null, "openai/gpt-oss-20b", "https://example.invalid", 1000, 15)

    @Test fun saludNoImplicaConfiguracionYLasRutasExigenSesion() = testApplication {
        application { module(apify, nlp, AuthConfig(true, "https://example.invalid/auth/v1", "https://example.invalid/jwks", "authenticated")) }
        assertEquals(HttpStatusCode.OK, client.get("/health").status)
        assertEquals(HttpStatusCode.ServiceUnavailable, client.get("/ready").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/marketplace/search?query=consola").status)
        assertEquals(HttpStatusCode.Unauthorized, client.post("/nlp/filter").status)
    }

    @Test fun jsonIncompletoNoProvocaError500() = testApplication {
        application { module(apify, nlp, AuthConfig(false, "", "", "")) }
        for (json in listOf("{}", "null", "{\"publicaciones\":[null]}")) {
            assertEquals(HttpStatusCode.BadRequest, client.post("/nlp/filter") {
                contentType(ContentType.Application.Json); setBody(json)
            }.status)
        }
    }
}
