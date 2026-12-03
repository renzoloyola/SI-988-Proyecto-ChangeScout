package com.app.changescout.privacy

import java.time.Clock
import java.time.Instant

const val VERSION_POLITICA = "1.0"

data class DecisionPrivacidad(
    val analitica: Boolean,
    val promociones: Boolean,
    val version: String,
    val fecha: String
)

data class OpcionesPrivacidad(
    val analitica: Boolean = false,
    val promociones: Boolean = false
)

interface AlmacenConsentimiento {
    fun leer(): DecisionPrivacidad?
    fun guardar(decision: DecisionPrivacidad): Boolean
}

fun interface AnaliticaUso {
    fun registrar(evento: String)
}

// Lógica compartida por la app real y las pruebas JVM; no depende de Android.
class GestorConsentimiento(
    private val almacen: AlmacenConsentimiento,
    private val analitica: AnaliticaUso,
    private val reloj: Clock = Clock.systemUTC()
) {
    fun leer(): DecisionPrivacidad? = almacen.leer()
        ?.takeIf { it.version == VERSION_POLITICA }

    fun opciones(): OpcionesPrivacidad = leer()?.let {
        OpcionesPrivacidad(it.analitica, it.promociones)
    } ?: OpcionesPrivacidad()

    fun guardar(analitica: Boolean, promociones: Boolean): Boolean = almacen.guardar(
        DecisionPrivacidad(analitica, promociones, VERSION_POLITICA,
            Instant.now(reloj).toString())
    )

    fun evento(nombre: String) {
        // Consultar la decisión vigente en cada evento permite revocación inmediata.
        if (leer()?.analitica == true) analitica.registrar(nombre)
    }
}
