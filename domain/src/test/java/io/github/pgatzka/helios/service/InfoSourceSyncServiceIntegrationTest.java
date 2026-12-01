package io.github.pgatzka.helios.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.properties.HeliosProperties;
import io.github.pgatzka.helios.properties.InfoSourceProperties;
import io.github.pgatzka.helios.test.support.AbstractCatalogIntegrationTest;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Runs the sync against the real database. The service under test is built by hand so that every test can bring
 * its own configuration; the application context itself is started without any info sources.
 */
class InfoSourceSyncServiceIntegrationTest extends AbstractCatalogIntegrationTest {

    private final HeliosProperties properties = new HeliosProperties();

    @Test
    void createsConfiguredInfoSources() {
        configure("alpha", true);
        configure("beta", true);
        configure("gamma", false);

        sync();

        assertThat(infoSourceService.findAll())
                .extracting(InfoSourceDRO::name, InfoSourceDRO::active)
                .containsExactlyInAnyOrder(tuple("alpha", true), tuple("beta", true), tuple("gamma", false));
    }

    @Test
    void repeatedSyncChangesNothing() {
        configure("alpha", true);
        configure("gamma", false);
        sync();
        List<InfoSourceDRO> afterFirstSync = infoSourceService.findAll();

        sync();

        assertThat(infoSourceService.findAll()).containsExactlyInAnyOrderElementsOf(afterFirstSync);
    }

    @Test
    void switchesExistingInfoSourcesToTheConfiguredState() {
        InfoSourceDRO turnsInactive = infoSource("turns-inactive", true);
        InfoSourceDRO turnsActive = infoSource("turns-active", false);
        configure("turns-inactive", false);
        configure("turns-active", true);

        sync();

        assertThat(infoSourceService.findAll())
                .extracting(InfoSourceDRO::id, InfoSourceDRO::name, InfoSourceDRO::active)
                .containsExactlyInAnyOrder(
                        tuple(turnsInactive.id(), "turns-inactive", false),
                        tuple(turnsActive.id(), "turns-active", true));
    }

    /** A source that disappears from the configuration is kept, together with its catalog, but switched off. */
    @Test
    void deactivatesInfoSourceThatIsNoLongerConfiguredWithoutDeletingIt() {
        InfoSourceDRO legacy = infoSource("legacy", true);
        column(table(schema(legacy, "sales", PREVIOUS_RUN), "customer", PREVIOUS_RUN), "id", PREVIOUS_RUN);
        configure("alpha", true);

        sync();

        assertThat(infoSourceService.findAll())
                .extracting(InfoSourceDRO::name, InfoSourceDRO::active)
                .containsExactlyInAnyOrder(tuple("legacy", false), tuple("alpha", true));
        assertThat(schemaInfoService.count()).isEqualTo(1);
        assertThat(tableInfoService.count()).isEqualTo(1);
        assertThat(columnInfoService.count()).isEqualTo(1);
    }

    @Test
    void reactivatesInfoSourceThatReturnsToTheConfiguration() {
        InfoSourceDRO legacy = infoSource("legacy", false);
        configure("legacy", true);

        sync();

        assertThat(infoSourceService.findAllActive())
                .extracting(InfoSourceDRO::id)
                .containsExactly(legacy.id());
    }

    @Test
    void deactivatesEverythingWhenNothingIsConfigured() {
        infoSource("alpha", true);
        infoSource("beta", true);

        sync();

        assertThat(infoSourceService.count()).isEqualTo(2);
        assertThat(infoSourceService.findAllActive()).isEmpty();
    }

    private void configure(String name, boolean active) {
        properties.getInfoSources().put(name, new InfoSourceProperties(null, active, Duration.ofHours(1)));
    }

    private void sync() {
        new InfoSourceSyncService(properties, infoSourceService).sync();
    }
}
