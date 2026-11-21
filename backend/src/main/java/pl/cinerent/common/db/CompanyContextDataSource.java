package pl.cinerent.common.db;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import pl.cinerent.common.security.CurrentUser;

/**
 * Sets the company context of the VPD policies on every connection taken from the pool
 * (fix of BUG-03, IP report listing 3). Within one Spring transaction all statements use
 * the same connection, so the context holds for the whole use case.
 */
class CompanyContextDataSource extends DelegatingDataSource {

    CompanyContextDataSource(DataSource pool) { super(pool); }

    @Override
    public Connection getConnection() throws SQLException {
        Connection c = super.getConnection();
        Long companyId = CurrentUser.companyIdOrNull();   // from the JWT token
        String sql = (companyId != null)
            ? "{call rental_ctx_pkg.set_company(?)}"
            : "{call rental_ctx_pkg.clear_context}";
        try (CallableStatement cs = c.prepareCall(sql)) {
            if (companyId != null) cs.setLong(1, companyId);
            cs.execute();
        } catch (SQLException e) {
            c.close();
            throw e;
        }
        return c;
    }
}
