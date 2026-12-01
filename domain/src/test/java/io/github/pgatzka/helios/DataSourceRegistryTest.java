package io.github.pgatzka.helios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.github.pgatzka.helios.properties.HeliosProperties;
import io.github.pgatzka.helios.properties.InfoSourceProperties;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class DataSourceRegistryTest {

    private final HeliosProperties properties = new HeliosProperties();

    private DataSourceRegistry registry;

    @AfterEach
    void closePools() throws Exception {
        if (registry != null) {
            registry.destroy();
        }
    }

    @Test
    void createsDataSourceForActiveInfoSource() {
        properties
                .getInfoSources()
                .put("alpha", new InfoSourceProperties(offlineConfig("alpha"), true, Duration.ofHours(1)));
        registry = new DataSourceRegistry(properties);

        HikariDataSource dataSource = registry.get("alpha");

        assertThat(dataSource.getJdbcUrl()).isEqualTo("jdbc:postgresql://localhost:1/alpha");
        assertThat(dataSource.getDriverClassName()).isEqualTo("org.postgresql.Driver");
        assertThat(dataSource.isClosed()).isFalse();
    }

    @Test
    void returnsTheSameDataSourceOnEveryLookup() {
        properties
                .getInfoSources()
                .put("alpha", new InfoSourceProperties(offlineConfig("alpha"), true, Duration.ofHours(1)));
        registry = new DataSourceRegistry(properties);

        assertThat(registry.get("alpha")).isSameAs(registry.get("alpha"));
    }

    @Test
    void keepsDataSourcesOfDifferentInfoSourcesApart() {
        properties
                .getInfoSources()
                .put("alpha", new InfoSourceProperties(offlineConfig("alpha"), true, Duration.ofHours(1)));
        properties
                .getInfoSources()
                .put("beta", new InfoSourceProperties(offlineConfig("beta"), true, Duration.ofHours(1)));
        registry = new DataSourceRegistry(properties);

        assertThat(registry.get("alpha")).isNotSameAs(registry.get("beta"));
        assertThat(registry.get("alpha").getJdbcUrl()).endsWith("/alpha");
        assertThat(registry.get("beta").getJdbcUrl()).endsWith("/beta");
    }

    @Test
    void doesNotCreateDataSourceForInactiveInfoSource() {
        properties
                .getInfoSources()
                .put("alpha", new InfoSourceProperties(offlineConfig("alpha"), true, Duration.ofHours(1)));
        properties
                .getInfoSources()
                .put("gamma", new InfoSourceProperties(offlineConfig("gamma"), false, Duration.ofHours(1)));
        registry = new DataSourceRegistry(properties);

        assertThatIllegalStateException()
                .isThrownBy(() -> registry.get("gamma"))
                .withMessage("Missing configuration for info source 'gamma'");
    }

    /** The config of an inactive source must never be touched, so an unusable one is fine. */
    @Test
    void ignoresConfigOfInactiveInfoSource() {
        properties.getInfoSources().put("gamma", new InfoSourceProperties(null, false, Duration.ofHours(1)));

        registry = new DataSourceRegistry(properties);

        assertThatIllegalStateException().isThrownBy(() -> registry.get("gamma"));
    }

    @Test
    void rejectsUnknownInfoSource() {
        registry = new DataSourceRegistry(properties);

        assertThatIllegalStateException()
                .isThrownBy(() -> registry.get("unknown"))
                .withMessage("Missing configuration for info source 'unknown'");
    }

    @Test
    void lookupIsCaseSensitive() {
        properties
                .getInfoSources()
                .put("alpha", new InfoSourceProperties(offlineConfig("alpha"), true, Duration.ofHours(1)));
        registry = new DataSourceRegistry(properties);

        assertThatIllegalStateException().isThrownBy(() -> registry.get("ALPHA"));
    }

    @Test
    void destroyClosesAllDataSources() throws Exception {
        properties
                .getInfoSources()
                .put("alpha", new InfoSourceProperties(offlineConfig("alpha"), true, Duration.ofHours(1)));
        properties
                .getInfoSources()
                .put("beta", new InfoSourceProperties(offlineConfig("beta"), true, Duration.ofHours(1)));
        registry = new DataSourceRegistry(properties);
        HikariDataSource alpha = registry.get("alpha");
        HikariDataSource beta = registry.get("beta");

        registry.destroy();

        assertThat(alpha.isClosed()).isTrue();
        assertThat(beta.isClosed()).isTrue();
    }

    @Test
    void destroyWithoutDataSourcesDoesNothing() throws Exception {
        registry = new DataSourceRegistry(properties);

        registry.destroy();

        assertThatIllegalStateException().isThrownBy(() -> registry.get("alpha"));
    }

    /**
     * A pool that starts without a reachable database: a negative initialization fail timeout skips the
     * connection attempt on startup and a minimum idle of zero keeps the pool from connecting in the background.
     */
    private static HikariConfig offlineConfig(String database) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:postgresql://localhost:1/" + database);
        config.setDriverClassName("org.postgresql.Driver");
        config.setUsername("helios");
        config.setPassword("helios");
        config.setInitializationFailTimeout(-1);
        config.setMinimumIdle(0);
        return config;
    }
}
