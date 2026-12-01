package io.github.pgatzka.helios.service;

import static io.github.pgatzka.helios.jooq.Tables.COLUMN_INFO;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.pgatzka.helios.domain.dro.ColumnInfoDRO;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import io.github.pgatzka.helios.test.support.AbstractCatalogIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CatalogCleanupServiceIntegrationTest extends AbstractCatalogIntegrationTest {

    @Autowired
    private CatalogCleanupService catalogCleanupService;

    private InfoSourceDRO alpha;

    private InfoSourceDRO beta;

    @BeforeEach
    void createInfoSources() {
        alpha = infoSource("alpha");
        beta = infoSource("beta");
    }

    @Test
    void removesNothingWhenTheWholeCatalogIsCurrent() {
        SchemaInfoDRO sales = schema(alpha, "sales", CURRENT_RUN);
        TableInfoDRO customer = table(sales, "customer", CURRENT_RUN);
        column(customer, "id", CURRENT_RUN);

        catalogCleanupService.removeStale(alpha.id(), CURRENT_RUN);

        assertThat(schemaInfoService.count()).isEqualTo(1);
        assertThat(tableInfoService.count()).isEqualTo(1);
        assertThat(columnInfoService.count()).isEqualTo(1);
    }

    @Test
    void removesDroppedColumnButKeepsItsTable() {
        SchemaInfoDRO sales = schema(alpha, "sales", CURRENT_RUN);
        TableInfoDRO customer = table(sales, "customer", CURRENT_RUN);
        column(customer, "id", CURRENT_RUN);
        column(customer, "dropped", PREVIOUS_RUN);

        catalogCleanupService.removeStale(alpha.id(), CURRENT_RUN);

        assertThat(columnInfoService.findAll()).extracting(ColumnInfoDRO::name).containsExactly("id");
        assertThat(tableInfoService.findAll()).extracting(TableInfoDRO::name).containsExactly("customer");
        assertThat(schemaInfoService.findAll()).extracting(SchemaInfoDRO::name).containsExactly("sales");
    }

    @Test
    void removesDroppedTableTogetherWithItsColumns() {
        SchemaInfoDRO sales = schema(alpha, "sales", CURRENT_RUN);
        TableInfoDRO customer = table(sales, "customer", CURRENT_RUN);
        column(customer, "id", CURRENT_RUN);
        TableInfoDRO dropped = table(sales, "dropped", PREVIOUS_RUN);
        column(dropped, "id", PREVIOUS_RUN);
        column(dropped, "name", PREVIOUS_RUN);

        catalogCleanupService.removeStale(alpha.id(), CURRENT_RUN);

        assertThat(tableInfoService.findAll()).extracting(TableInfoDRO::name).containsExactly("customer");
        assertThat(columnInfoService.findAll())
                .extracting(ColumnInfoDRO::tableInfoId)
                .containsExactly(customer.id());
        assertThat(schemaInfoService.findAll()).extracting(SchemaInfoDRO::name).containsExactly("sales");
    }

    @Test
    void removesDroppedSchemaTogetherWithItsTablesAndColumns() {
        SchemaInfoDRO sales = schema(alpha, "sales", CURRENT_RUN);
        TableInfoDRO customer = table(sales, "customer", CURRENT_RUN);
        column(customer, "id", CURRENT_RUN);
        SchemaInfoDRO dropped = schema(alpha, "dropped", PREVIOUS_RUN);
        TableInfoDRO droppedTable = table(dropped, "customer", PREVIOUS_RUN);
        column(droppedTable, "id", PREVIOUS_RUN);
        table(dropped, "empty", PREVIOUS_RUN);

        catalogCleanupService.removeStale(alpha.id(), CURRENT_RUN);

        assertThat(schemaInfoService.findAll()).extracting(SchemaInfoDRO::id).containsExactly(sales.id());
        assertThat(tableInfoService.findAll()).extracting(TableInfoDRO::id).containsExactly(customer.id());
        assertThat(columnInfoService.findAll())
                .extracting(ColumnInfoDRO::tableInfoId)
                .containsExactly(customer.id());
    }

    @Test
    void removesTheWholeCatalogOfAnInfoSourceThatBecameEmpty() {
        SchemaInfoDRO sales = schema(alpha, "sales", PREVIOUS_RUN);
        TableInfoDRO customer = table(sales, "customer", PREVIOUS_RUN);
        column(customer, "id", PREVIOUS_RUN);
        schema(alpha, "empty", PREVIOUS_RUN);

        catalogCleanupService.removeStale(alpha.id(), CURRENT_RUN);

        assertThat(schemaInfoService.count()).isZero();
        assertThat(tableInfoService.count()).isZero();
        assertThat(columnInfoService.count()).isZero();
        assertThat(infoSourceService.findAll()).extracting(InfoSourceDRO::name).contains("alpha");
    }

    /** One job cleans up one info source after the other; a source must never lose rows to another one's cleanup. */
    @Test
    void leavesTheCatalogOfOtherInfoSourcesAlone() {
        SchemaInfoDRO alphaSales = schema(alpha, "sales", PREVIOUS_RUN);
        column(table(alphaSales, "customer", PREVIOUS_RUN), "id", PREVIOUS_RUN);
        SchemaInfoDRO betaSales = schema(beta, "sales", PREVIOUS_RUN);
        TableInfoDRO betaCustomer = table(betaSales, "customer", PREVIOUS_RUN);
        ColumnInfoDRO betaId = column(betaCustomer, "id", PREVIOUS_RUN);

        catalogCleanupService.removeStale(alpha.id(), CURRENT_RUN);

        assertThat(schemaInfoService.findAll()).extracting(SchemaInfoDRO::id).containsExactly(betaSales.id());
        assertThat(tableInfoService.findAll()).extracting(TableInfoDRO::id).containsExactly(betaCustomer.id());
        assertThat(columnInfoService.findAll()).extracting(ColumnInfoDRO::id).containsExactly(betaId.id());
    }

    @Test
    void handlesMixedStaleAndCurrentEntriesOnEveryLevel() {
        SchemaInfoDRO sales = schema(alpha, "sales", CURRENT_RUN);
        TableInfoDRO customer = table(sales, "customer", CURRENT_RUN);
        column(customer, "id", CURRENT_RUN);
        column(customer, "legacy_code", PREVIOUS_RUN);
        TableInfoDRO invoice = table(sales, "invoice", PREVIOUS_RUN);
        column(invoice, "id", PREVIOUS_RUN);
        SchemaInfoDRO staging = schema(alpha, "staging", PREVIOUS_RUN);
        column(table(staging, "import", PREVIOUS_RUN), "payload", PREVIOUS_RUN);
        schema(alpha, "reporting", CURRENT_RUN);

        catalogCleanupService.removeStale(alpha.id(), CURRENT_RUN);

        assertThat(schemaInfoService.findAll())
                .extracting(SchemaInfoDRO::name)
                .containsExactlyInAnyOrder("sales", "reporting");
        assertThat(tableInfoService.findAll()).extracting(TableInfoDRO::name).containsExactly("customer");
        assertThat(columnInfoService.findAll()).extracting(ColumnInfoDRO::name).containsExactly("id");
    }

    @Test
    void keepsSurvivingRowsUnchanged() {
        SchemaInfoDRO sales = schema(alpha, "sales", CURRENT_RUN);
        TableInfoDRO customer = table(sales, "customer", CURRENT_RUN);
        ColumnInfoDRO id = column(customer, "id", CURRENT_RUN);
        List<SchemaInfoDRO> schemas = schemaInfoService.findAll();
        List<TableInfoDRO> tables = tableInfoService.findAll();
        List<ColumnInfoDRO> columns = columnInfoService.findAll(COLUMN_INFO.ID.eq(id.id()));
        column(customer, "dropped", PREVIOUS_RUN);

        catalogCleanupService.removeStale(alpha.id(), CURRENT_RUN);

        assertThat(schemaInfoService.findAll()).isEqualTo(schemas);
        assertThat(tableInfoService.findAll()).isEqualTo(tables);
        assertThat(columnInfoService.findAll()).isEqualTo(columns);
    }

    @Test
    void doesNothingForInfoSourceWithoutCatalog() {
        schema(beta, "sales", PREVIOUS_RUN);

        catalogCleanupService.removeStale(alpha.id(), CURRENT_RUN);

        assertThat(schemaInfoService.count()).isEqualTo(1);
    }

    @Test
    void canBeRepeatedWithTheSameTimestamp() {
        SchemaInfoDRO sales = schema(alpha, "sales", CURRENT_RUN);
        table(sales, "dropped", PREVIOUS_RUN);

        catalogCleanupService.removeStale(alpha.id(), CURRENT_RUN);
        catalogCleanupService.removeStale(alpha.id(), CURRENT_RUN);

        assertThat(schemaInfoService.count()).isEqualTo(1);
        assertThat(tableInfoService.count()).isZero();
    }
}
