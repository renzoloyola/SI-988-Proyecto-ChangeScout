package com.app.changescout.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.app.changescout.BuildConfig
import com.app.changescout.ui.screens.components.BotonPrimario
import com.app.changescout.ui.screens.components.FondoOperativo
import com.app.changescout.ui.screens.components.LogoChangeScout
import com.app.changescout.ui.theme.OutlineSubtle
import com.app.changescout.ui.viewmodel.EstadoUiSesion
import com.app.changescout.ui.viewmodel.EventoSesion

@Composable
fun PantallaSesion(
    state: EstadoUiSesion,
    onEvent: (EventoSesion) -> Unit
) {
    FondoOperativo {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val horizontal = maxWidth > maxHeight
                val contentModifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(PaddingValues(horizontal = 18.dp, vertical = 24.dp))
                if (horizontal) {
                    Row(
                        modifier = contentModifier,
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp)
                    ) {
                        MarcaSesion(modifier = Modifier.weight(1f))
                        TarjetaSesion(
                            state = state,
                            onEvent = onEvent,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 430.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = contentModifier,
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        MarcaSesion()
                        Spacer(modifier = Modifier.height(48.dp))
                        TarjetaSesion(
                            state = state,
                            onEvent = onEvent,
                            modifier = Modifier.widthIn(max = 430.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarcaSesion(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LogoChangeScout()
        Text(
            text = "Consulta el mercado. Protege tus evaluaciones.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TarjetaSesion(
    state: EstadoUiSesion,
    onEvent: (EventoSesion) -> Unit,
    modifier: Modifier = Modifier
) {
    if (BuildConfig.LOCAL_DEMO_LOGIN) {
        Card(modifier = modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Demostracion sin conexion", style = MaterialTheme.typography.titleLarge)
                Text("Prueba el registro, los calculos y el historial con precios y tipo de cambio simulados. No utiliza tu cuenta ni servicios externos.")
                state.mensaje?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                BotonPrimario(
                    texto = "Entrar a demostracion",
                    icono = Icons.AutoMirrored.Outlined.Login,
                    onClick = { onEvent(EventoSesion.IniciarDemostracion) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        return
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !state.modoRegistro,
                    onClick = { onEvent(EventoSesion.ModoRegistroCambiado(false)) },
                    label = { Text("Iniciar sesion") },
                    modifier = Modifier.weight(1f),
                    enabled = !state.estaCargando
                )
                FilterChip(
                    selected = state.modoRegistro,
                    onClick = { onEvent(EventoSesion.ModoRegistroCambiado(true)) },
                    label = { Text("Crear cuenta") },
                    modifier = Modifier.weight(1f),
                    enabled = !state.estaCargando
                )
            }

            if (state.modoRegistro) {
                CampoSesion(
                    value = state.nombreUsuario,
                    onValueChange = { value -> onEvent(EventoSesion.NombreUsuarioCambiado(value)) },
                    placeholder = "Nombre completo",
                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
            }

            CampoSesion(
                value = state.email,
                onValueChange = { value -> onEvent(EventoSesion.EmailCambiado(value)) },
                placeholder = "Correo",
                leadingIcon = { Icon(Icons.Outlined.Mail, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
            )

            CampoSesion(
                value = state.password,
                onValueChange = { value -> onEvent(EventoSesion.PasswordCambiado(value)) },
                placeholder = if (state.modoRegistro) "Clave (minimo 6 caracteres)" else "Clave",
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { onEvent(EventoSesion.AlternarVisibilidadClave) }) {
                        Icon(
                            imageVector = if (state.claveVisible) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = if (state.claveVisible) "Ocultar clave" else "Mostrar clave"
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (state.claveVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                }
            )

            if (!state.modoRegistro) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { onEvent(EventoSesion.RecuperarContrasena) },
                        enabled = !state.estaCargando
                    ) {
                        Text("Olvide mi clave")
                    }
                }
            }

            state.mensaje?.let { mensaje ->
                Text(
                    text = mensaje,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            state.mensajeExito?.let { exito ->
                Text(
                    text = exito,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (state.modoRegistro) {
                BotonPrimario(
                    texto = "Crear cuenta",
                    icono = Icons.Outlined.PersonAdd,
                    onClick = { onEvent(EventoSesion.CrearCuenta) },
                    modifier = Modifier.fillMaxWidth(),
                    cargando = state.estaCargando
                )
            } else {
                BotonPrimario(
                    texto = "Entrar",
                    icono = Icons.AutoMirrored.Outlined.Login,
                    onClick = { onEvent(EventoSesion.IniciarSesion) },
                    modifier = Modifier.fillMaxWidth(),
                    cargando = state.estaCargando
                )
            }
        }
    }
}

@Composable
private fun CampoSesion(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: @Composable () -> Unit,
    keyboardOptions: KeyboardOptions,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(placeholder) },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = true,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
            unfocusedBorderColor = OutlineSubtle,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
            focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
            unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            cursorColor = MaterialTheme.colorScheme.primary
        )
    )
}
