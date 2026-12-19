package pl.cinerent.common.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Regression test of BUG-03: the context must be set on the connection that is returned. */
class CompanyContextDataSourceTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void setsCompanyOfTheUserOnTheReturnedConnection() throws Exception {
        DataSource pool = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        CallableStatement call = mock(CallableStatement.class);
        when(pool.getConnection()).thenReturn(connection);
        when(connection.prepareCall("{call rental_ctx_pkg.set_company(?)}")).thenReturn(call);
        login(7L);

        Connection returned = new CompanyContextDataSource(pool).getConnection();

        assertThat(returned).isSameAs(connection);
        verify(call).setLong(1, 7L);
        verify(call).execute();
    }

    @Test
    void clearsContextWithoutUser() throws Exception {
        DataSource pool = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        CallableStatement call = mock(CallableStatement.class);
        when(pool.getConnection()).thenReturn(connection);
        when(connection.prepareCall("{call rental_ctx_pkg.clear_context}")).thenReturn(call);

        new CompanyContextDataSource(pool).getConnection();

        verify(call).execute();
        verify(connection, never()).prepareCall("{call rental_ctx_pkg.set_company(?)}");
    }

    @Test
    void closesConnectionWhenContextCannotBeSet() throws Exception {
        DataSource pool = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(pool.getConnection()).thenReturn(connection);
        when(connection.prepareCall("{call rental_ctx_pkg.clear_context}"))
            .thenThrow(new java.sql.SQLException("ORA-04068"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new CompanyContextDataSource(pool).getConnection())
            .isInstanceOf(java.sql.SQLException.class);
        verify(connection).close();
    }

    static void login(Long companyId) {
        Jwt jwt = Jwt.withTokenValue("t")
            .header("alg", "HS256")
            .subject("1")
            .claim("companyId", companyId)
            .claim("role", "CLERK")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60))
            .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
