package pl.cinerent.common.db;

import java.sql.CallableStatement;
import java.sql.ResultSet;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import oracle.jdbc.OracleTypes;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

/** Calls of PL/SQL functions that return a SYS_REFCURSOR, and of procedures. */
@Component
public class PlsqlCalls {

    private final JdbcTemplate jdbc;

    public PlsqlCalls(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public <T> List<T> cursorFunction(String function, RowMapper<T> mapper, Object... args) {
        String sql = "{? = call " + function + "(" + placeholders(args.length) + ")}";
        return jdbc.execute((ConnectionCallback<List<T>>) con -> {
            try (CallableStatement cs = con.prepareCall(sql)) {
                cs.registerOutParameter(1, OracleTypes.CURSOR);
                bind(cs, 2, args);
                cs.execute();
                List<T> rows = new ArrayList<>();
                try (ResultSet rs = (ResultSet) cs.getObject(1)) {
                    int row = 0;
                    while (rs.next()) {
                        rows.add(mapper.mapRow(rs, row++));
                    }
                }
                return rows;
            }
        });
    }

    public void procedure(String procedure, Object... args) {
        String sql = "{call " + procedure + "(" + placeholders(args.length) + ")}";
        jdbc.execute((ConnectionCallback<Void>) con -> {
            try (CallableStatement cs = con.prepareCall(sql)) {
                bind(cs, 1, args);
                cs.execute();
                return null;
            }
        });
    }

    private static void bind(CallableStatement cs, int first, Object[] args) throws java.sql.SQLException {
        for (int i = 0; i < args.length; i++) {
            if (args[i] == null) {
                cs.setNull(first + i, Types.VARCHAR);
            } else {
                cs.setObject(first + i, args[i]);
            }
        }
    }

    private static String placeholders(int n) {
        return String.join(", ", Collections.nCopies(n, "?"));
    }

    /**
     * Sets the company context on the connection of the current transaction
     * (used during login, before the user has a token).
     */
    public void setCompanyContext(long companyId) {
        procedure("rental_ctx_pkg.set_company", companyId);
    }
}
