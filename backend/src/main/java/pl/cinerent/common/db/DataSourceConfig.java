package pl.cinerent.common.db;

import java.sql.SQLException;
import javax.sql.DataSource;
import oracle.ucp.jdbc.PoolDataSource;
import oracle.ucp.jdbc.PoolDataSourceFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Oracle UCP connection pool wrapped in {@link CompanyContextDataSource}, so that every
 * connection taken from the pool carries the company of the current user (VPD, RB-11).
 */
@Configuration
public class DataSourceConfig {

    @Bean
    public DataSource dataSource(@Value("${spring.datasource.url}") String url,
                                 @Value("${spring.datasource.username}") String user,
                                 @Value("${spring.datasource.password}") String password,
                                 @Value("${cinerent.db.pool-max:20}") int maxPool) throws SQLException {
        PoolDataSource pool = PoolDataSourceFactory.getPoolDataSource();
        pool.setConnectionFactoryClassName("oracle.jdbc.pool.OracleDataSource");
        pool.setConnectionPoolName("cinerent-pool");
        pool.setURL(url);
        pool.setUser(user);
        pool.setPassword(password);
        pool.setInitialPoolSize(2);
        pool.setMinPoolSize(2);
        pool.setMaxPoolSize(maxPool);
        pool.setValidateConnectionOnBorrow(true);
        return new CompanyContextDataSource(pool);
    }
}
