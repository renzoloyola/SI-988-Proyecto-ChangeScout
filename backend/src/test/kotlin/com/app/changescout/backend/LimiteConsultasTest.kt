package com.app.changescout.backend

import org.junit.Assert.*
import org.junit.Test

class LimiteConsultasTest {
    @Test fun limitaConcurrenciaYRecuperaCupo() {
        val limite = LimiteConsultas()
        assertTrue(limite.adquirir("a"))
        assertTrue(limite.adquirir("b"))
        assertFalse(limite.adquirir("c"))
        limite.liberar()
        assertTrue(limite.adquirir("c"))
    }

    @Test fun limitaPorUsuarioYReiniciaAlMinuto() {
        var tiempo = 0L
        val limite = LimiteConsultas { tiempo }
        repeat(6) { assertTrue(limite.adquirir("a")); limite.liberar() }
        assertFalse(limite.adquirir("a"))
        assertTrue(limite.adquirir("b")); limite.liberar()
        tiempo = 60_000
        assertTrue(limite.adquirir("a"))
    }

    @Test fun limitaTotalInclusoConUsuariosDistintos() {
        val limite = LimiteConsultas()
        repeat(30) { assertTrue(limite.adquirir("usuario-$it")); limite.liberar() }
        assertFalse(limite.adquirir("otro"))
    }
}
