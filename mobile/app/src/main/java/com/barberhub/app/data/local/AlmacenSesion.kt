package com.barberhub.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Gestión segura del token: se guarda en EncryptedSharedPreferences, cifrado con una clave
 * AES-256 del Android Keystore (no se puede leer desde fuera de la app ni en una copia de seguridad,
 * allowBackup=false). Se borra al cerrar sesión o si la API responde 401.
 */
class AlmacenSesion(contexto: Context) {

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        contexto,
        "barberhub_sesion",
        MasterKey.Builder(contexto).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    var token: String?
        get() = prefs.getString("token", null)
        set(valor) = prefs.edit().putString("token", valor).apply()

    var urlApi: String?
        get() = prefs.getString("url_api", null)
        set(valor) = prefs.edit().putString("url_api", valor).apply()

    fun cerrar() = prefs.edit().remove("token").apply()
}
