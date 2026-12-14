package com.barberhub.app.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barberhub.app.data.remoto.RegistroPeticion
import com.barberhub.app.data.repo.Repositorio
import com.barberhub.app.data.repo.Resultado
import kotlinx.coroutines.launch

/** Login (M04/M05) y registro (M02/M03). Los errores por campo vienen de "detalles" del contrato. */
class AuthViewModel(private val repo: Repositorio) : ViewModel() {
    var nombre by mutableStateOf("")
    var apellidos by mutableStateOf("")
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var telefono by mutableStateOf("")
    var aceptaPrivacidad by mutableStateOf(false)
    var cargando by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var erroresCampo by mutableStateOf<Map<String, String>>(emptyMap()); private set

    fun entrar(alEntrar: () -> Unit) {
        if (email.isBlank() || password.isBlank()) { error = "Escribe tu email y tu contraseña"; return }
        ejecutar({ repo.login(email.trim(), password) }, alEntrar)
    }

    fun registrar(alEntrar: () -> Unit) {
        val locales = buildMap {
            if (nombre.isBlank()) put("nombre", "Escribe tu nombre")
            if (apellidos.isBlank()) put("apellidos", "Escribe tus apellidos")
            if (!email.contains("@")) put("email", "Escribe un email válido")
            if (password.length < 8) put("password", "Mínimo 8 caracteres, con letras y números")
            if (!aceptaPrivacidad) put("aceptaPrivacidad", "Debes aceptar la política de privacidad")
        }
        if (locales.isNotEmpty()) { erroresCampo = locales; error = "Revisa los campos marcados"; return }
        ejecutar({ repo.registro(RegistroPeticion(nombre.trim(), apellidos.trim(), email.trim(), password,
            telefono.ifBlank { null }, aceptaPrivacidad)) }, alEntrar)
    }

    private fun ejecutar(op: suspend () -> Resultado<*>, alEntrar: () -> Unit) {
        error = null
        erroresCampo = emptyMap()
        cargando = true
        viewModelScope.launch {
            when (val r = op()) {
                is Resultado.Ok -> { password = ""; alEntrar() }
                is Resultado.Fallo -> {
                    error = r.error.mensaje
                    erroresCampo = r.error.detalles.filter { it.campo != null }.associate { it.campo!! to it.mensaje }
                }
            }
            cargando = false
        }
    }
}
