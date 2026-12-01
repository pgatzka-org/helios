package io.github.pgatzka.helios.test.support;

import io.github.pgatzka.helios.domain.dro.ColumnInfoDRO;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import io.github.pgatzka.helios.domain.dwo.ColumnInfoDWO;
import io.github.pgatzka.helios.domain.dwo.InfoSourceDWO;
import io.github.pgatzka.helios.domain.dwo.SchemaInfoDWO;
import io.github.pgatzka.helios.domain.dwo.TableInfoDWO;
import io.github.pgatzka.helios.domain.service.ColumnInfoService;
import io.github.pgatzka.helios.domain.service.InfoSourceService;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.domain.service.TableInfoService;
import io.github.pgatzka.helios.test.configuration.TestcontainersConfiguration;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base class for tests that exercise the catalog services against a real PostgreSQL database.
 *
 * <p>No info sources are configured, so the application starts with an empty catalog and never runs the load
 * job. Every test runs in a transaction that is rolled back afterwards, which keeps the tests independent
 * although they share one application context and one database.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
public abstract class AbstractCatalogIntegrationTest {

    /** The timestamp of an earlier load run. */
    protected static final LocalDateTime PREVIOUS_RUN = LocalDateTime.of(2026, 1, 1, 12, 0);

    /** The timestamp of the load run under test. */
    protected static final LocalDateTime CURRENT_RUN = PREVIOUS_RUN.plusHours(1);

    @Autowired
    protected InfoSourceService infoSourceService;

    @Autowired
    protected SchemaInfoService schemaInfoService;

    @Autowired
    protected TableInfoService tableInfoService;

    @Autowired
    protected ColumnInfoService columnInfoService;

    protected InfoSourceDRO infoSource(String name) {
        return infoSource(name, true);
    }

    protected InfoSourceDRO infoSource(String name, boolean active) {
        return infoSourceService.upsert(new InfoSourceDWO(null, null, name, active));
    }

    protected SchemaInfoDRO schema(InfoSourceDRO infoSource, String name, LocalDateTime timestamp) {
        return schemaInfoService.upsert(new SchemaInfoDWO(null, null, name, infoSource.id(), timestamp));
    }

    protected TableInfoDRO table(SchemaInfoDRO schema, String name, LocalDateTime timestamp) {
        return tableInfoService.upsert(new TableInfoDWO(null, null, name, schema.id(), timestamp));
    }

    protected ColumnInfoDRO column(TableInfoDRO table, String name, LocalDateTime timestamp) {
        return columnInfoService.upsert(
                new ColumnInfoDWO(null, null, name, table.id(), "integer", false, 32, null, timestamp));
    }
}
