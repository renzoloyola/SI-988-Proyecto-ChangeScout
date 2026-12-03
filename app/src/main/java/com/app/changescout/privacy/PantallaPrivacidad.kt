package com.app.changescout.privacy

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun PantallaPrivacidad(almacen: Consentimientos, alGuardar: () -> Unit) {
    val decision = remember { almacen.leer() }
    val opciones = remember { almacen.opciones() }
    var analitica by remember { mutableStateOf(opciones.analitica) }
    var promociones by remember { mutableStateOf(opciones.promociones) }
    var error by remember { mutableStateOf(false) }
    BackHandler(enabled = decision == null) { }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState())
            .padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("Privacidad", style = MaterialTheme.typography.headlineLarge)
            Text("Tú decides qué datos se usan. Puedes cambiar estas opciones desde tu perfil.")
            Text("Analítica de uso", style = MaterialTheme.typography.titleMedium)
            Text("Permite registrar eventos de uso en el teléfono para mejorar la app. Sin identificadores personales.")
            Switch(checked = analitica, onCheckedChange = { analitica = it })
            Text("Notificaciones promocionales", style = MaterialTheme.typography.titleMedium)
            Text("Autoriza avisos de ofertas. Actualmente no hay campañas ni servicio de envío conectado.")
            Switch(checked = promociones, onCheckedChange = { promociones = it })
            Text("El login y los productos funcionan aunque rechaces ambos usos. Política 1.0.")
            decision?.let { Text("Guardado: ${it.fecha} · Versión ${it.version}") }
            if (error) Text("No se pudo guardar. Intenta nuevamente.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    if (almacen.guardar(false, false)) alGuardar() else error = true
                }, modifier = Modifier.weight(1f)) { Text("Rechazar todo") }
                OutlinedButton(onClick = {
                    if (almacen.guardar(analitica, promociones)) alGuardar() else error = true
                }, modifier = Modifier.weight(1f)) { Text("Aceptar selección") }
            }
        }
    }
}
