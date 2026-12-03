package com.app.changescout.privacy

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

object RegistroSeguro {
    // Única salida de log de la app: siempre enmascarada.
    fun info(mensaje: String) {
        Log.i("ChangeScoutSeguro", Enmascarador.limpiar(mensaje))
    }
}

private class PreferenciasConsentimiento(context: Context) : AlmacenConsentimiento {
    private val prefs = context.getSharedPreferences("privacidad", Context.MODE_PRIVATE)
    override fun leer(): DecisionPrivacidad? {
        val version = prefs.getString("version", null) ?: return null
        val fecha = prefs.getString("fecha", null) ?: return null
        return DecisionPrivacidad(prefs.getBoolean("analitica", false),
            prefs.getBoolean("promociones", false), version, fecha)
    }
    override fun guardar(decision: DecisionPrivacidad): Boolean = prefs.edit()
        .putBoolean("analitica", decision.analitica)
        .putBoolean("promociones", decision.promociones)
        .putString("version", decision.version)
        .putString("fecha", decision.fecha).commit()
}

@Singleton
class Consentimientos @Inject constructor(@ApplicationContext context: Context) {
    private val gestor = GestorConsentimiento(
        PreferenciasConsentimiento(context),
        AnaliticaUso { RegistroSeguro.info("Analítica: $it") }
    )
    fun leer(): DecisionPrivacidad? = gestor.leer()
    fun opciones(): OpcionesPrivacidad = gestor.opciones()
    fun guardar(analitica: Boolean, promociones: Boolean): Boolean =
        gestor.guardar(analitica, promociones)
    fun evento(nombre: String) = gestor.evento(nombre)
}
