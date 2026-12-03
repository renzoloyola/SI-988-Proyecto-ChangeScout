package com.app.changescout.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.changescout.data.auth.RepositorioSesionSupabase
import com.app.changescout.data.auth.SesionUsuario
import com.app.changescout.domain.model.ResultadoOperacion
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class EstadoUiSesion(
    val nombreUsuario: String = "",
    val email: String = "",
    val password: String = "",
    val modoRegistro: Boolean = false,
    val claveVisible: Boolean = false,
    val sesion: SesionUsuario? = null,
    val estaCargando: Boolean = false,
    val mensaje: String? = null,
    val mensajeExito: String? = null
) {
    val estaAutenticado: Boolean = sesion != null
}

sealed interface EventoSesion {
    data class NombreUsuarioCambiado(val valor: String) : EventoSesion
    data class EmailCambiado(val valor: String) : EventoSesion
    data class PasswordCambiado(val valor: String) : EventoSesion
    data class ModoRegistroCambiado(val crearCuenta: Boolean) : EventoSesion
    data object AlternarVisibilidadClave : EventoSesion
    data object RecuperarContrasena : EventoSesion
    data object IniciarSesion : EventoSesion
    data object CrearCuenta : EventoSesion
    data object IniciarDemostracion : EventoSesion
    data object CerrarSesion : EventoSesion
}

@HiltViewModel
class ViewModelSesion @Inject constructor(
    private val repositorioSesion: RepositorioSesionSupabase
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        EstadoUiSesion(sesion = repositorioSesion.sesionActual())
    )
    val uiState: StateFlow<EstadoUiSesion> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repositorioSesion.sesiones.collect { sesion ->
                _uiState.update { estado ->
                    if (sesion == null && estado.sesion != null) EstadoUiSesion()
                    else estado.copy(sesion = sesion)
                }
            }
        }
    }

    fun onEvent(event: EventoSesion) {
        when (event) {
            is EventoSesion.NombreUsuarioCambiado -> _uiState.update {
                it.copy(nombreUsuario = event.valor, mensaje = null, mensajeExito = null)
            }

            is EventoSesion.EmailCambiado -> _uiState.update {
                it.copy(email = event.valor, mensaje = null, mensajeExito = null)
            }

            is EventoSesion.PasswordCambiado -> _uiState.update {
                it.copy(password = event.valor, mensaje = null, mensajeExito = null)
            }

            is EventoSesion.ModoRegistroCambiado -> _uiState.update {
                it.copy(modoRegistro = event.crearCuenta, mensaje = null, mensajeExito = null)
            }

            EventoSesion.AlternarVisibilidadClave -> _uiState.update {
                it.copy(claveVisible = !it.claveVisible)
            }

            EventoSesion.RecuperarContrasena -> solicitarRecuperacionClave()
            EventoSesion.IniciarSesion -> autenticar(crearCuenta = false)
            EventoSesion.CrearCuenta -> autenticar(crearCuenta = true)
            EventoSesion.IniciarDemostracion -> {
                runCatching { repositorioSesion.iniciarDemostracionLocal() }
                    .onSuccess { _uiState.value = EstadoUiSesion(sesion = it) }
                    .onFailure { error -> _uiState.update { it.copy(mensaje = error.message) } }
            }
            EventoSesion.CerrarSesion -> {
                repositorioSesion.cerrarSesion()
                _uiState.value = EstadoUiSesion()
            }
        }
    }

    private fun solicitarRecuperacionClave() {
        val estado = _uiState.value
        if (estado.estaCargando) return
        val email = estado.email.trim()
        if (!EMAIL_REGEX.matches(email)) {
            _uiState.update {
                it.copy(
                    mensaje = "Ingresa un correo valido para recuperar tu clave.",
                    mensajeExito = null
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(estaCargando = true, mensaje = null, mensajeExito = null) }
            val resultado = repositorioSesion.recuperarContrasena(email)
            _uiState.update { estadoActual ->
                when (resultado) {
                    is ResultadoOperacion.Exito -> estadoActual.copy(
                        estaCargando = false,
                        mensaje = null,
                        mensajeExito = "Si el correo esta registrado, enviamos un enlace para restablecer tu clave."
                    )

                    is ResultadoOperacion.Fallo -> estadoActual.copy(
                        estaCargando = false,
                        mensaje = resultado.error.mensaje,
                        mensajeExito = null
                    )

                    is ResultadoOperacion.DatosObsoletos -> estadoActual.copy(estaCargando = false)
                }
            }
        }
    }

    private fun autenticar(crearCuenta: Boolean) {
        val estado = _uiState.value
        if (estado.estaCargando) return
        val nombreUsuario = estado.nombreUsuario.trim()
        val email = estado.email.trim()
        val password = estado.password
        if (!EMAIL_REGEX.matches(email) || password.length < 6) {
            _uiState.update {
                it.copy(
                    mensaje = "Ingresa un correo valido y una clave de al menos 6 caracteres.",
                    mensajeExito = null
                )
            }
            return
        }
        if (crearCuenta && nombreUsuario.isBlank()) {
            _uiState.update {
                it.copy(
                    mensaje = "Ingresa un nombre para identificar tu cuenta.",
                    mensajeExito = null
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(estaCargando = true, mensaje = null, mensajeExito = null) }
            val resultado = if (crearCuenta) {
                repositorioSesion.crearCuenta(email, password, nombreUsuario)
            } else {
                repositorioSesion.iniciarSesion(email, password, nombreUsuario.takeIf { it.isNotBlank() })
            }
            _uiState.update { estadoActual ->
                when (resultado) {
                    is ResultadoOperacion.Exito -> estadoActual.copy(
                        sesion = resultado.data,
                        estaCargando = false,
                        password = "",
                        mensaje = null,
                        mensajeExito = null
                    )

                    is ResultadoOperacion.Fallo -> estadoActual.copy(
                        estaCargando = false,
                        password = "",
                        mensaje = resultado.error.mensaje,
                        mensajeExito = null
                    )

                    is ResultadoOperacion.DatosObsoletos -> estadoActual.copy(
                        sesion = resultado.data,
                        estaCargando = false,
                        password = "",
                        mensaje = null,
                        mensajeExito = null
                    )
                }
            }
        }
    }

    private companion object {
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
