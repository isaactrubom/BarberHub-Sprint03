package com.barberhub.app

import android.app.Application

class BarberHubApp : Application() {
    lateinit var contenedor: AppContenedor
        private set

    override fun onCreate() {
        super.onCreate()
        contenedor = AppContenedor(this)
    }
}
