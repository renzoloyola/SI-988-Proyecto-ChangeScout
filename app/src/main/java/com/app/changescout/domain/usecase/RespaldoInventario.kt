package com.app.changescout.domain.usecase

import com.app.changescout.domain.model.ComponentesCostoImportacion
import com.app.changescout.domain.model.ProductoImportado
import com.app.changescout.domain.model.ProductoRadarItem
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.annotations.SerializedName
import java.util.Locale

private data class ProductoRespaldoDto(
    @SerializedName("nombre") val nombre: String?,
    @SerializedName("queryCompetencia") val queryCompetencia: String?,
    @SerializedName("precioFobUsd") val precioFobUsd: Double?,
    @SerializedName("fleteUsd") val fleteUsd: Double? = 0.0,
    @SerializedName("seguroUsd") val seguroUsd: Double? = 0.0,
    @SerializedName("arancelesUsd") val arancelesUsd: Double? = 0.0,
    @SerializedName("otrosCargosUsd") val otrosCargosUsd: Double? = 0.0,
    @SerializedName("cantidadDisponible") val cantidadDisponible: Int?,
    @SerializedName("margenObjetivoPct") val margenObjetivoPct: Double? = 20.0,
    @SerializedName("notas") val notas: String? = null
)

private data class ArchivoRespaldoInventarioDto(
    @SerializedName("version") val version: Int? = 1,
    @SerializedName("productos") val productos: List<ProductoRespaldoDto>? = emptyList()
)

/**
 * Serializa e importa fichas de inventario sin incluir identificadores de cuenta ni credenciales.
 */
object RespaldoInventarioSerializer {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private const val MAX_PRODUCTOS_RESPALDO = 500

    fun exportarJson(productos: List<ProductoImportado>): String {
        val dtos = productos.map { item ->
            ProductoRespaldoDto(
                nombre = item.nombre,
                queryCompetencia = item.queryCompetencia,
                precioFobUsd = item.componentesCosto.precioFobUsd,
                fleteUsd = item.componentesCosto.fleteUsd,
                seguroUsd = item.componentesCosto.seguroUsd,
                arancelesUsd = item.componentesCosto.arancelesUsd,
                otrosCargosUsd = item.componentesCosto.otrosCargosUsd,
                cantidadDisponible = item.cantidadDisponible,
                margenObjetivoPct = item.margenObjetivoPct,
                notas = item.notas
            )
        }
        return gson.toJson(ArchivoRespaldoInventarioDto(version = 1, productos = dtos))
    }

    fun importarJson(rawJson: String): List<ProductoImportado> {
        require(rawJson.isNotBlank()) { "El archivo de respaldo esta vacio." }
        val archivo = runCatching {
            gson.fromJson(rawJson, ArchivoRespaldoInventarioDto::class.java)
        }.getOrNull() ?: throw IllegalArgumentException("El archivo JSON no tiene un formato valido.")

        val version = archivo.version ?: 1
        require(version == 1) { "Version de respaldo no compatible: $version." }

        val crudos = archivo.productos.orEmpty()
        require(crudos.size <= MAX_PRODUCTOS_RESPALDO) {
            "El archivo supera el maximo permitido de $MAX_PRODUCTOS_RESPALDO productos."
        }

        val validos = crudos.mapNotNull { dto -> aProductoValido(dto) }
        require(validos.isNotEmpty()) {
            "No se encontraron productos validos para importar."
        }
        return validos
    }

    fun exportarCsv(radar: List<ProductoRadarItem>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "Nombre,Busqueda,FOB_USD,Flete_USD,Seguro_USD,Aranceles_USD,Otros_USD," +
                "Total_USD,Stock,Margen_Objetivo_Pct,Precio_Mercado_PEN,Costo_PEN," +
                "Margen_Neto_Pct,Veredicto,Notas"
        )
        radar.forEach { item ->
            val p = item.producto
            val c = p.componentesCosto
            val ev = item.ultimaEvaluacion
            val fila = listOf(
                p.nombre.celdaCsvSegura(),
                p.queryCompetencia.celdaCsvSegura(),
                c.precioFobUsd.decimalCsv(),
                c.fleteUsd.decimalCsv(),
                c.seguroUsd.decimalCsv(),
                c.arancelesUsd.decimalCsv(),
                c.otrosCargosUsd.decimalCsv(),
                c.totalUsd().decimalCsv(),
                p.cantidadDisponible.toString(),
                p.margenObjetivoPct.decimalCsv(),
                ev?.precioPromedioRealPen?.decimalCsv().orEmpty(),
                ev?.costoTotalPen?.decimalCsv().orEmpty(),
                ev?.margenNetoPct?.decimalCsv().orEmpty(),
                ev?.veredicto?.name.orEmpty().celdaCsvSegura(),
                p.notas.orEmpty().celdaCsvSegura()
            )
            sb.appendLine(fila.joinToString(","))
        }
        return sb.toString()
    }

    private fun aProductoValido(dto: ProductoRespaldoDto): ProductoImportado? {
        val nombre = dto.nombre?.trim()?.take(160)?.takeIf { it.isNotEmpty() } ?: return null
        val query = dto.queryCompetencia
            ?.replace(Regex("[\\r\\n]+"), " ")
            ?.trim()
            ?.take(80)
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        val fob = dto.precioFobUsd?.takeIf { it.isFinite() && it > 0.0 } ?: return null
        val flete = (dto.fleteUsd ?: 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: return null
        val seguro = (dto.seguroUsd ?: 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: return null
        val aranceles = (dto.arancelesUsd ?: 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: return null
        val otros = (dto.otrosCargosUsd ?: 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: return null
        val cantidad = dto.cantidadDisponible?.takeIf { it > 0 } ?: return null
        val margen = (dto.margenObjetivoPct ?: 20.0).takeIf { it.isFinite() && it > 0.0 && it < 100.0 }
            ?: return null
        val notas = dto.notas?.trim()?.take(500)?.takeIf { it.isNotEmpty() }

        val producto = ProductoImportado(
            id = 0L,
            nombre = nombre,
            queryCompetencia = query,
            componentesCosto = ComponentesCostoImportacion(
                precioFobUsd = fob,
                fleteUsd = flete,
                seguroUsd = seguro,
                arancelesUsd = aranceles,
                otrosCargosUsd = otros
            ),
            cantidadDisponible = cantidad,
            margenObjetivoPct = margen,
            notas = notas
        )
        return producto.takeIf { it.estaListoParaEvaluacion() }
    }

    private fun Double.decimalCsv(): String = String.format(Locale.US, "%.2f", this)

    private fun String.celdaCsvSegura(): String {
        val limpio = replace("\r", " ").replace("\n", " ")
        val neutralizado = if (
            limpio.startsWith("=") ||
            limpio.startsWith("+") ||
            limpio.startsWith("-") ||
            limpio.startsWith("@")
        ) {
            "'$limpio"
        } else {
            limpio
        }
        return if (neutralizado.contains(',') || neutralizado.contains('"')) {
            "\"${neutralizado.replace("\"", "\"\"")}\""
        } else {
            neutralizado
        }
    }
}
