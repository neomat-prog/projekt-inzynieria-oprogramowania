package pl.cinerent.common.db;

import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import oracle.jdbc.OracleConnection;
import oracle.jdbc.OracleTypes;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

/** Calls of PL/SQL functions and procedures (JDBC escape syntax, positional arguments). */
@Component
public class PlsqlCalls {

    /** Argument of an Oracle collection type, e.g. {@code new OracleArray("CINERENT.T_BARCODES", codes)}. */
    public record OracleArray(String type, Object[] elements) {
    }

    private final JdbcTemplate jdbc;

    public PlsqlCalls(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Function returning a SYS_REFCURSOR, mapped row by row. */
    public <T> List<T> cursorFunction(String function, RowMapper<T> mapper, Object... args) {
        return call("{? = call %s(%s)}", function, OracleTypes.CURSOR, args, cs -> {
            List<T> rows = new ArrayList<>();
            try (ResultSet rs = (ResultSet) cs.getObject(1)) {
                for (int row = 0; rs.next(); row++) {
                    rows.add(mapper.mapRow(rs, row));
                }
            }
            return rows;
        });
    }

    /** Function returning a NUMBER. */
    public BigDecimal numberFunction(String function, Object... args) {
        return call("{? = call %s(%s)}", function, Types.NUMERIC, args, cs -> cs.getBigDecimal(1));
    }

    public void procedure(String procedure, Object... args) {
        call("{call %s(%s)}", procedure, null, args, cs -> null);
    }

    /** @param outType SQL type of the function result, null for a procedure */
    private <T> T call(String template, String name, Integer outType, Object[] args, Result<T> result) {
        String sql = template.formatted(name, String.join(", ", Collections.nCopies(args.length, "?")));
        return jdbc.execute((ConnectionCallback<T>) con -> {
            try (CallableStatement cs = con.prepareCall(sql)) {
                int first = 1;
                if (outType != null) {
                    cs.registerOutParameter(first++, outType);
                }
                for (int i = 0; i < args.length; i++) {
                    bind(con, cs, first + i, args[i]);
                }
                cs.execute();
                return result.read(cs);
            }
        });
    }

    private static void bind(Connection con, CallableStatement cs, int index, Object value) throws SQLException {
        switch (value) {
            case null -> cs.setNull(index, Types.VARCHAR);
            case Boolean flag -> cs.setBoolean(index, flag);   // PL/SQL BOOLEAN
            case OracleArray(String type, Object[] elements) ->
                cs.setArray(index, con.unwrap(OracleConnection.class).createOracleArray(type, elements));
            default -> cs.setObject(index, value);
        }
    }

    @FunctionalInterface
    private interface Result<T> {
        T read(CallableStatement cs) throws SQLException;
    }
}
