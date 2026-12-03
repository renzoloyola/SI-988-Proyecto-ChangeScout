    package com.app.changescout.privacy

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class ConsentimientoTest {
    private val almacen = AlmacenConsentimientoSimulado()
    private val analitica = AnaliticaSimulada()
    private val reloj = Clock.fixed(
        Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC)
    private val gestor = GestorConsentimiento(almacen, analitica, reloj)

    @Test fun a_sinDecision_ambosUsosApagados() {
        assertNull(gestor.leer())
        assertFalse(gestor.opciones().analitica)
        assertFalse(gestor.opciones().promociones)
        gestor.evento("producto_guardado")
        assertTrue(analitica.eventos.isEmpty())
    }

    @Test fun b_aceptarSoloAnalitica_guardaVersionYFecha() {
        assertTrue(gestor.guardar(analitica = true, promociones = false))
        // Simula reabrir la pantalla con el mismo almacenamiento.
        val reabierto = GestorConsentimiento(almacen, analitica, reloj)
        assertTrue(reabierto.opciones().analitica)
        assertFalse(reabierto.opciones().promociones)
        assertEquals("1.0", almacen.decision?.version)
        assertEquals("2026-10-30T12:00:00Z", almacen.decision?.fecha)
    }

    @Test fun c_retirarAnalitica_bloqueaEventoPosterior() {
        gestor.guardar(analitica = true, promociones = false)
        gestor.evento("antes_de_retirar")
        assertEquals(listOf("antes_de_retirar"), analitica.eventos)

        assertTrue(gestor.guardar(analitica = false, promociones = false))
        gestor.evento("producto_guardado")
        assertFalse(gestor.opciones().analitica)
        // El evento posterior nunca llegó al receptor simulado.
        assertEquals(listOf("antes_de_retirar"), analitica.eventos)
    }
}
