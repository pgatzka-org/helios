package io.github.pgatzka.helios.test.configuration;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Configures the info sources the load job tests work with. Has to be imported together with
 * {@link TestcontainersConfiguration}.
 *
 * <p>Every active source gets a database of its own inside the PostgreSQL container that also hosts the
 * catalog, so the tests can change the structure of a source without touching the catalog or the other source.
 */
@TestConfiguration(proxyBeanMethods = false)
public class InfoSourcesTestConfiguration {

    /** Active source backed by the database {@code source_alpha}. */
    public static final String ALPHA = "alpha";

    /** Active source backed by the database {@code source_beta}. */
    public static final String BETA = "beta";

    /** Source that is configured with {@code active: false} and points to a database that does not exist. */
    public static final String GAMMA = "gamma";

    @Bean
    DynamicPropertyRegistrar infoSourceProperties(PostgreSQLContainer container) throws SQLException {
        createDatabase(container, "source_alpha");
        createDatabase(container, "source_beta");
        return registry -> {
            registerActive(registry, container, ALPHA, "source_alpha");
            registerActive(registry, container, BETA, "source_beta");
            String gamma = "helios.info-sources." + GAMMA;
            registry.add(gamma + ".config.jdbc-url", () -> "jdbc:postgresql://localhost:1/unreachable");
            registry.add(gamma + ".config.driver-class-name", () -> "org.postgresql.Driver");
            registry.add(gamma + ".active", () -> "false");
        };
    }

    private static void registerActive(
            DynamicPropertyRegistry registry, PostgreSQLContainer container, String name, String database) {
        String prefix = "helios.info-sources." + name;
        registry.add(
                prefix + ".config.jdbc-url",
                () -> "jdbc:postgresql://" + container.getHost() + ":"
                        + container.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT) + "/" + database);
        registry.add(prefix + ".config.username", container::getUsername);
        registry.add(prefix + ".config.password", container::getPassword);
        registry.add(prefix + ".config.driver-class-name", () -> "org.postgresql.Driver");
        registry.add(prefix + ".config.maximum-pool-size", () -> "2");
        registry.add(prefix + ".active", () -> "true");
    }

    private static void createDatabase(PostgreSQLContainer container, String name) throws SQLException {
        try (Connection connection = container.createConnection("");
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
        }
    }
}
