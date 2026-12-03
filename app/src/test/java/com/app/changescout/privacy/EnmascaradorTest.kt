package com.app.changescout.privacy
import org.junit.Assert.*
import org.junit.Test
class EnmascaradorTest {
 @Test fun ocultaTodosLosDatosEnUnMensaje() {
  assertEquals("[CORREO_OCULTO] [CELULAR_OCULTO] [DNI_OCULTO]", Enmascarador.limpiar("alumno@example.test 987654321 12345678"))
 }
 @Test fun ocultaRepeticionesYConservaTexto() {
  assertEquals("DNI=[DNI_OCULTO]; [DNI_OCULTO]", Enmascarador.limpiar("DNI=12345678; 87654321"))
  assertEquals("Producto guardado", Enmascarador.limpiar("Producto guardado"))
 }
}
