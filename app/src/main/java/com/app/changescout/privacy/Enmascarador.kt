package com.app.changescout.privacy

object Enmascarador {
    fun limpiar(texto: String): String = texto
        .replace(Regex("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), "[CORREO_OCULTO]")
        .replace(Regex("(?<![0-9])[0-9]{9}(?![0-9])"), "[CELULAR_OCULTO]")
        .replace(Regex("(?<![0-9])[0-9]{8}(?![0-9])"), "[DNI_OCULTO]")
}

