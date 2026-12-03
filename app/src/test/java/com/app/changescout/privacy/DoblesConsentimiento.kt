package com.app.changescout.privacy

// Memoria aislada por prueba; no usa SharedPreferences ni disco.
class AlmacenConsentimientoSimulado : AlmacenConsentimiento {
    var decision: DecisionPrivacidad? = null
        private set
    override fun leer(): DecisionPrivacidad? = decision
    override fun guardar(decision: DecisionPrivacidad): Boolean {
        this.decision = decision
        return true
    }
}

// Espía: registra qué eventos recibió sin Logcat ni red.
class AnaliticaSimulada : AnaliticaUso {
    val eventos = mutableListOf<String>()
    override fun registrar(evento: String) {
        eventos.add(evento)
    }
}
