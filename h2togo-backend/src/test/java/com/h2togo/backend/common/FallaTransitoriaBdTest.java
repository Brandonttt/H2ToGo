package com.h2togo.backend.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.jpa.JpaSystemException;

class FallaTransitoriaBdTest {

    @Test
    void errorInternoDelDiscoEsTransitorio() {
        var sql = new SQLException("could not seek to end of file", "XX000");
        assertThat(FallaTransitoriaBd.es(new JpaSystemException(new RuntimeException(sql)))).isTrue();
    }

    @Test
    void conexionCaidaEsTransitoria() {
        assertThat(FallaTransitoriaBd.es(new SQLException("connection refused", "08006"))).isTrue();
    }

    @Test
    void violacionDeRestriccionNoEsTransitoria() {
        var sql = new SQLException("duplicate key", "23505");
        assertThat(FallaTransitoriaBd.es(new DataIntegrityViolationException("dup", sql))).isFalse();
    }

    @Test
    void errorDeCodigoNoEsTransitorio() {
        assertThat(FallaTransitoriaBd.es(new IllegalStateException("bug"))).isFalse();
    }
}
