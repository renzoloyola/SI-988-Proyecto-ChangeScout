package com.app.changescout.app

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.changescout.BuildConfig
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.changescout.ui.navigation.NavegacionChangeScout
import com.app.changescout.ui.screens.auth.PantallaSesion
import com.app.changescout.ui.viewmodel.EventoSesion
import com.app.changescout.ui.viewmodel.ViewModelSesion

@Composable
fun AplicacionChangeScout(
    viewModelSesion: ViewModelSesion = hiltViewModel()
) {
    val state by viewModelSesion.uiState.collectAsStateWithLifecycle()

    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val consentimiento = androidx.compose.runtime.remember { com.app.changescout.privacy.Consentimientos(context) }
    var mostrarPrivacidad by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(consentimiento.leer() == null) }
    if (mostrarPrivacidad) {
        com.app.changescout.privacy.PantallaPrivacidad(consentimiento) { mostrarPrivacidad = false }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            ContenidoSesion(state, viewModelSesion)
        }
        if (!state.estaAutenticado) {
            androidx.compose.material3.TextButton(
                onClick = { mostrarPrivacidad = true },
                modifier = Modifier.fillMaxWidth().navigationBarsPadding()
            ) { Text("Privacidad") }
        }
        if (BuildConfig.DEMO_MODE) {
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer) {
                Text(
                    if (BuildConfig.LOCAL_DEMO_LOGIN) "DEMO · Datos simulados · Sin APIs ni IA"
                    else "Login Supabase · Mercado simulado · Sin IA",
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        } else if (BuildConfig.MARKETPLACE_BACKEND_URL.contains(".invalid")) {
            Surface(color = MaterialTheme.colorScheme.errorContainer) {
                Text("Servidor pendiente de configurar. Puedes gestionar tus productos.",
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun ContenidoSesion(
    state: com.app.changescout.ui.viewmodel.EstadoUiSesion,
    viewModelSesion: ViewModelSesion
) {

    if (state.estaAutenticado) {
        key(state.sesion?.userId) {
        NavegacionChangeScout(
            onCerrarSesion = {
                viewModelSesion.onEvent(EventoSesion.CerrarSesion)
            }
        )
        }
    } else {
        PantallaSesion(
            state = state,
            onEvent = viewModelSesion::onEvent
        )
    }
}
