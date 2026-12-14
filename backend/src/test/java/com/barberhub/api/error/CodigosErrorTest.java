package com.barberhub.api.error;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

/** Prueba unitaria: traducción de los SIGNAL de MariaDB a errores HTTP del contrato. */
class CodigosErrorTest {

    @Test
    void traduceFranjaOcupadaA409() {
        var e = CodigosError.desdeMensaje("(conn=42) FRANJA_OCUPADA: El barbero ya tiene una reserva en esa franja");
        assertThat(e.estado()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(e.codigo()).isEqualTo("FRANJA_OCUPADA");
        assertThat(e.getMessage()).isEqualTo("El barbero ya tiene una reserva en esa franja");
    }

    @Test
    void traduceReglasDeHorarioA400YRecursosA404() {
        assertThat(CodigosError.desdeMensaje("BARBERO_INACTIVO: x").estado()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(CodigosError.desdeMensaje("FUERA_DE_HORARIO: x").estado()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(CodigosError.desdeMensaje("BARBERO_NO_ENCONTRADO: x").estado()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(CodigosError.desdeMensaje("SIN_PERMISO: x").estado()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void soloReconoceErroresDeNegocioSqlstate45000() {
        assertThat(CodigosError.desdeBaseDeDatos(new RuntimeException(new SQLException("x", "45000")))).isPresent();
        assertThat(CodigosError.desdeBaseDeDatos(new RuntimeException(new SQLException("x", "23000")))).isEmpty();
    }

    @Test
    void mensajeSinFormatoEsDatosNoValidos() {
        assertThat(CodigosError.desdeMensaje("algo raro").codigo()).isEqualTo("DATOS_NO_VALIDOS");
    }
}
