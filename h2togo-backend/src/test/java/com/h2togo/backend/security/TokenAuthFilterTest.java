package com.h2togo.backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2togo.backend.usuarios.UsuarioRepository;
import jakarta.servlet.FilterChain;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Una falla momentánea de la base al validar el token no debe tratarse como "no autenticado":
 * la app cierra la sesión ante un 401, aunque el token del usuario siga siendo válido.
 */
class TokenAuthFilterTest {

    private final UsuarioRepository repo = mock(UsuarioRepository.class);
    private final TokenAuthFilter filtro = new TokenAuthFilter(repo, 30, 7);

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void fallaDeBaseResponde503YNoContinuaLaCadena() throws Exception {
        when(repo.findByTokenSesionHash(anyString()))
                .thenThrow(new DataAccessResourceFailureException("could not seek to end of file"));
        var req = new MockHttpServletRequest("GET", "/api/v1/usuarios/me");
        req.addHeader("Authorization", "Bearer token-valido");
        var res = new MockHttpServletResponse();
        FilterChain cadena = new MockFilterChain();

        filtro.doFilter(req, res, cadena);

        assertThat(res.getStatus()).isEqualTo(503);
        assertThat(res.getContentAsString()).contains("SERVICIO_NO_DISPONIBLE");
        assertThat(((MockFilterChain) cadena).getRequest()).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void tokenDesconocidoSigueLaCadenaSinAutenticar() throws Exception {
        when(repo.findByTokenSesionHash(anyString())).thenReturn(Optional.empty());
        var req = new MockHttpServletRequest("GET", "/api/v1/usuarios/me");
        req.addHeader("Authorization", "Bearer token-invalido");
        var res = new MockHttpServletResponse();
        var cadena = new MockFilterChain();

        filtro.doFilter(req, res, cadena);

        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(cadena.getRequest()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
