package com.h2togo.backend.common;

import java.sql.SQLException;
import java.util.Set;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.transaction.CannotCreateTransactionException;

/**
 * Reconoce fallas momentáneas de la base de datos: conexión caída, recursos agotados o un error
 * interno del servidor como "could not seek to end of file" cuando el disco de red no responde.
 * Se reportan como 503 para que la app reintente la petición en lugar de mostrar un error.
 */
public final class FallaTransitoriaBd {

    /** Clases SQLSTATE: 08 conexión, 53 recursos, 57 intervención del operador, 58 sistema, XX interno. */
    private static final Set<String> CLASES = Set.of("08", "53", "57", "58", "XX");

    private FallaTransitoriaBd() {
    }

    public static boolean es(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof TransientDataAccessException
                    || t instanceof DataAccessResourceFailureException
                    || t instanceof CannotCreateTransactionException) {
                return true;
            }
            if (t instanceof SQLException sql && sql.getSQLState() != null && sql.getSQLState().length() >= 2
                    && CLASES.contains(sql.getSQLState().substring(0, 2))) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }
}
