package com.app.changescout.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.app.changescout.BuildConfig
import com.app.changescout.data.api.backend.BackendProxyConfig
import com.app.changescout.domain.model.ErrorOperacion
import com.app.changescout.domain.model.ResultadoOperacion
import com.google.gson.annotations.SerializedName
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Interceptor
import okhttp3.Response
import retrofit2.Call
import retrofit2.HttpException
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface SupabaseAuthApi {
    @POST("auth/v1/token")
    suspend fun iniciarSesion(
        @Header("apikey") apiKey: String,
        @Query("grant_type") grantType: String = "password",
        @Body request: SupabaseAuthRequest
    ): SupabaseSessionResponse

    @POST("auth/v1/signup")
    suspend fun crearCuenta(
        @Header("apikey") apiKey: String,
        @Body request: SupabaseAuthRequest
    ): SupabaseSessionResponse

    @POST("auth/v1/token")
    fun refrescarSesionBloqueante(
        @Header("apikey") apiKey: String,
        @Query("grant_type") grantType: String = "refresh_token",
        @Body request: SupabaseRefreshRequest
    ): Call<SupabaseSessionResponse>

    @POST("auth/v1/recover")
    suspend fun recuperarContrasena(
        @Header("apikey") apiKey: String,
        @Body request: SupabaseRecoverRequest
    ): retrofit2.Response<Unit>
}

data class SupabaseAuthRequest(
    val email: String,
    val password: String,
    val data: Map<String, String>? = null
)

data class SupabaseRefreshRequest(
    @SerializedName("refresh_token")
    val refreshToken: String
)

data class SupabaseRecoverRequest(
    val email: String
)

data class SupabaseSessionResponse(
    @SerializedName("access_token")
    val accessToken: String?,
    @SerializedName("refresh_token")
    val refreshToken: String?,
    val user: SupabaseUserDto?
)

data class SupabaseUserDto(
    val id: String?,
    val email: String?,
    @SerializedName("user_metadata")
    val userMetadata: Map<String, Any?>? = null
) {
    fun nombreUsuario(): String? {
        return listOf("name", "full_name", "display_name").firstNotNullOfOrNull { key ->
            userMetadata?.get(key)?.toString()?.trim()?.takeIf { value -> value.isNotBlank() }
        }
    }
}

data class SesionUsuario(
    val userId: String,
    val email: String,
    val nombreUsuario: String
)

interface AlmacenAutenticacion {
    val sesiones: StateFlow<SesionUsuario?>
    fun obtenerToken(): String?
    fun obtenerSesion(): SesionUsuario?
    fun obtenerRefreshToken(): String?
    fun versionActual(): Long
    fun guardar(sesion: SupabaseSessionResponse, nombreUsuarioLocal: String? = null,
        versionEsperada: Long? = null, renovacion: Boolean = false): SesionUsuario?
    fun limpiar(versionEsperada: Long? = null)
}

@Singleton
class AlmacenSesion @Inject constructor(
    @ApplicationContext context: Context
) : AlmacenAutenticacion {
    private val preferencias = context.getSharedPreferences("sesion_usuario", Context.MODE_PRIVATE)
    private var version = 0L
    private val _sesiones = MutableStateFlow(obtenerSesion())
    override val sesiones = _sesiones.asStateFlow()

    @Synchronized override fun versionActual(): Long = version
    @Synchronized override fun obtenerToken(): String? = leer(KEY_TOKEN)

    @Synchronized override fun obtenerSesion(): SesionUsuario? {
        val userId = usuarioIdActual()
        val email = leer(KEY_EMAIL)
        val nombreUsuario = leer(KEY_NOMBRE_USUARIO)
        return if (userId != null && email != null && obtenerToken() != null) {
            SesionUsuario(
                userId = userId,
                email = email,
                nombreUsuario = nombreUsuario ?: email.nombreDesdeCorreo()
            )
        } else {
            null
        }
    }

    @Synchronized fun usuarioIdActual(): String? = leer(KEY_USER_ID)

    @Synchronized override fun obtenerRefreshToken(): String? = leer(KEY_REFRESH_TOKEN)

    @Synchronized override fun guardar(
        sesion: SupabaseSessionResponse,
        nombreUsuarioLocal: String?,
        versionEsperada: Long?,
        renovacion: Boolean
    ): SesionUsuario? {
        if (versionEsperada != null && versionEsperada != version) return null
        val token = sesion.accessToken?.takeIf { value -> value.isNotBlank() } ?: return null
        val refreshToken = sesion.refreshToken?.takeIf { value -> value.isNotBlank() }
            ?: obtenerRefreshToken().takeIf { renovacion }
            ?: return null
        val userId = sesion.user?.id?.takeIf { value -> value.isNotBlank() } ?: return null
        val email = sesion.user.email?.takeIf { value -> value.isNotBlank() } ?: return null
        val nombreUsuario = sesion.user.nombreUsuario()
            ?: nombreUsuarioLocal?.trim()?.takeIf { value -> value.isNotBlank() }
            ?: email.nombreDesdeCorreo()
        val guardado = preferencias.edit()
            .putString(KEY_TOKEN, token.cifrar())
            .putString(KEY_REFRESH_TOKEN, refreshToken.cifrar())
            .putString(KEY_USER_ID, userId.cifrar())
            .putString(KEY_EMAIL, email.cifrar())
            .putString(KEY_NOMBRE_USUARIO, nombreUsuario.cifrar())
            .commit()
        if (!guardado) return null
        if (!renovacion) version++
        return SesionUsuario(userId = userId, email = email, nombreUsuario = nombreUsuario).also {
            _sesiones.value = it
        }
    }

    @Synchronized override fun limpiar(versionEsperada: Long?) {
        if (versionEsperada != null && versionEsperada != version) return
        check(preferencias.edit().clear().commit()) { "No se pudo cerrar la sesion local." }
        version++
        _sesiones.value = null
    }

    private fun leer(key: String): String? {
        return preferencias.getString(key, null)
            ?.descifrar()
            ?.takeIf { value -> value.isNotBlank() }
    }

    private fun String.cifrar(): String {
        val cipher = Cipher.getInstance(CIFRADO)
        cipher.init(Cipher.ENCRYPT_MODE, llave())
        val cifrado = cipher.iv + cipher.doFinal(toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cifrado, Base64.NO_WRAP)
    }

    private fun String.descifrar(): String? {
        return runCatching {
            val data = Base64.decode(this, Base64.NO_WRAP)
            val iv = data.copyOfRange(0, IV_BYTES)
            val textoCifrado = data.copyOfRange(IV_BYTES, data.size)
            val cipher = Cipher.getInstance(CIFRADO)
            cipher.init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(textoCifrado), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun llave(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        keyStore.getKey(KEYSTORE_ALIAS, null)?.let { return it as SecretKey }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )
        keyGenerator.init(
            KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return keyGenerator.generateKey()
    }

    private companion object {
        const val KEY_TOKEN = "access_token"
        const val KEY_REFRESH_TOKEN = "refresh_token"
        const val KEY_USER_ID = "user_id"
        const val KEY_EMAIL = "email"
        const val KEY_NOMBRE_USUARIO = "nombre_usuario"
        const val KEYSTORE_ALIAS = "changescout_session_key"
        const val CIFRADO = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}

@Singleton
class RepositorioSesionSupabase @Inject constructor(
    private val api: SupabaseAuthApi,
    private val almacenSesion: AlmacenAutenticacion
) {
    val sesiones: StateFlow<SesionUsuario?> = almacenSesion.sesiones
    fun sesionActual(): SesionUsuario? = almacenSesion.obtenerSesion()

    fun iniciarDemostracionLocal(): SesionUsuario {
        check(BuildConfig.LOCAL_DEMO_LOGIN) { "Acceso local disponible solo en la variante demo." }
        return requireNotNull(almacenSesion.guardar(
            SupabaseSessionResponse(
                accessToken = "demo-local-sin-validez-remota",
                refreshToken = "demo-local-sin-validez-remota",
                user = SupabaseUserDto(
                    id = "demo-local", email = "demo@example.invalid",
                    userMetadata = mapOf("name" to "Demostracion local")
                )
            )
        )) { "No se pudo guardar la sesion local de demostracion." }
    }

    suspend fun iniciarSesion(
        email: String,
        password: String,
        nombreUsuarioLocal: String? = null
    ): ResultadoOperacion<SesionUsuario> {
        return autenticar(
            email = email,
            password = password,
            nombreUsuarioLocal = nombreUsuarioLocal,
            mensajeSinSesion = "No se pudo iniciar sesion."
        ) { request ->
            api.iniciarSesion(
                apiKey = SupabaseAuthConfig.ANON_KEY,
                request = request
            )
        }
    }

    suspend fun crearCuenta(
        email: String,
        password: String,
        nombreUsuario: String
    ): ResultadoOperacion<SesionUsuario> {
        val nombreLimpio = nombreUsuario.trim()
        return autenticar(
            email = email,
            password = password,
            nombreUsuarioLocal = nombreLimpio,
            mensajeSinSesion = "Cuenta creada. Revisa tu correo antes de iniciar sesion."
        ) { request ->
            api.crearCuenta(
                apiKey = SupabaseAuthConfig.ANON_KEY,
                request = request.copy(data = mapOf("name" to nombreLimpio))
            )
        }
    }

    suspend fun recuperarContrasena(email: String): ResultadoOperacion<Unit> {
        if (!SupabaseAuthConfig.estaConfigurado()) {
            return ResultadoOperacion.Fallo(
                ErrorOperacion.Validacion("Configura SUPABASE_URL y SUPABASE_ANON_KEY.")
            )
        }
        return try {
            val response = api.recuperarContrasena(
                apiKey = SupabaseAuthConfig.ANON_KEY,
                request = SupabaseRecoverRequest(email = email.trim())
            )
            if (response.isSuccessful) {
                ResultadoOperacion.Exito(Unit)
            } else {
                val mensaje = when (response.code()) {
                    429 -> "Demasiados intentos. Espera unos minutos antes de volver a intentar."
                    in 500..599 -> "Supabase no esta disponible en este momento. Intenta nuevamente."
                    else -> "No se pudo solicitar la recuperacion de clave."
                }
                ResultadoOperacion.Fallo(ErrorOperacion.Validacion(mensaje))
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: IOException) {
            ResultadoOperacion.Fallo(
                ErrorOperacion.ProveedorNoDisponible("Supabase Auth", "No se pudo conectar con Supabase.")
            )
        } catch (error: RuntimeException) {
            ResultadoOperacion.Fallo(
                ErrorOperacion.RespuestaInvalida("Supabase Auth", "Supabase devolvio una respuesta inesperada.")
            )
        }
    }

    fun cerrarSesion() {
        almacenSesion.limpiar()
    }

    @Synchronized
    fun refrescarTokenBloqueante(tokenRechazado: String? = almacenSesion.obtenerToken(),
        versionEsperada: Long = almacenSesion.versionActual()): String? {
        val version = almacenSesion.versionActual()
        if (version != versionEsperada) return null
        val sesionInicial = almacenSesion.obtenerSesion() ?: return null
        val tokenActual = almacenSesion.obtenerToken() ?: return null
        if (tokenRechazado != tokenActual) return tokenActual
        val refreshToken = almacenSesion.obtenerRefreshToken() ?: return null
        return try {
            val response = api.refrescarSesionBloqueante(
                apiKey = SupabaseAuthConfig.ANON_KEY,
                request = SupabaseRefreshRequest(refreshToken)
            ).execute()
            if (!response.isSuccessful) {
                if (response.code() in listOf(400, 401, 403)) {
                    almacenSesion.limpiar(version)
                }
                return null
            }
            val sesion = response.body() ?: return null
            if (sesion.user?.id != sesionInicial.userId) return null
            almacenSesion.guardar(sesion, versionEsperada = version, renovacion = true)
                ?.let { sesion.accessToken }
        } catch (error: RuntimeException) {
            null
        } catch (error: IOException) {
            null
        }
    }

    private suspend fun autenticar(
        email: String,
        password: String,
        nombreUsuarioLocal: String?,
        mensajeSinSesion: String,
        call: suspend (SupabaseAuthRequest) -> SupabaseSessionResponse
    ): ResultadoOperacion<SesionUsuario> {
        if (!SupabaseAuthConfig.estaConfigurado()) {
            return ResultadoOperacion.Fallo(
                ErrorOperacion.Validacion("Configura SUPABASE_URL y SUPABASE_ANON_KEY.")
            )
        }
        return try {
            val version = almacenSesion.versionActual()
            val response = call(SupabaseAuthRequest(email = email.trim(), password = password))
            val sesion = almacenSesion.guardar(response, nombreUsuarioLocal, versionEsperada = version)
                ?: return ResultadoOperacion.Fallo(
                    ErrorOperacion.Validacion(mensajeSinSesion)
                )
            ResultadoOperacion.Exito(sesion)
        } catch (error: CancellationException) {
            throw error
        } catch (error: HttpException) {
            ResultadoOperacion.Fallo(
                ErrorOperacion.Validacion(error.mensajeAutenticacion())
            )
        } catch (error: IOException) {
            ResultadoOperacion.Fallo(
                ErrorOperacion.ProveedorNoDisponible("Supabase Auth", "No se pudo conectar con Supabase.")
            )
        } catch (error: RuntimeException) {
            ResultadoOperacion.Fallo(
                ErrorOperacion.RespuestaInvalida("Supabase Auth", "Supabase devolvio una respuesta inesperada.")
            )
        }
    }
}

class InterceptorSesionBackend @Inject constructor(
    private val almacenSesion: AlmacenSesion,
    private val repositorioSesion: RepositorioSesionSupabase
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!request.url.toString().startsWith(BackendProxyConfig.BASE_URL)) {
            return chain.proceed(request)
        }

        val version = almacenSesion.versionActual()
        val token = almacenSesion.obtenerToken()
        val requestConToken = token?.let {
            request.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } ?: request

        val response = chain.proceed(requestConToken)
        if (response.code != 401) return response

        if (almacenSesion.versionActual() != version) return response
        val nuevoToken = repositorioSesion.refrescarTokenBloqueante(token, version) ?: return response
        response.close()

        return chain.proceed(
            request.newBuilder()
                .header("Authorization", "Bearer $nuevoToken")
                .build()
        )
    }
}

object SupabaseAuthConfig {
    val BASE_URL: String = BuildConfig.SUPABASE_URL.normalizarBaseUrl()
    val ANON_KEY: String = BuildConfig.SUPABASE_ANON_KEY

    fun estaConfigurado(): Boolean = BuildConfig.SUPABASE_URL.isNotBlank() && ANON_KEY.isNotBlank()

}

private fun HttpException.mensajeAutenticacion(): String {
    val codigo = runCatching {
        com.google.gson.Gson().fromJson(response()?.errorBody()?.string(), SupabaseAuthErrorDto::class.java)?.errorCode
    }.getOrNull()
    return when (codigo) {
        "email_not_confirmed" -> "Confirma tu correo con el enlace recibido y vuelve a iniciar sesion."
        "signup_disabled" -> "El registro de cuentas esta deshabilitado en Supabase."
        "over_email_send_rate_limit", "over_request_rate_limit" -> "Demasiados intentos. Espera unos minutos antes de volver a intentar."
        "weak_password" -> "La clave no cumple los requisitos de seguridad de Supabase. Usa una clave mas larga."
        "email_address_invalid" -> "El correo ingresado no es valido."
        else -> when (code()) {
            429 -> "Demasiados intentos. Espera unos minutos antes de volver a intentar."
            in 500..599 -> "Supabase no esta disponible en este momento. Intenta nuevamente."
            else -> "Credenciales no validas o usuario no confirmado."
        }
    }
}

private data class SupabaseAuthErrorDto(
    @SerializedName("error_code") val errorCode: String?
)

private fun String.normalizarBaseUrl(): String {
    val valor = trim()
    return when {
        valor.isBlank() -> "https://changescout-auth.invalid/"
        valor.endsWith("/") -> valor
        else -> "$valor/"
    }
}

private fun String.nombreDesdeCorreo(): String {
    return substringBefore("@").trim().takeIf { value -> value.isNotBlank() } ?: "Usuario"
}
