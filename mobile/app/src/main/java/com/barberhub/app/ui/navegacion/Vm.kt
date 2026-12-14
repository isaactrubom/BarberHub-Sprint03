package com.barberhub.app.ui.navegacion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.barberhub.app.AppContenedor
import com.barberhub.app.data.repo.Repositorio

val LocalContenedor = staticCompositionLocalOf<AppContenedor> { error("Sin contenedor") }
val LocalRepositorio = staticCompositionLocalOf<Repositorio> { error("Sin repositorio") }

/** Crea (o recupera) un ViewModel inyectándole el repositorio. */
@Composable
inline fun <reified VM : ViewModel> vm(
    propietario: ViewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current),
    clave: String? = null,
    crossinline crear: (Repositorio) -> VM,
): VM {
    val repo = LocalRepositorio.current
    return viewModel(propietario, key = clave, factory = viewModelFactory { initializer { crear(repo) } })
}
