package io.github.pgatzka.helios.domain.service;

import static io.github.pgatzka.helios.jooq.Tables.TABLE_INFO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import io.github.pgatzka.helios.domain.dwo.TableInfoDWO;
import io.github.pgatzka.helios.exception.DomainException;
import io.github.pgatzka.helios.test.support.AbstractCatalogIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

class TableInfoServiceIntegrationTest extends AbstractCatalogIntegrationTest {

    private InfoSourceDRO alpha;

    private InfoSourceDRO beta;

    private SchemaInfoDRO sales;

    private SchemaInfoDRO archive;

    private SchemaInfoDRO betaSales;

    @BeforeEach
    void createSchemas() {
        alpha = infoSource("alpha");
        beta = infoSource("beta");
        sales = schema(alpha, "sales", CURRENT_RUN);
        archive = schema(alpha, "archive", CURRENT_RUN);
        betaSales = schema(beta, "sales", CURRENT_RUN);
    }

    @Nested
    class Create {

        @Test
        void persistsAllValues() {
            TableInfoDRO created =
                    tableInfoService.upsert(new TableInfoDWO(null, null, "customer", sales.id(), PREVIOUS_RUN));

            TableInfoDRO stored =
                    tableInfoService.find(TABLE_INFO.ID.eq(created.id())).orElseThrow();
            assertThat(stored.id()).isPositive();
            assertThat(stored.key()).isNotNull();
            assertThat(stored.key().version()).isEqualTo(7);
            assertThat(stored.name()).isEqualTo("customer");
            assertThat(stored.schemaInfoId()).isEqualTo(sales.id());
            assertThat(stored.timestamp()).isEqualTo(PREVIOUS_RUN);
        }

        /** The generated key is left out here, see {@code InfoSourceServiceIntegrationTest.Create#returnsTheGeneratedKey}. */
        @Test
        void returnsWhatWasStored() {
            TableInfoDRO created = table(sales, "customer", PREVIOUS_RUN);

            assertThat(created)
                    .usingRecursiveComparison()
                    .ignoringFields("key")
                    .isEqualTo(tableInfoService
                            .find(TABLE_INFO.ID.eq(created.id()))
                            .orElseThrow());
        }

        @Test
        void rejectsDuplicateNameWithinOneSchema() {
            table(sales, "customer", PREVIOUS_RUN);

            assertThatThrownBy(() -> table(sales, "customer", CURRENT_RUN))
                    .isInstanceOf(DuplicateKeyException.class)
                    .hasMessageContaining("uk_table_info__schema_info_id__name");
        }

        @Test
        void allowsTheSameNameInDifferentSchemas() {
            TableInfoDRO inSales = table(sales, "customer", PREVIOUS_RUN);
            TableInfoDRO inArchive = table(archive, "customer", PREVIOUS_RUN);
            TableInfoDRO inBeta = table(betaSales, "customer", PREVIOUS_RUN);

            assertThat(tableInfoService.count(TABLE_INFO.NAME.eq("customer"))).isEqualTo(3);
            assertThat(inSales.id()).isNotEqualTo(inArchive.id()).isNotEqualTo(inBeta.id());
        }

        @Test
        void rejectsUnknownSchema() {
            assertThatThrownBy(() -> tableInfoService.upsert(
                            new TableInfoDWO(null, null, "customer", 987_654_321L, PREVIOUS_RUN)))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("fk_table_info__schema_info_id");
        }
    }

    @Nested
    class Update {

        @Test
        void changesTimestamp() {
            TableInfoDRO customer = table(sales, "customer", PREVIOUS_RUN);

            TableInfoDRO updated = tableInfoService.upsert(TableInfoDWO.update(customer, CURRENT_RUN));

            assertThat(updated.timestamp()).isEqualTo(CURRENT_RUN);
            assertThat(tableInfoService.find(TABLE_INFO.ID.eq(customer.id())))
                    .get()
                    .extracting(TableInfoDRO::timestamp)
                    .isEqualTo(CURRENT_RUN);
        }

        @Test
        void keepsIdentityAndCreatesNoSecondRow() {
            TableInfoDRO customer = table(sales, "customer", PREVIOUS_RUN);
            UUID key = tableInfoService
                    .find(TABLE_INFO.ID.eq(customer.id()))
                    .orElseThrow()
                    .key();

            TableInfoDRO updated = tableInfoService.upsert(TableInfoDWO.update(customer, CURRENT_RUN));

            assertThat(updated.id()).isEqualTo(customer.id());
            assertThat(updated.key()).isEqualTo(key);
            assertThat(tableInfoService.count()).isEqualTo(1);
        }

        /** A table can neither be renamed nor moved to another schema through an update. */
        @Test
        void ignoresNameSchemaAndKeyOfTheWriteObject() {
            TableInfoDRO customer = table(sales, "customer", PREVIOUS_RUN);
            UUID key = tableInfoService
                    .find(TABLE_INFO.ID.eq(customer.id()))
                    .orElseThrow()
                    .key();

            tableInfoService.upsert(
                    new TableInfoDWO(customer.id(), UUID.randomUUID(), "renamed", archive.id(), CURRENT_RUN));

            assertThat(tableInfoService.find(TABLE_INFO.ID.eq(customer.id())))
                    .contains(new TableInfoDRO(customer.id(), key, "customer", sales.id(), CURRENT_RUN));
        }

        @Test
        void leavesOtherTablesUntouched() {
            TableInfoDRO customer = table(sales, "customer", PREVIOUS_RUN);
            TableInfoDRO invoice = table(sales, "invoice", PREVIOUS_RUN);

            tableInfoService.upsert(TableInfoDWO.update(customer, CURRENT_RUN));

            assertThat(tableInfoService.find(TABLE_INFO.ID.eq(invoice.id())))
                    .get()
                    .extracting(TableInfoDRO::timestamp)
                    .isEqualTo(PREVIOUS_RUN);
        }

        @Test
        void failsForUnknownId() {
            assertThatThrownBy(() -> tableInfoService.upsert(
                            new TableInfoDWO(987_654_321L, null, "customer", sales.id(), CURRENT_RUN)))
                    .isInstanceOf(DomainException.class)
                    .hasMessage("Could not find record with id 987654321 on table table_info");
        }
    }

    @Nested
    class FindBySchemaInfoIdAndName {

        @Test
        void findsTableOfTheGivenSchema() {
            TableInfoDRO inSales = table(sales, "customer", PREVIOUS_RUN);
            TableInfoDRO inArchive = table(archive, "customer", PREVIOUS_RUN);

            assertThat(tableInfoService.findBySchemaInfoIdAndName(sales.id(), "customer"))
                    .get()
                    .extracting(TableInfoDRO::id)
                    .isEqualTo(inSales.id());
            assertThat(tableInfoService.findBySchemaInfoIdAndName(archive.id(), "customer"))
                    .get()
                    .extracting(TableInfoDRO::id)
                    .isEqualTo(inArchive.id());
        }

        @Test
        void returnsEmptyForUnknownName() {
            table(sales, "customer", PREVIOUS_RUN);

            assertThat(tableInfoService.findBySchemaInfoIdAndName(sales.id(), "invoice"))
                    .isEmpty();
        }

        @Test
        void returnsEmptyWhenTheTableBelongsToAnotherSchema() {
            table(sales, "customer", PREVIOUS_RUN);

            assertThat(tableInfoService.findBySchemaInfoIdAndName(archive.id(), "customer"))
                    .isEmpty();
        }

        @Test
        void matchesNameCaseSensitively() {
            table(sales, "customer", PREVIOUS_RUN);

            assertThat(tableInfoService.findBySchemaInfoIdAndName(sales.id(), "Customer"))
                    .isEmpty();
        }
    }

    @Nested
    class DeleteStale {

        @Test
        void deletesTablesOlderThanTheTimestamp() {
            table(sales, "dropped", PREVIOUS_RUN);
            table(sales, "current", CURRENT_RUN);

            int deleted = tableInfoService.deleteStale(alpha.id(), CURRENT_RUN);

            assertThat(deleted).isEqualTo(1);
            assertThat(tableInfoService.findAll())
                    .extracting(TableInfoDRO::name)
                    .containsExactly("current");
        }

        @Test
        void keepsTablesWithExactlyTheTimestamp() {
            table(sales, "current", CURRENT_RUN);

            assertThat(tableInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isZero();
            assertThat(tableInfoService.count()).isEqualTo(1);
        }

        @Test
        void keepsTablesNewerThanTheTimestamp() {
            table(sales, "newer", CURRENT_RUN.plusMinutes(1));

            assertThat(tableInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isZero();
        }

        @Test
        void deletesStaleTablesInEverySchemaOfTheInfoSource() {
            table(sales, "customer", PREVIOUS_RUN);
            table(archive, "customer", PREVIOUS_RUN);
            table(archive, "current", CURRENT_RUN);

            int deleted = tableInfoService.deleteStale(alpha.id(), CURRENT_RUN);

            assertThat(deleted).isEqualTo(2);
            assertThat(tableInfoService.findAll())
                    .extracting(TableInfoDRO::name)
                    .containsExactly("current");
        }

        @Test
        void leavesStaleTablesOfOtherInfoSourcesAlone() {
            table(sales, "customer", PREVIOUS_RUN);
            TableInfoDRO inBeta = table(betaSales, "customer", PREVIOUS_RUN);

            int deleted = tableInfoService.deleteStale(alpha.id(), CURRENT_RUN);

            assertThat(deleted).isEqualTo(1);
            assertThat(tableInfoService.findAll()).extracting(TableInfoDRO::id).containsExactly(inBeta.id());
        }

        /** Staleness is decided per table; a current schema does not protect a table that is gone. */
        @Test
        void deletesStaleTableOfCurrentSchema() {
            table(sales, "dropped", PREVIOUS_RUN);

            assertThat(tableInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isEqualTo(1);
            assertThat(schemaInfoService.findByInfoSourceIdAndName(alpha.id(), "sales"))
                    .isPresent();
        }

        @Test
        void returnsZeroWithoutTables() {
            assertThat(tableInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isZero();
        }

        @Test
        void returnsZeroForUnknownInfoSource() {
            table(sales, "customer", PREVIOUS_RUN);

            assertThat(tableInfoService.deleteStale(987_654_321L, CURRENT_RUN)).isZero();
            assertThat(tableInfoService.count()).isEqualTo(1);
        }

        /** This is why the cleanup has to delete stale columns before stale tables. */
        @Test
        void failsWhileTheTableStillHasColumns() {
            TableInfoDRO customer = table(sales, "customer", PREVIOUS_RUN);
            column(customer, "id", PREVIOUS_RUN);

            assertThatThrownBy(() -> tableInfoService.deleteStale(alpha.id(), CURRENT_RUN))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("fk_column_info__table_info_id");
        }
    }
}
