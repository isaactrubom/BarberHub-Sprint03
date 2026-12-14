package com.barberhub.api.repositorio;

import com.barberhub.api.dto.AuthDto.Usuario;
import com.barberhub.api.dto.ClienteDto.Cliente;
import com.barberhub.api.dto.ClienteDto.ClienteDetalle;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import static com.barberhub.api.repositorio.Formatos.entero;
import static com.barberhub.api.repositorio.Formatos.fechaHora;

/** Acceso a la tabla usuario (clientes y recepción). Todas las consultas son parametrizadas. */
@Repository
public class UsuarioRepositorio {

    /** Datos necesarios para el login (incluye el hash, que nunca sale de la API). */
    public record Credenciales(int id, String rol, String estado, String passwordHash, Integer barberiaId) {
    }

    private static final String SELECT = """
            SELECT u.id_usuario, u.nombre, u.apellidos, u.email, u.telefono, u.avatar_url, r.codigo AS rol,
                   u.estado, u.id_barberia, u.fecha_registro
              FROM usuario u JOIN rol r ON r.id_rol = u.id_rol
            """;

    private static final RowMapper<Usuario> USUARIO = (rs, i) -> new Usuario(
            rs.getInt("id_usuario"), rs.getString("nombre"), rs.getString("apellidos"), rs.getString("email"),
            rs.getString("telefono"), rs.getString("avatar_url"), rs.getString("rol"), rs.getString("estado"),
            entero(rs, "id_barberia"), fechaHora(rs, "fecha_registro"));

    private static final RowMapper<Cliente> CLIENTE = (rs, i) -> new Cliente(
            rs.getInt("id_usuario"), rs.getString("nombre"), rs.getString("apellidos"), rs.getString("email"),
            rs.getString("telefono"), rs.getString("avatar_url"), rs.getString("rol"), rs.getString("estado"),
            fechaHora(rs, "fecha_registro"));

    private final JdbcClient jdbc;

    public UsuarioRepositorio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Credenciales> credenciales(String email) {
        return jdbc.sql("""
                        SELECT u.id_usuario, r.codigo AS rol, u.estado, u.password_hash, u.id_barberia
                          FROM usuario u JOIN rol r ON r.id_rol = u.id_rol
                         WHERE u.email = :email""")
                .param("email", email)
                .query((rs, i) -> new Credenciales(rs.getInt("id_usuario"), rs.getString("rol"),
                        rs.getString("estado"), rs.getString("password_hash"), entero(rs, "id_barberia")))
                .optional();
    }

    public Optional<String> hashPassword(int id) {
        return jdbc.sql("SELECT password_hash FROM usuario WHERE id_usuario = :id").param("id", id)
                .query(String.class).optional();
    }

    public Optional<Usuario> buscar(int id) {
        return jdbc.sql(SELECT + " WHERE u.id_usuario = :id").param("id", id).query(USUARIO).optional();
    }

    public boolean existeEmail(String email, Integer excluirId) {
        return jdbc.sql("SELECT COUNT(*) FROM usuario WHERE email = :email AND id_usuario <> :id")
                .param("email", email).param("id", excluirId == null ? 0 : excluirId)
                .query(Integer.class).single() > 0;
    }

    public int insertarCliente(String nombre, String apellidos, String email, String hash, String telefono,
                               String estado) {
        GeneratedKeyHolder clave = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO usuario (id_rol, nombre, apellidos, email, password_hash, telefono, estado)
                        VALUES ((SELECT id_rol FROM rol WHERE codigo = 'CLIENTE'), :nombre, :apellidos, :email,
                                :hash, :telefono, :estado)""")
                .param("nombre", nombre).param("apellidos", apellidos).param("email", email)
                .param("hash", hash).param("telefono", telefono).param("estado", estado)
                .update(clave);
        return clave.getKey().intValue();
    }

    public void actualizarPerfil(int id, String nombre, String apellidos, String email, String telefono) {
        jdbc.sql("""
                        UPDATE usuario SET nombre = :nombre, apellidos = :apellidos, email = :email, telefono = :telefono
                         WHERE id_usuario = :id""")
                .param("nombre", nombre).param("apellidos", apellidos).param("email", email)
                .param("telefono", telefono).param("id", id).update();
    }

    public void actualizarPassword(int id, String hash) {
        jdbc.sql("UPDATE usuario SET password_hash = :hash WHERE id_usuario = :id")
                .param("hash", hash).param("id", id).update();
    }

    public void actualizarAvatar(int id, String url) {
        jdbc.sql("UPDATE usuario SET avatar_url = :url WHERE id_usuario = :id").param("url", url).param("id", id)
                .update();
    }

    /** Búsqueda de clientes por nombre, apellidos, email o teléfono (recepción). */
    public List<Cliente> buscarClientes(String q, int limite) {
        String patron = "%" + (q == null ? "" : q.trim()) + "%";
        return jdbc.sql(SELECT + """
                         WHERE r.codigo = 'CLIENTE'
                           AND (CONCAT(u.nombre, ' ', u.apellidos) LIKE :q OR u.email LIKE :q
                                OR REPLACE(u.telefono, ' ', '') LIKE REPLACE(:q, ' ', ''))
                         ORDER BY u.apellidos, u.nombre
                         LIMIT :limite""")
                .param("q", patron).param("limite", limite).query(CLIENTE).list();
    }

    public Optional<ClienteDetalle> detalleCliente(int id) {
        return jdbc.sql("""
                        SELECT u.id_usuario, u.nombre, u.apellidos, u.email, u.telefono, u.avatar_url,
                               r.codigo AS rol, u.estado, u.fecha_registro,
                               (SELECT COUNT(*) FROM reserva x WHERE x.id_cliente = u.id_usuario) AS total
                          FROM usuario u JOIN rol r ON r.id_rol = u.id_rol
                         WHERE u.id_usuario = :id AND r.codigo = 'CLIENTE'""")
                .param("id", id)
                .query((rs, i) -> new ClienteDetalle(rs.getInt("id_usuario"), rs.getString("nombre"),
                        rs.getString("apellidos"), rs.getString("email"), rs.getString("telefono"),
                        rs.getString("avatar_url"), rs.getString("rol"), rs.getString("estado"),
                        fechaHora(rs, "fecha_registro"), rs.getInt("total")))
                .optional();
    }

    public Optional<Cliente> buscarCliente(int id) {
        return jdbc.sql(SELECT + " WHERE u.id_usuario = :id AND r.codigo = 'CLIENTE'").param("id", id)
                .query(CLIENTE).optional();
    }
}
