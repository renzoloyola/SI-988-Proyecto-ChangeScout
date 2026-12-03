package com.app.changescout.backend

import com.google.gson.annotations.SerializedName
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import java.io.IOException

fun Route.marketplaceRoutes(
    marketplace: ApifyMarketplaceService,
    apifyConfig: ApifyConfig,
    limites: LimiteConsultas
) {
    get("/marketplace/search") {
        val query = call.request.queryParameters["query"]?.trim().orEmpty()
        if (query.isBlank() || query.length > MAX_QUERY_CHARS || query.any { char -> char.isISOControl() }) {
            call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse("El query de competencia no tiene un formato valido.")
            )
            return@get
        }

        val limit = call.request.queryParameters["limit"]
            ?.toIntOrNull()
            ?.coerceIn(1, apifyConfig.maxItems)
            ?: apifyConfig.maxItems
        val country = call.request.queryParameters["country"]
            ?.trim()
            ?.takeIf { value -> value.isNotBlank() }
            ?: "PE"
        if (!COUNTRY_REGEX.matches(country)) {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("El pais debe usar codigo ISO de 2 letras."))
            return@get
        }

        if (!limites.admitir(call)) return@get
        try {
            call.respond(marketplace.buscar(query = query, country = country.uppercase(), limit = limit))
        } catch (error: ApifyConfigException) {
            call.respond(
                HttpStatusCode.ServiceUnavailable,
                ErrorResponse("El buscador de marketplace no esta disponible ahora.")
            )
        } catch (error: ApifyActorException) {
            call.respond(HttpStatusCode.BadGateway, ErrorResponse(error.message))
        } catch (error: HttpRequestTimeoutException) {
            call.respond(
                HttpStatusCode.GatewayTimeout,
                ErrorResponse("El marketplace esta demorando por consultas repetidas. Prueba otro producto o intenta de nuevo mas tarde.")
            )
        } catch (error: ClientRequestException) {
            call.respond(
                HttpStatusCode.BadGateway,
                ErrorResponse("El marketplace no acepto esta busqueda. Prueba con otro nombre de producto.")
            )
        } catch (error: ServerResponseException) {
            call.respond(
                HttpStatusCode.BadGateway,
                ErrorResponse("El marketplace no esta disponible ahora. Intenta nuevamente en unos minutos.")
            )
        } catch (error: IOException) {
            call.respond(
                HttpStatusCode.BadGateway,
                ErrorResponse("No se pudo conectar con el marketplace. Intenta nuevamente en unos minutos.")
            )
        } finally {
            limites.liberar()
        }
    }
}

private const val MAX_QUERY_CHARS = 80
private val COUNTRY_REGEX = Regex("^[A-Za-z]{2}$")

data class ApifyConfig(
    val token: String?,
    val actorId: String,
    val timeoutMillis: Long,
    val maxItems: Int,
    val proxyGroups: List<String>
) {
    val actorIdParaRuta: String = actorId.replace("/", "~")

    companion object {
        fun fromEnv(): ApifyConfig {
            return ApifyConfig(
                token = System.getenv("APIFY_TOKEN"),
                actorId = System.getenv("APIFY_ACTOR_ID")
                    ?: "sourabhbgp/mercadolibre-scraper",
                timeoutMillis = System.getenv("APIFY_TIMEOUT_MS")?.toLongOrNull()
                    ?.coerceIn(1_000L, 180_000L)
                    ?: 180_000L,
                maxItems = System.getenv("MARKETPLACE_MAX_ITEMS")?.toIntOrNull()?.coerceIn(1, 15)
                    ?: 15,
                proxyGroups = System.getenv("APIFY_PROXY_GROUPS")
                    ?.split(",")
                    ?.map { value -> value.trim() }
                    ?.filter { value -> value.isNotBlank() }
                    ?: listOf("RESIDENTIAL")
            )
        }
    }
}

private const val TTL_CACHE_MARKETPLACE_PREDETERMINADO_MS = 20L * 60L * 1000L
private const val MAX_STALE_CACHE_MARKETPLACE_MS = 6L * 60L * 60L * 1000L
private const val MAX_ENTRADAS_CACHE_MARKETPLACE = 64

private fun resolverTtlCacheMarketplaceMs(): Long =
    System.getenv("MARKETPLACE_CACHE_TTL_MS")
        ?.trim()
        ?.toLongOrNull()
        ?.takeIf { it >= 0L }
        ?: TTL_CACHE_MARKETPLACE_PREDETERMINADO_MS

private data class EntradaCacheMarketplace(
    val publicaciones: List<MarketplacePublicacionResponse>,
    val guardadoEnMillis: Long
)

/**
 * Cache en memoria acotada (LRU) para evitar llamadas repetidas a Apify en la VM B1s
 * y servir ultimo respaldo si el proveedor falla temporalmente.
 */
private class CacheMarketplaceMemoria(
    private val maxEntradas: Int,
    private val ahoraMillis: () -> Long
) {
    private val entradas = object : java.util.LinkedHashMap<String, EntradaCacheMarketplace>(
        maxEntradas.coerceAtLeast(1) + 1,
        0.75f,
        true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, EntradaCacheMarketplace>?
        ): Boolean = size > maxEntradas
    }

    @Synchronized
    fun obtenerSiVigente(clave: String, maxEdadMillis: Long): List<MarketplacePublicacionResponse>? {
        if (maxEdadMillis <= 0L) return null
        val entrada = entradas[clave] ?: return null
        val edad = ahoraMillis() - entrada.guardadoEnMillis
        return if (edad <= maxEdadMillis) entrada.publicaciones else null
    }

    @Synchronized
    fun guardar(clave: String, publicaciones: List<MarketplacePublicacionResponse>) {
        if (maxEntradas <= 0 || publicaciones.isEmpty()) return
        entradas[clave] = EntradaCacheMarketplace(
            publicaciones = publicaciones,
            guardadoEnMillis = ahoraMillis()
        )
    }
}

class ApifyMarketplaceService(
    private val client: HttpClient,
    private val config: ApifyConfig,
    private val cacheTtlMillis: Long = resolverTtlCacheMarketplaceMs(),
    private val staleMaxAgeMillis: Long = MAX_STALE_CACHE_MARKETPLACE_MS,
    maxEntradasCache: Int = MAX_ENTRADAS_CACHE_MARKETPLACE,
    private val ahoraMillis: () -> Long = { System.nanoTime() / 1_000_000L },
    private val baseUrl: String = "https://api.apify.com"
) {
    private val cache = CacheMarketplaceMemoria(maxEntradasCache, ahoraMillis)

    suspend fun buscar(
        query: String,
        country: String,
        limit: Int
    ): List<MarketplacePublicacionResponse> {
        val clave = construirClave(query, country, limit)
        cache.obtenerSiVigente(clave, cacheTtlMillis)?.let { return it }

        val token = config.token?.takeIf { value -> value.isNotBlank() }
            ?: throw ApifyConfigException("Falta APIFY_TOKEN en el backend.")
        val input = config.crearEntradaBusqueda(query, country, limit)

        return try {
            val response = client.post(
                "${baseUrl.trimEnd('/')}/v2/actors/${config.actorIdParaRuta}/run-sync-get-dataset-items"
            ) {
                header(HttpHeaders.Authorization, "Bearer $token")
                header(HttpHeaders.ContentType, ContentType.Application.Json)
                setBody(input)
            }
            if (response.status.value !in 200..299) {
                throw ApifyActorException("La fuente de precios respondio HTTP ${response.status.value}.")
            }
            val items = response.body<List<ApifyProductoDto>>()

            items.toMarketplacePublicaciones().also { resultado ->
                cache.guardar(clave, resultado)
            }
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException || error is ApifyConfigException) {
                throw error
            }
            cache.obtenerSiVigente(clave, staleMaxAgeMillis) ?: throw error
        }
    }

    private fun construirClave(query: String, country: String, limit: Int): String {
        val queryNormalizada = query.trim()
            .lowercase(java.util.Locale.ROOT)
            .replace(Regex("\\s+"), " ")
        val countryNormalizado = country.trim().uppercase(java.util.Locale.ROOT)
        return "$queryNormalizada|$countryNormalizado|$limit"
    }
}

internal fun List<ApifyProductoDto>.toMarketplacePublicaciones(): List<MarketplacePublicacionResponse> {
    val publicaciones = mapNotNull { item -> item.toPublicacionResponse() }
    val errores = mapNotNull { item -> item.error?.trim()?.takeIf { error -> error.isNotBlank() } }
        .distinct()
    if (publicaciones.isEmpty() && errores.isNotEmpty()) {
        throw ApifyActorException("La fuente de precios no pudo obtener publicaciones de Mercado Libre. Puede requerir revision del proveedor; reintentar no garantiza resolverlo.")
    }
    var sinId = 0
    return publicaciones.distinctBy { pub ->
        pub.id.trim().takeIf { it.isNotEmpty() } ?: "__anon_${sinId++}"
    }
}

data class ApifySearchInput(
    val searchTerm: String,
    val country: String,
    val maxItems: Int,
    val withDetails: Boolean = false,
    val proxyConfiguration: ApifyProxyConfig
)

internal fun ApifyConfig.crearEntradaBusqueda(query: String, country: String, limit: Int): Any {
    val maxItems = limit.coerceIn(1, this.maxItems)
    return if (actorId == "sourabhbgp/mercadolibre-scraper") {
        ApifyBusquedaSourabh(searchQuery = query, country = country.uppercase(), maxItems = maxItems)
    } else {
        ApifySearchInput(query, country.lowercase(), maxItems,
            proxyConfiguration = ApifyProxyConfig(apifyProxyGroups = proxyGroups))
    }
}

internal data class ApifyBusquedaSourabh(
    val searchQuery: String,
    val country: String,
    val maxItems: Int,
    val mode: String = "search",
    val condition: String = "new"
)

data class ApifyProxyConfig(
    val useApifyProxy: Boolean = true,
    val apifyProxyGroups: List<String>
)

data class ApifyProductoDto(
    @SerializedName("listingId")
    val listingId: String?,
    val title: String?,
    val price: Double?,
    val currency: String?,
    val url: String?,
    val error: String?,
    val itemId: String? = null,
    val productId: String? = null,
    val catalogProductId: String? = null,
    val condition: String? = null,
    val listingUrl: String? = null
) {
    fun toPublicacionResponse(): MarketplacePublicacionResponse? {
        if (!error.isNullOrBlank()) return null
        val publicacionId = listOf(listingId, itemId, productId, catalogProductId)
            .firstOrNull { !it.isNullOrBlank() } ?: return null
        val titulo = title?.takeIf { value -> value.isNotBlank() } ?: return null
        val precio = price?.takeIf { value -> value.isFinite() && value > 0.0 && value <= 1_000_000_000 } ?: return null
        val moneda = currency?.takeIf { value -> value.isNotBlank() } ?: "PEN"

        return MarketplacePublicacionResponse(
            id = publicacionId,
            title = titulo,
            price = precio,
            currency = moneda,
            condition = when (condition?.lowercase()) {
                "newcondition", "new" -> "new"
                "usedcondition", "used" -> "used"
                else -> condition
            },
            url = (listingUrl?.takeIf { it.isNotBlank() } ?: url).normalizarUrl()
        )
    }
}

data class MarketplacePublicacionResponse(
    val id: String,
    val title: String,
    val price: Double,
    val currency: String,
    val condition: String?,
    val url: String?
)

class ApifyConfigException(
    override val message: String
) : RuntimeException(message)

class ApifyActorException(
    override val message: String
) : RuntimeException(message)

private fun String?.normalizarUrl(): String? {
    val value = this?.takeIf { url -> url.isNotBlank() } ?: return null
    return if (value.startsWith("http://") || value.startsWith("https://")) {
        value
    } else {
        "https://$value"
    }
}
