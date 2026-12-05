package pl.cinerent.common.db;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.UncategorizedSQLException;

class OracleErrorTranslatorTest {

    @Test
    void businessRuleOfPackageBecomesDomainException() {
        SQLException e = new SQLException(
            "ORA-20011: Rental limit exceeded (5)\nORA-06512: at \"CINERENT.PKG_RENTAL\", line 77", "72000", 20011);

        DomainException d = OracleErrorTranslator.toDomainException(e).orElseThrow();

        assertThat(d.code()).isEqualTo(ErrorCode.LIMIT_EXCEEDED);
        assertThat(d.getMessage()).isEqualTo("Rental limit exceeded (5)");
        assertThat(d.code().status().value()).isEqualTo(409);
    }

    @Test
    void ageRatingFromTriggerIsMapped() {
        SQLException e = new SQLException("ORA-20013: Age rating 18+ for \"Joker\", customer is 17", "72000", 20013);
        assertThat(OracleErrorTranslator.toDomainException(e).orElseThrow().code()).isEqualTo(ErrorCode.AGE_RATING);
    }

    @Test
    void unknownApplicationErrorIsBusinessRule() {
        SQLException e = new SQLException("ORA-20077: Something new", "72000", 20077);
        assertThat(OracleErrorTranslator.toDomainException(e).orElseThrow().code()).isEqualTo(ErrorCode.BUSINESS_RULE);
    }

    @Test
    void rowLockedByAnotherCounter() {
        SQLException e = new SQLException("ORA-00054: resource busy and acquire with NOWAIT specified", "61000", 54);
        assertThat(OracleErrorTranslator.toDomainException(e).orElseThrow().code()).isEqualTo(ErrorCode.ROW_LOCKED);
    }

    @Test
    void technicalErrorIsNotTranslated() {
        SQLException e = new SQLException("ORA-12541: TNS:no listener", "08006", 12541);
        assertThat(OracleErrorTranslator.toDomainException(e)).isEmpty();
    }

    @Test
    void findsSqlExceptionWrappedBySpring() {
        SQLException e = new SQLException("ORA-20012: Unpaid late fees: 6.00", "72000", 20012);
        UncategorizedSQLException wrapped = new UncategorizedSQLException("call", "{? = call ...}", e);
        assertThat(OracleErrorTranslator.findSqlException(wrapped)).containsSame(e);
        assertThat(OracleErrorTranslator.translate(wrapped).orElseThrow().code()).isEqualTo(ErrorCode.UNPAID_BALANCE);
    }
}
