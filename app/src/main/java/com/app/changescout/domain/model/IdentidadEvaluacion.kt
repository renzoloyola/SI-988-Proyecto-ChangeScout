package com.app.changescout.domain.model

import java.security.MessageDigest

/** Identifica los datos que afectan una lectura; stock y notas no cambian el precio unitario. */
fun ProductoImportado.huellaFicha(): String = huella(
    nombre.trim(), queryCompetencia.trim(), componentesCosto.precioFobUsd,
    componentesCosto.fleteUsd, componentesCosto.seguroUsd, componentesCosto.arancelesUsd,
    componentesCosto.otrosCargosUsd, margenObjetivoPct
)

fun ProductoImportado.contextoMercado(marketplace: String, nlp: String): String =
    huella(nombre.trim(), queryCompetencia.trim(), marketplace, nlp, "PE/PEN/15")

private fun huella(vararg valores: Any): String {
    val texto = valores.joinToString("") { valor -> valor.toString().let { "${it.length}:$it" } }
    return MessageDigest.getInstance("SHA-256").digest(texto.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte) }
}
