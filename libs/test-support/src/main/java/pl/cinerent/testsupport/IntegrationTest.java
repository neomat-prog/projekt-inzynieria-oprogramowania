package pl.cinerent.testsupport;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Base of the integration tests: Oracle Free with the CineRent schema and demo data installed
 * by db/install.sh, and a Kafka broker. Both containers start once per test JVM.
 */
public abstract class IntegrationTest {

    public static final String PASSWORD = "Cinerent2026!";

    protected static final OracleContainer ORACLE = new OracleContainer("gvenzl/oracle-free:23-faststart")
        .withEnv("TZ", "Europe/Warsaw")
        .withCopyFileToContainer(MountableFile.forHostPath(dbDirectory(), 0755), "/opt/cinerent/db")
        .withCopyFileToContainer(MountableFile.forHostPath(dbDirectory().resolve("docker/01_cinerent_init.sh"), 0755),
            "/container-entrypoint-initdb.d/01_cinerent_init.sh")
        .withStartupTimeout(Duration.ofMinutes(10));

    protected static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.2.2");

    static {
        Startables.deepStart(ORACLE, KAFKA).join();
    }

    @DynamicPropertySource
    protected static void containers(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", ORACLE::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "cinerent_app");
        registry.add("spring.datasource.password", () -> "App_Cinerent_2026");
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
    }

    /** db/ of the repository, found from the module directory the test runs in. */
    private static Path dbDirectory() {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            if (Files.exists(dir.resolve("db/install.sh"))) {
                return dir.resolve("db");
            }
        }
        throw new IllegalStateException("db/install.sh not found above " + Path.of("").toAbsolutePath());
    }
}
