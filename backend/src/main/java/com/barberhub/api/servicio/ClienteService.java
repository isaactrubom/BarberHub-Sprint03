package com.barberhub.api.servicio;

import com.barberhub.api.dto.ClienteDto.Cliente;
import com.barberhub.api.dto.ClienteDto.ClienteDetalle;
import com.barberhub.api.dto.ClienteDto.NuevoClientePeticion;
import com.barberhub.api.error.ApiException;
import com.barberhub.api.repositorio.UsuarioRepositorio;
import org.springframework.stereotype.Service;

import java.util.List;

/** Clientes para recepción: búsqueda y alta de clientes sin cuenta (reservas por teléfono o en el local). */
@Service
public class ClienteService {

    private final UsuarioRepositorio usuarios;

    public ClienteService(UsuarioRepositorio usuarios) {
        this.usuarios = usuarios;
    }

    public List<Cliente> buscar(String q) {
        return usuarios.buscarClientes(q, 20);
    }

    public ClienteDetalle detalle(int id) {
        return usuarios.detalleCliente(id).orElseThrow(() -> ApiException.noEncontrado("CLIENTE_NO_ENCONTRADO",
                "El cliente no existe"));
    }

    public Cliente crear(NuevoClientePeticion p) {
        String email = p.email() == null || p.email().isBlank() ? null : p.email().trim().toLowerCase();
        if (email != null && usuarios.existeEmail(email, null)) {
            throw ApiException.conflicto("EMAIL_DUPLICADO", "Ya existe un cliente con ese email");
        }
        int id = usuarios.insertarCliente(p.nombre().trim(), p.apellidos().trim(), email, null, p.telefono().trim(),
                "SIN_CUENTA");
        return usuarios.buscarCliente(id).orElseThrow();
    }
}
