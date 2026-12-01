package io.github.pgatzka.helios.domain.service;

import static io.github.pgatzka.helios.jooq.Tables.COLUMN_INFO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.pgatzka.helios.domain.dro.ColumnInfoDRO;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import io.github.pgatzka.helios.domain.dwo.ColumnInfoDWO;
import io.github.pgatzka.helios.exception.DomainException;
import io.github.pgatzka.helios.test.support.AbstractCatalogIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

class ColumnInfoServiceIntegrationTest extends AbstractCatalogIntegrationTest {

    private InfoSourceDRO alpha;

    private TableInfoDRO customer;

    private TableInfoDRO invoice;

    private TableInfoDRO archivedCustomer;

    private TableInfoDRO betaCustomer;

    @BeforeEach
    void createTables() {
        alpha = infoSource("alpha");
        InfoSourceDRO beta = infoSource("beta");
        SchemaInfoDRO sales = schema(alpha, "sales", CURRENT_RUN);
        SchemaInfoDRO archive = schema(alpha, "archive", CURRENT_RUN);
        SchemaInfoDRO betaSales = schema(beta, "sales", CURRENT_RUN);
        customer = table(sales, "customer", CURRENT_RUN);
        invoice = table(sales, "invoice", CURRENT_RUN);
        archivedCustomer = table(archive, "customer", CURRENT_RUN);
        betaCustomer = table(betaSales, "customer", CURRENT_RUN);
    }

    @Nested
    class Create {

        @Test
        void persistsAllValues() {
            ColumnInfoDRO created = columnInfoService.upsert(
                    new ColumnInfoDWO(null, null, "balance", customer.id(), "numeric", true, 12, null, PREVIOUS_RUN));

            ColumnInfoDRO stored = stored(created);
            assertThat(stored.id()).isPositive();
            assertThat(stored.key()).isNotNull();
            assertThat(stored.key().version()).isEqualTo(7);
            assertThat(stored.name()).isEqualTo("balance");
            assertThat(stored.tableInfoId()).isEqualTo(customer.id());
            assertThat(stored.type()).isEqualTo("numeric");
            assertThat(stored.nullable()).isTrue();
            assertThat(stored.precision()).isEqualTo(12);
            assertThat(stored.length()).isNull();
            assertThat(stored.timestamp()).isEqualTo(PREVIOUS_RUN);
        }

        @Test
        void persistsLengthWithoutPrecision() {
            ColumnInfoDRO created = columnInfoService.upsert(new ColumnInfoDWO(
                    null, null, "email", customer.id(), "character varying", false, null, 255, PREVIOUS_RUN));

            ColumnInfoDRO stored = stored(created);
            assertThat(stored.nullable()).isFalse();
            assertThat(stored.precision()).isNull();
            assertThat(stored.length()).isEqualTo(255);
        }

        @Test
        void persistsColumnWithoutPrecisionAndLength() {
            ColumnInfoDRO created = columnInfoService.upsert(
                    new ColumnInfoDWO(null, null, "note", customer.id(), "text", true, null, null, PREVIOUS_RUN));

            ColumnInfoDRO stored = stored(created);
            assertThat(stored.precision()).isNull();
            assertThat(stored.length()).isNull();
        }

        /** The generated key is left out here, see {@code InfoSourceServiceIntegrationTest.Create#returnsTheGeneratedKey}. */
        @Test
        void returnsWhatWasStored() {
            ColumnInfoDRO created = column(customer, "id", PREVIOUS_RUN);

            assertThat(created).usingRecursiveComparison().ignoringFields("key").isEqualTo(stored(created));
        }

        @Test
        void rejectsDuplicateNameWithinOneTable() {
            column(customer, "id", PREVIOUS_RUN);

            assertThatThrownBy(() -> column(customer, "id", CURRENT_RUN))
                    .isInstanceOf(DuplicateKeyException.class)
                    .hasMessageContaining("uk_column_info__table_info_id__name");
        }

        @Test
        void allowsTheSameNameInDifferentTables() {
            column(customer, "id", PREVIOUS_RUN);
            column(invoice, "id", PREVIOUS_RUN);
            column(archivedCustomer, "id", PREVIOUS_RUN);
            column(betaCustomer, "id", PREVIOUS_RUN);

            assertThat(columnInfoService.count(COLUMN_INFO.NAME.eq("id"))).isEqualTo(4);
        }

        @Test
        void rejectsUnknownTable() {
            assertThatThrownBy(() -> columnInfoService.upsert(
                            new ColumnInfoDWO(null, null, "id", 987_654_321L, "bigint", false, 64, null, PREVIOUS_RUN)))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("fk_column_info__table_info_id");
        }
    }

    @Nested
    class Update {

        @Test
        void changesTypeNullabilityPrecisionLengthAndTimestamp() {
            ColumnInfoDRO column = columnInfoService.upsert(
                    new ColumnInfoDWO(null, null, "code", customer.id(), "integer", false, 32, null, PREVIOUS_RUN));

            ColumnInfoDRO updated = columnInfoService.upsert(
                    ColumnInfoDWO.update(column, "character varying", true, null, 40, CURRENT_RUN));

            ColumnInfoDRO stored = stored(column);
            assertThat(stored.type()).isEqualTo("character varying");
            assertThat(stored.nullable()).isTrue();
            assertThat(stored.precision()).isNull();
            assertThat(stored.length()).isEqualTo(40);
            assertThat(stored.timestamp()).isEqualTo(CURRENT_RUN);
            assertThat(updated).isEqualTo(stored);
        }

        @Test
        void clearsPrecisionAndLength() {
            ColumnInfoDRO column = columnInfoService.upsert(new ColumnInfoDWO(
                    null, null, "note", customer.id(), "character varying", false, 5, 80, PREVIOUS_RUN));

            columnInfoService.upsert(ColumnInfoDWO.update(column, "text", false, null, null, CURRENT_RUN));

            ColumnInfoDRO stored = stored(column);
            assertThat(stored.precision()).isNull();
            assertThat(stored.length()).isNull();
        }

        @Test
        void keepsIdentityAndCreatesNoSecondRow() {
            ColumnInfoDRO column = column(customer, "id", PREVIOUS_RUN);
            UUID key = stored(column).key();

            ColumnInfoDRO updated =
                    columnInfoService.upsert(ColumnInfoDWO.update(column, "bigint", false, 64, null, CURRENT_RUN));

            assertThat(updated.id()).isEqualTo(column.id());
            assertThat(updated.key()).isEqualTo(key);
            assertThat(columnInfoService.count()).isEqualTo(1);
        }

        /** A column can neither be renamed nor moved to another table through an update. */
        @Test
        void ignoresNameTableAndKeyOfTheWriteObject() {
            ColumnInfoDRO column = column(customer, "id", PREVIOUS_RUN);
            UUID key = stored(column).key();

            columnInfoService.upsert(new ColumnInfoDWO(
                    column.id(), UUID.randomUUID(), "renamed", invoice.id(), "bigint", false, 64, null, CURRENT_RUN));

            assertThat(stored(column))
                    .isEqualTo(new ColumnInfoDRO(
                            column.id(), key, "id", customer.id(), "bigint", false, 64, null, CURRENT_RUN));
        }

        @Test
        void leavesOtherColumnsUntouched() {
            ColumnInfoDRO id = column(customer, "id", PREVIOUS_RUN);
            ColumnInfoDRO name = stored(column(customer, "name", PREVIOUS_RUN));

            columnInfoService.upsert(ColumnInfoDWO.update(id, "bigint", true, 64, null, CURRENT_RUN));

            assertThat(stored(name)).isEqualTo(name);
        }

        @Test
        void failsForUnknownId() {
            assertThatThrownBy(() -> columnInfoService.upsert(new ColumnInfoDWO(
                            987_654_321L, null, "id", customer.id(), "bigint", false, 64, null, CURRENT_RUN)))
                    .isInstanceOf(DomainException.class)
                    .hasMessage("Could not find record with id 987654321 on table column_info");
        }
    }

    @Nested
    class FindByTableInfoIdAndName {

        @Test
        void findsColumnOfTheGivenTable() {
            ColumnInfoDRO inCustomer = column(customer, "id", PREVIOUS_RUN);
            ColumnInfoDRO inInvoice = column(invoice, "id", PREVIOUS_RUN);

            assertThat(columnInfoService.findByTableInfoIdAndName(customer.id(), "id"))
                    .get()
                    .extracting(ColumnInfoDRO::id)
                    .isEqualTo(inCustomer.id());
            assertThat(columnInfoService.findByTableInfoIdAndName(invoice.id(), "id"))
                    .get()
                    .extracting(ColumnInfoDRO::id)
                    .isEqualTo(inInvoice.id());
        }

        @Test
        void returnsEmptyForUnknownName() {
            column(customer, "id", PREVIOUS_RUN);

            assertThat(columnInfoService.findByTableInfoIdAndName(customer.id(), "name"))
                    .isEmpty();
        }

        @Test
        void returnsEmptyWhenTheColumnBelongsToAnotherTable() {
            column(customer, "id", PREVIOUS_RUN);

            assertThat(columnInfoService.findByTableInfoIdAndName(invoice.id(), "id"))
                    .isEmpty();
        }

        @Test
        void matchesNameCaseSensitively() {
            column(customer, "id", PREVIOUS_RUN);

            assertThat(columnInfoService.findByTableInfoIdAndName(customer.id(), "ID"))
                    .isEmpty();
        }
    }

    @Nested
    class DeleteStale {

        @Test
        void deletesColumnsOlderThanTheTimestamp() {
            column(customer, "dropped", PREVIOUS_RUN);
            column(customer, "current", CURRENT_RUN);

            int deleted = columnInfoService.deleteStale(alpha.id(), CURRENT_RUN);

            assertThat(deleted).isEqualTo(1);
            assertThat(columnInfoService.findAll())
                    .extracting(ColumnInfoDRO::name)
                    .containsExactly("current");
        }

        @Test
        void keepsColumnsWithExactlyTheTimestamp() {
            column(customer, "current", CURRENT_RUN);

            assertThat(columnInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isZero();
            assertThat(columnInfoService.count()).isEqualTo(1);
        }

        @Test
        void keepsColumnsNewerThanTheTimestamp() {
            column(customer, "newer", CURRENT_RUN.plusMinutes(1));

            assertThat(columnInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isZero();
        }

        @Test
        void deletesStaleColumnsInEveryTableAndSchemaOfTheInfoSource() {
            column(customer, "dropped", PREVIOUS_RUN);
            column(invoice, "dropped", PREVIOUS_RUN);
            column(archivedCustomer, "dropped", PREVIOUS_RUN);
            column(archivedCustomer, "current", CURRENT_RUN);

            int deleted = columnInfoService.deleteStale(alpha.id(), CURRENT_RUN);

            assertThat(deleted).isEqualTo(3);
            assertThat(columnInfoService.findAll())
                    .extracting(ColumnInfoDRO::name)
                    .containsExactly("current");
        }

        @Test
        void leavesStaleColumnsOfOtherInfoSourcesAlone() {
            column(customer, "id", PREVIOUS_RUN);
            ColumnInfoDRO inBeta = column(betaCustomer, "id", PREVIOUS_RUN);

            int deleted = columnInfoService.deleteStale(alpha.id(), CURRENT_RUN);

            assertThat(deleted).isEqualTo(1);
            assertThat(columnInfoService.findAll())
                    .extracting(ColumnInfoDRO::id)
                    .containsExactly(inBeta.id());
        }

        /** Staleness is decided per column; a current table does not protect a column that is gone. */
        @Test
        void deletesStaleColumnOfCurrentTable() {
            column(customer, "dropped", PREVIOUS_RUN);

            assertThat(columnInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isEqualTo(1);
            assertThat(tableInfoService.findBySchemaInfoIdAndName(customer.schemaInfoId(), "customer"))
                    .isPresent();
        }

        @Test
        void returnsZeroWithoutColumns() {
            assertThat(columnInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isZero();
        }

        @Test
        void returnsZeroForUnknownInfoSource() {
            column(customer, "id", PREVIOUS_RUN);

            assertThat(columnInfoService.deleteStale(987_654_321L, CURRENT_RUN)).isZero();
            assertThat(columnInfoService.count()).isEqualTo(1);
        }
    }

    private ColumnInfoDRO stored(ColumnInfoDRO column) {
        return columnInfoService.find(COLUMN_INFO.ID.eq(column.id())).orElseThrow();
    }
}
