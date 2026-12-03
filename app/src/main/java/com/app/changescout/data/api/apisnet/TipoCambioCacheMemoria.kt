package com.app.changescout.data.api.apisnet

import android.content.Context
import com.app.changescout.domain.model.CotizacionTipoCambio
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Persistencia local del historial de tipo de cambio para respaldo offline entre reinicios. */
interface AlmacenTipoCambio {
    fun cargar(): Map<LocalDate, CotizacionTipoCambio>
    fun guardar(entradas: Map<LocalDate, CotizacionTipoCambio>)
}

private object SinAlmacenTipoCambio : AlmacenTipoCambio {
    override fun cargar(): Map<LocalDate, CotizacionTipoCambio> = emptyMap()
    override fun guardar(entradas: Map<LocalDate, CotizacionTipoCambio>) = Unit
}

private data class EntradaTipoCambioDto(
    @SerializedName("fecha") val fecha: String?,
    @SerializedName("tasaVenta") val tasaVenta: Double?,
    @SerializedName("fuente") val fuente: String?,
    @SerializedName("obtenidoEnMs") val obtenidoEnMs: Long?
)

class AlmacenTipoCambioPreferencias(
    context: Context,
    private val gson: Gson = Gson()
) : AlmacenTipoCambio {
    private val prefs = context.getSharedPreferences(NOMBRE_PREFS, Context.MODE_PRIVATE)

    override fun cargar(): Map<LocalDate, CotizacionTipoCambio> {
        val raw = prefs.getString(CLAVE_COTIZACIONES, null) ?: return emptyMap()
        return runCatching {
            val lista = gson.fromJson(raw, Array<EntradaTipoCambioDto>::class.java).orEmpty()
            val resultado = linkedMapOf<LocalDate, CotizacionTipoCambio>()
            lista.forEach { dto ->
                val fecha = dto.fecha?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?: return@forEach
                val tasa = dto.tasaVenta?.takeIf { it.isFinite() && it > 0.0 } ?: return@forEach
                val fuente = dto.fuente?.takeIf { it.isNotBlank() } ?: return@forEach
                val instantMs = dto.obtenidoEnMs ?: return@forEach
                resultado[fecha] = CotizacionTipoCambio(
                    tasaVentaUsdPen = tasa,
                    nombreFuente = fuente,
                    obtenidoEn = Instant.ofEpochMilli(instantMs)
                )
            }
            resultado.toMap()
        }.getOrDefault(emptyMap())
    }

    override fun guardar(entradas: Map<LocalDate, CotizacionTipoCambio>) {
        runCatching {
            val dtos = entradas.entries.map { (fecha, cotizacion) ->
                EntradaTipoCambioDto(
                    fecha = fecha.toString(),
                    tasaVenta = cotizacion.tasaVentaUsdPen,
                    fuente = cotizacion.nombreFuente,
                    obtenidoEnMs = cotizacion.obtenidoEn.toEpochMilli()
                )
            }
            prefs.edit().putString(CLAVE_COTIZACIONES, gson.toJson(dtos)).apply()
        }
    }

    private companion object {
        const val NOMBRE_PREFS = "changescout_fx_cache"
        const val CLAVE_COTIZACIONES = "cotizaciones_v1"
    }
}

@Singleton
class TipoCambioCacheMemoria @Inject constructor(
    private val clock: Clock,
    private val almacen: AlmacenTipoCambio
) {
    constructor(clock: Clock) : this(clock, SinAlmacenTipoCambio)

    private val cache = linkedMapOf<LocalDate, CotizacionTipoCambio>().apply {
        putAll(almacen.cargar())
    }

    init {
        depurar()
    }

    @Synchronized
    fun obtener(fecha: LocalDate): CotizacionTipoCambio? {
        depurar()
        return cache[fecha]
    }

    @Synchronized
    fun guardar(
        fecha: LocalDate,
        cotizacion: CotizacionTipoCambio
    ) {
        cache[fecha] = cotizacion
        depurar()
        almacen.guardar(cache.toMap())
    }

    @Synchronized
    fun obtenerMasRecienteHasta(fechaMaxima: LocalDate): CotizacionTipoCambio? {
        depurar()
        return cache
            .filterKeys { fecha -> !fecha.isAfter(fechaMaxima) }
            .maxByOrNull { entry -> entry.key.toEpochDay() }
            ?.value
    }

    @Synchronized
    fun cantidadEntradas(): Int {
        depurar()
        return cache.size
    }

    private fun depurar() {
        val fechaMinima = LocalDate.now(clock).minusDays(DIAS_MAXIMOS_CACHE - 1L)
        val fechasObsoletas = cache.keys.filter { fecha -> fecha.isBefore(fechaMinima) }
        fechasObsoletas.forEach { fecha -> cache.remove(fecha) }

        while (cache.size > DIAS_MAXIMOS_CACHE) {
            val fechaMasAntigua = cache.keys.minOrNull() ?: return
            cache.remove(fechaMasAntigua)
        }
    }

    private companion object {
        const val DIAS_MAXIMOS_CACHE = 30
    }
}
