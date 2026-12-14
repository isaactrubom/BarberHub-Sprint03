package com.barberhub.app.ui.navegacion

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.barberhub.app.data.repo.RepositorioRemoto
import com.barberhub.app.ui.auth.*
import com.barberhub.app.ui.catalogo.*
import com.barberhub.app.ui.componentes.BannerDemo
import com.barberhub.app.ui.componentes.EstadoUi
import com.barberhub.app.ui.misreservas.*
import com.barberhub.app.ui.negocio.*
import com.barberhub.app.ui.perfil.*
import com.barberhub.app.ui.reserva.*
import com.barberhub.app.ui.tema.Bh

private data class Pestana(val ruta: String, val texto: String, val icono: ImageVector)
private val PESTANAS = listOf(
    Pestana("app/servicios", "Servicios", Icons.Outlined.ContentCut),
    Pestana("app/reservas", "Reservas", Icons.Outlined.CalendarMonth),
    Pestana("app/negocio", "Negocio", Icons.Outlined.Info),
    Pestana("app/perfil", "Perfil", Icons.Outlined.Person),
)

/** Mapa de navegación de la app de clientes (barra inferior: Servicios · Reservas · Negocio · Perfil). */
@Composable
fun NavegacionApp(alCambiarServidor: (String) -> Unit) {
    val nav = rememberNavController()
    val repo = LocalRepositorio.current
    val actual by nav.currentBackStackEntryAsState()
    val ruta = actual?.destination?.route

    // Si el token caduca o se invalida, vuelta al login (gestión segura de la sesión)
    LaunchedEffect(repo) {
        (repo as? RepositorioRemoto)?.sesionCaducada?.collect {
            nav.navigate("login?aviso=caducada") { popUpTo(0) }
        }
    }

    Scaffold(
        containerColor = Bh.Fondo,
        topBar = { if (repo.esDemo) Box(Modifier.statusBarsPadding()) { BannerDemo() } },
        bottomBar = {
            if (PESTANAS.any { it.ruta == ruta }) NavigationBar(containerColor = Bh.Superficie) {
                PESTANAS.forEach { p ->
                    NavigationBarItem(selected = ruta == p.ruta, onClick = {
                        nav.navigate(p.ruta) { popUpTo("app/servicios") { saveState = true }; launchSingleTop = true; restoreState = true }
                    }, icon = { Icon(p.icono, null) }, label = { Text(p.texto) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Bh.AzulOscuro, selectedTextColor = Bh.AzulOscuro,
                            indicatorColor = Bh.AzulSuave, unselectedIconColor = Bh.Gris, unselectedTextColor = Bh.Gris))
                }
            }
        },
    ) { relleno ->
        NavHost(nav, startDestination = if (repo.haySesion()) "app/servicios" else "bienvenida",
            modifier = Modifier.padding(relleno).then(if (repo.esDemo) Modifier else Modifier.statusBarsPadding())) {

            composable("bienvenida") {
                BienvenidaPantalla({ nav.navigate("registro") }, { nav.navigate("login?aviso=") }, alCambiarServidor)
            }
            composable("login?aviso={aviso}", listOf(navArgument("aviso") { defaultValue = "" })) { e ->
                val aviso = if (e.arguments?.getString("aviso") == "caducada") "Tu sesión ha caducado. Vuelve a entrar." else null
                LoginPantalla(vm { AuthViewModel(it) }, aviso, { if (!nav.popBackStack()) nav.navigate("bienvenida") },
                    { nav.navigate("app/servicios") { popUpTo(0) } }, { nav.navigate("registro") })
            }
            composable("registro") {
                RegistroPantalla(vm { AuthViewModel(it) }, { nav.popBackStack() }, { nav.navigate("app/servicios") { popUpTo(0) } })
            }

            // ---- Pestañas
            composable("app/servicios") {
                CatalogoPantalla(vm { CatalogoViewModel(it) }, { s -> nav.navigate("servicio/${s.id}") }, { nav.navigate("app/negocio") })
            }
            composable("app/reservas") {
                MisReservasPantalla(vm { MisReservasViewModel(it) }, { r -> nav.navigate("reservaDetalle/${r.id}") },
                    { nav.navigate("app/servicios") })
            }
            composable("app/negocio") { NegocioPantalla(vm { NegocioViewModel(it) }) }
            composable("app/perfil") {
                PerfilPantalla(vm { PerfilViewModel(it) }, { nav.navigate("perfil/editar") }, { nav.navigate("perfil/password") },
                    { nav.navigate("app/reservas") }, { nav.navigate("app/negocio") }, { nav.navigate("bienvenida") { popUpTo(0) } })
            }
            composable("perfil/editar") {
                EditarPerfilPantalla(vm(nav.getBackStackEntry("app/perfil")) { PerfilViewModel(it) }) { nav.popBackStack() }
            }
            composable("perfil/password") {
                CambiarPasswordPantalla(vm(nav.getBackStackEntry("app/perfil")) { PerfilViewModel(it) }) { nav.popBackStack() }
            }

            // ---- Catálogo → detalle → asistente de reserva
            composable("servicio/{id}", listOf(navArgument("id") { type = NavType.IntType })) { e ->
                val id = e.arguments!!.getInt("id")
                val catalogo = vm(nav.getBackStackEntry("app/servicios")) { CatalogoViewModel(it) }
                val lista = catalogo.servicios.collectAsStateWithLifecycle().value
                (lista as? EstadoUi.Exito)?.datos?.firstOrNull { it.id == id }?.let { s ->
                    DetalleServicioPantalla(s, { nav.popBackStack() }, { nav.navigate("reserva/$id") })
                }
            }
            navigation(startDestination = "reserva/barbero", route = "reserva/{servicioId}",
                arguments = listOf(navArgument("servicioId") { type = NavType.IntType })) {
                composable("reserva/barbero") { e ->
                    val r = reservaVm(nav, e)
                    ElegirBarberoPantalla(r, { nav.popBackStack() }, { nav.navigate("reserva/fecha") })
                }
                composable("reserva/fecha") { e ->
                    ElegirFechaPantalla(reservaVm(nav, e), { nav.popBackStack() }, { nav.navigate("reserva/hora") })
                }
                composable("reserva/hora") { e ->
                    ElegirHoraPantalla(reservaVm(nav, e), { nav.popBackStack() }, { nav.popBackStack() }, { nav.navigate("reserva/revisar") })
                }
                composable("reserva/revisar") { e ->
                    val catalogo = vm(nav.getBackStackEntry("app/servicios")) { CatalogoViewModel(it) }
                    val cliente = catalogo.usuario.collectAsStateWithLifecycle().value?.nombreCompleto ?: ""
                    RevisarPantalla(reservaVm(nav, e), cliente, { nav.popBackStack() }, { nav.navigate("reserva/ok") {
                        popUpTo("reserva/barbero") { inclusive = false }
                    } })
                }
                composable("reserva/ok") { e ->
                    ConfirmadaPantalla(reservaVm(nav, e), { nav.navigate("app/reservas") { popUpTo("app/servicios") } },
                        { nav.navigate("app/servicios") { popUpTo("app/servicios") { inclusive = true } } })
                }
            }
            composable("reservaDetalle/{id}", listOf(navArgument("id") { type = NavType.IntType })) { e ->
                val id = e.arguments!!.getInt("id")
                val negocio = vm { NegocioViewModel(it) }
                val direccion = (negocio.estado.collectAsStateWithLifecycle().value as? EstadoUi.Exito)?.datos
                    ?.let { "${it.nombre} · ${it.direccion}" } ?: "Navaja Studio"
                DetalleReservaPantalla(vm(clave = "detalle$id") { DetalleReservaViewModel(it, id) }, direccion) { nav.popBackStack() }
            }
        }
    }
}

/** El ViewModel del asistente vive en el subgrafo "reserva/{servicioId}" y lo comparten sus 5 pasos. */
@Composable
private fun reservaVm(nav: NavHostController, entrada: androidx.navigation.NavBackStackEntry): ReservaViewModel {
    val padre = remember(entrada) { nav.getBackStackEntry("reserva/{servicioId}") }
    val servicioId = padre.arguments!!.getInt("servicioId")
    return vm(padre) { ReservaViewModel(it, servicioId) }
}
