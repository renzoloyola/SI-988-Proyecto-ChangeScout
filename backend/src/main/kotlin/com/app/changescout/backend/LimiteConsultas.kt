package com.app.changescout.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.principal
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.response.respond

/** Limites por proceso. El despliegue inicial usa una sola replica. */
class LimiteConsultas(
    private val maxActivos: Int = 2,
    private val maxPorUsuario: Int = 6,
    private val maxTotal: Int = 30,
    private val ahoraMillis: () -> Long = { System.nanoTime() / 1_000_000 }
) {
    init {
        require(maxActivos > 0) { "maxActivos debe ser positivo" }
        require(maxPorUsuario > 0) { "maxPorUsuario debe ser positivo" }
        require(maxTotal > 0) { "maxTotal debe ser positivo" }
    }

    private var inicio = ahoraMillis()
    private val porUsuario = mutableMapOf<String, Int>()
    private var total = 0
    private var activos = 0

    @Synchronized
    fun adquirir(usuario: String): Boolean {
        val ahora = ahoraMillis()
        if (ahora - inicio >= 60_000) {
            inicio = ahora
            porUsuario.clear()
            total = 0
        }
        val usados = porUsuario[usuario] ?: 0
        if (activos >= maxActivos || usados >= maxPorUsuario || total >= maxTotal) return false
        porUsuario[usuario] = usados + 1
        total++
        activos++
        return true
    }

    @Synchronized
    fun liberar() { check(activos > 0); activos-- }

    suspend fun admitir(call: ApplicationCall): Boolean {
        val usuario = call.principal<JWTPrincipal>()?.payload?.subject ?: "local"
        if (adquirir(usuario)) return true
        call.response.headers.append("Retry-After", "60")
        call.respond(HttpStatusCode.TooManyRequests, ErrorResponse("Hay demasiadas consultas. Espera un minuto e intenta nuevamente."))
        return false
    }
}
