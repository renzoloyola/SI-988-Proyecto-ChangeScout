package com.app.changescout.data.api.apisnet

import com.app.changescout.domain.model.CotizacionTipoCambio
import com.app.changescout.domain.model.ErrorOperacion
import com.app.changescout.domain.model.ResultadoOperacion
import com.app.changescout.domain.repository.ProveedorTipoCambio
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

class ProveedorTipoCambioApisNet @Inject constructor(
    private val api: ApisNetTipoCambioApi,
    private val cache: TipoCambioCacheMemoria,
    private val clock: Clock
) : ProveedorTipoCambio {
    override val nombreProveedor: String = ApisNetTipoCambioConfig.NOMBRE_PROVEEDOR

    override suspend fun obtenerTasaVentaUsdPen(): ResultadoOperacion<CotizacionTipoCambio> {
        val hoy = LocalDate.now(clock)
        cache.obtener(hoy)?.let { cotizacion ->
            return ResultadoOperacion.Exito(cotizacion)
        }

        return when (val resultadoHoy = consultar(fecha = hoy, enviarFecha = false)) {
            is ResultadoOperacion.Exito -> resultadoHoy
            is ResultadoOperacion.DatosObsoletos -> resultadoHoy
            is ResultadoOperacion.Fallo -> resolverFallback(
                fechaActual = hoy,
                causa = resultadoHoy.error
            )
        }
    }

    private suspend fun resolverFallback(
        fechaActual: LocalDate,
        causa: ErrorOperacion
    ): ResultadoOperacion<CotizacionTipoCambio> {
        val ayer = fechaActual.minusDays(1)
        cache.obtener(ayer)?.let { cotizacion ->
            return ResultadoOperacion.DatosObsoletos(cotizacion, causa)
        }

        return when (val resultadoAyer = consultar(fecha = ayer, enviarFecha = true)) {
            is ResultadoOperacion.Exito -> ResultadoOperacion.DatosObsoletos(
                data = resultadoAyer.data,
                causa = causa
            )
            is ResultadoOperacion.DatosObsoletos -> resultadoAyer
            is ResultadoOperacion.Fallo -> {
                val cotizacionCacheada = cache.obtenerMasRecienteHasta(fechaActual)
                if (cotizacionCacheada != null) {
                    ResultadoOperacion.DatosObsoletos(cotizacionCacheada, causa)
                } else {
                    resultadoAyer
                }
            }
        }
    }

    private suspend fun consultar(
        fecha: LocalDate,
        enviarFecha: Boolean
    ): ResultadoOperacion<CotizacionTipoCambio> {
        return try {
            val response = api.obtenerTipoCambioSunat(
                fecha = fecha.takeIf { enviarFecha }?.toString()
            )
            val cotizacion = response.toCotizacion(fechaSolicitada = fecha)
                ?: return ResultadoOperacion.Fallo(
                    ErrorOperacion.RespuestaInvalida(
                        proveedor = nombreProveedor,
                        mensaje = "APIS.net.pe no devolvio una tasa de venta USD/PEN valida."
                    )
                )

            val fechaFuente = requireNotNull(response.fechaLocalOrNull())
            if (fechaFuente.isAfter(fecha)) return ResultadoOperacion.Fallo(
                ErrorOperacion.RespuestaInvalida(nombreProveedor, "La cotizacion tiene una fecha futura."))
            cache.guardar(fechaFuente, cotizacion)
            if (fechaFuente.isBefore(fecha.minusDays(3))) {
                ResultadoOperacion.DatosObsoletos(cotizacion,
                    ErrorOperacion.RespuestaInvalida(nombreProveedor, "La ultima cotizacion publicada es del $fechaFuente."))
            } else ResultadoOperacion.Exito(cotizacion)
        } catch (error: CancellationException) {
            throw error
        } catch (error: SocketTimeoutException) {
            ResultadoOperacion.Fallo(
                ErrorOperacion.Timeout(
                    proveedor = nombreProveedor,
                    mensaje = "APIS.net.pe no respondio dentro del tiempo esperado."
                )
            )
        } catch (error: HttpException) {
            ResultadoOperacion.Fallo(
                ErrorOperacion.ProveedorNoDisponible(
                    proveedor = nombreProveedor,
                    mensaje = "APIS.net.pe respondio con HTTP ${error.code()}."
                )
            )
        } catch (error: IOException) {
            ResultadoOperacion.Fallo(
                ErrorOperacion.ProveedorNoDisponible(
                    proveedor = nombreProveedor,
                    mensaje = "No se pudo conectar con APIS.net.pe."
                )
            )
        } catch (error: RuntimeException) {
            ResultadoOperacion.Fallo(
                ErrorOperacion.RespuestaInvalida(
                    proveedor = nombreProveedor,
                    mensaje = "La respuesta de APIS.net.pe no tiene el formato esperado."
                )
            )
        }
    }

    private fun ApisNetTipoCambioResponse.toCotizacion(
        fechaSolicitada: LocalDate
    ): CotizacionTipoCambio? {
        if (!esUsd()) return null
        val tasaVenta = tasaVentaValida() ?: return null
        val fechaCotizacion = fechaLocalOrNull() ?: return null

        return CotizacionTipoCambio(
            tasaVentaUsdPen = tasaVenta,
            nombreFuente = "$nombreProveedor $fechaCotizacion",
            obtenidoEn = Instant.now(clock)
        )
    }
}
