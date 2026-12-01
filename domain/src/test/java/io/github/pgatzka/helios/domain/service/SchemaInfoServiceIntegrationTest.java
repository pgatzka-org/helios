package io.github.pgatzka.helios.domain.service;

import static io.github.pgatzka.helios.jooq.Tables.SCHEMA_INFO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dwo.SchemaInfoDWO;
import io.github.pgatzka.helios.exception.DomainException;
import io.github.pgatzka.helios.test.support.AbstractCatalogIntegrationTest;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

class SchemaInfoServiceIntegrationTest extends AbstractCatalogIntegrationTest {

    private InfoSourceDRO alpha;

    private InfoSourceDRO beta;

    @BeforeEach
    void createInfoSources() {
        alpha = infoSource("alpha");
        beta = infoSource("beta");
    }

    @Nested
    class Create {

        @Test
        void persistsAllValues() {
            SchemaInfoDRO created =
                    schemaInfoService.upsert(new SchemaInfoDWO(null, null, "sales", alpha.id(), PREVIOUS_RUN));

            SchemaInfoDRO stored =
                    schemaInfoService.find(SCHEMA_INFO.ID.eq(created.id())).orElseThrow();
            assertThat(stored.id()).isPositive();
            assertThat(stored.key()).isNotNull();
            assertThat(stored.key().version()).isEqualTo(7);
            assertThat(stored.name()).isEqualTo("sales");
            assertThat(stored.infoSourceId()).isEqualTo(alpha.id());
            assertThat(stored.timestamp()).isEqualTo(PREVIOUS_RUN);
        }

        /** The generated key is left out here, see {@code InfoSourceServiceIntegrationTest.Create#returnsTheGeneratedKey}. */
        @Test
        void returnsWhatWasStored() {
            SchemaInfoDRO created = schema(alpha, "sales", PREVIOUS_RUN);

            assertThat(created)
                    .usingRecursiveComparison()
                    .ignoringFields("key")
                    .isEqualTo(schemaInfoService
                            .find(SCHEMA_INFO.ID.eq(created.id()))
                            .orElseThrow());
        }

        /** The load job stamps rows with microsecond precision and compares them again during the cleanup. */
        @Test
        void keepsTimestampWithMicrosecondPrecision() {
            LocalDateTime precise = LocalDateTime.of(2026, 3, 4, 5, 6, 7, 123_456_000);

            SchemaInfoDRO created = schema(alpha, "sales", precise);

            assertThat(schemaInfoService.find(SCHEMA_INFO.ID.eq(created.id())))
                    .get()
                    .extracting(SchemaInfoDRO::timestamp)
                    .isEqualTo(precise);
        }

        @Test
        void rejectsDuplicateNameWithinOneInfoSource() {
            schema(alpha, "sales", PREVIOUS_RUN);

            assertThatThrownBy(() -> schema(alpha, "sales", CURRENT_RUN))
                    .isInstanceOf(DuplicateKeyException.class)
                    .hasMessageContaining("uk_schema_info__info_source_id__name");
        }

        @Test
        void allowsTheSameNameInDifferentInfoSources() {
            SchemaInfoDRO inAlpha = schema(alpha, "sales", PREVIOUS_RUN);
            SchemaInfoDRO inBeta = schema(beta, "sales", PREVIOUS_RUN);

            assertThat(inAlpha.id()).isNotEqualTo(inBeta.id());
            assertThat(schemaInfoService.count(SCHEMA_INFO.NAME.eq("sales"))).isEqualTo(2);
        }

        @Test
        void rejectsUnknownInfoSource() {
            assertThatThrownBy(() -> schemaInfoService.upsert(
                            new SchemaInfoDWO(null, null, "sales", 987_654_321L, PREVIOUS_RUN)))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("fk_schema_info__info_source_id");
        }
    }

    @Nested
    class Update {

        @Test
        void changesTimestamp() {
            SchemaInfoDRO sales = schema(alpha, "sales", PREVIOUS_RUN);

            SchemaInfoDRO updated = schemaInfoService.upsert(SchemaInfoDWO.update(sales, CURRENT_RUN));

            assertThat(updated.timestamp()).isEqualTo(CURRENT_RUN);
            assertThat(schemaInfoService.find(SCHEMA_INFO.ID.eq(sales.id())))
                    .get()
                    .extracting(SchemaInfoDRO::timestamp)
                    .isEqualTo(CURRENT_RUN);
        }

        @Test
        void keepsIdentityAndCreatesNoSecondRow() {
            SchemaInfoDRO sales = schema(alpha, "sales", PREVIOUS_RUN);
            UUID key = schemaInfoService
                    .find(SCHEMA_INFO.ID.eq(sales.id()))
                    .orElseThrow()
                    .key();

            SchemaInfoDRO updated = schemaInfoService.upsert(SchemaInfoDWO.update(sales, CURRENT_RUN));

            assertThat(updated.id()).isEqualTo(sales.id());
            assertThat(updated.key()).isEqualTo(key);
            assertThat(schemaInfoService.count()).isEqualTo(1);
        }

        /** A schema can neither be renamed nor moved to another info source through an update. */
        @Test
        void ignoresNameInfoSourceAndKeyOfTheWriteObject() {
            SchemaInfoDRO sales = schema(alpha, "sales", PREVIOUS_RUN);
            UUID key = schemaInfoService
                    .find(SCHEMA_INFO.ID.eq(sales.id()))
                    .orElseThrow()
                    .key();

            schemaInfoService.upsert(
                    new SchemaInfoDWO(sales.id(), UUID.randomUUID(), "renamed", beta.id(), CURRENT_RUN));

            assertThat(schemaInfoService.find(SCHEMA_INFO.ID.eq(sales.id())))
                    .contains(new SchemaInfoDRO(sales.id(), key, "sales", alpha.id(), CURRENT_RUN));
        }

        @Test
        void leavesOtherSchemasUntouched() {
            SchemaInfoDRO sales = schema(alpha, "sales", PREVIOUS_RUN);
            SchemaInfoDRO archive = schema(alpha, "archive", PREVIOUS_RUN);

            schemaInfoService.upsert(SchemaInfoDWO.update(sales, CURRENT_RUN));

            assertThat(schemaInfoService.find(SCHEMA_INFO.ID.eq(archive.id())))
                    .get()
                    .extracting(SchemaInfoDRO::timestamp)
                    .isEqualTo(PREVIOUS_RUN);
        }

        @Test
        void failsForUnknownId() {
            assertThatThrownBy(() -> schemaInfoService.upsert(
                            new SchemaInfoDWO(987_654_321L, null, "sales", alpha.id(), CURRENT_RUN)))
                    .isInstanceOf(DomainException.class)
                    .hasMessage("Could not find record with id 987654321 on table schema_info");
        }
    }

    @Nested
    class FindByInfoSourceIdAndName {

        @Test
        void findsSchemaOfTheGivenInfoSource() {
            SchemaInfoDRO inAlpha = schema(alpha, "sales", PREVIOUS_RUN);
            SchemaInfoDRO inBeta = schema(beta, "sales", PREVIOUS_RUN);

            assertThat(schemaInfoService.findByInfoSourceIdAndName(alpha.id(), "sales"))
                    .get()
                    .extracting(SchemaInfoDRO::id)
                    .isEqualTo(inAlpha.id());
            assertThat(schemaInfoService.findByInfoSourceIdAndName(beta.id(), "sales"))
                    .get()
                    .extracting(SchemaInfoDRO::id)
                    .isEqualTo(inBeta.id());
        }

        @Test
        void returnsEmptyForUnknownName() {
            schema(alpha, "sales", PREVIOUS_RUN);

            assertThat(schemaInfoService.findByInfoSourceIdAndName(alpha.id(), "archive"))
                    .isEmpty();
        }

        @Test
        void returnsEmptyWhenTheSchemaBelongsToAnotherInfoSource() {
            schema(alpha, "sales", PREVIOUS_RUN);

            assertThat(schemaInfoService.findByInfoSourceIdAndName(beta.id(), "sales"))
                    .isEmpty();
        }

        @Test
        void matchesNameCaseSensitively() {
            schema(alpha, "sales", PREVIOUS_RUN);

            assertThat(schemaInfoService.findByInfoSourceIdAndName(alpha.id(), "Sales"))
                    .isEmpty();
        }
    }

    @Nested
    class DeleteStale {

        @Test
        void deletesSchemasOlderThanTheTimestamp() {
            schema(alpha, "dropped", PREVIOUS_RUN);
            schema(alpha, "current", CURRENT_RUN);

            int deleted = schemaInfoService.deleteStale(alpha.id(), CURRENT_RUN);

            assertThat(deleted).isEqualTo(1);
            assertThat(schemaInfoService.findAll())
                    .extracting(SchemaInfoDRO::name)
                    .containsExactly("current");
        }

        /** Rows written by the running job carry exactly the job timestamp and must survive its cleanup. */
        @Test
        void keepsSchemasWithExactlyTheTimestamp() {
            schema(alpha, "current", CURRENT_RUN);

            assertThat(schemaInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isZero();
            assertThat(schemaInfoService.count()).isEqualTo(1);
        }

        @Test
        void deletesSchemaThatIsOneMicrosecondOlder() {
            schema(alpha, "barely-stale", CURRENT_RUN.minusNanos(1_000));

            assertThat(schemaInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isEqualTo(1);
        }

        @Test
        void keepsSchemasNewerThanTheTimestamp() {
            schema(alpha, "newer", CURRENT_RUN.plusMinutes(1));

            assertThat(schemaInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isZero();
            assertThat(schemaInfoService.count()).isEqualTo(1);
        }

        @Test
        void leavesStaleSchemasOfOtherInfoSourcesAlone() {
            schema(alpha, "sales", PREVIOUS_RUN);
            schema(beta, "sales", PREVIOUS_RUN);

            int deleted = schemaInfoService.deleteStale(alpha.id(), CURRENT_RUN);

            assertThat(deleted).isEqualTo(1);
            assertThat(schemaInfoService.findAll())
                    .extracting(SchemaInfoDRO::infoSourceId)
                    .containsExactly(beta.id());
        }

        @Test
        void returnsNumberOfDeletedSchemas() {
            schema(alpha, "one", PREVIOUS_RUN);
            schema(alpha, "two", PREVIOUS_RUN);
            schema(alpha, "three", PREVIOUS_RUN);
            schema(alpha, "current", CURRENT_RUN);

            assertThat(schemaInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isEqualTo(3);
        }

        @Test
        void returnsZeroWithoutSchemas() {
            assertThat(schemaInfoService.deleteStale(alpha.id(), CURRENT_RUN)).isZero();
        }

        @Test
        void returnsZeroForUnknownInfoSource() {
            schema(alpha, "sales", PREVIOUS_RUN);

            assertThat(schemaInfoService.deleteStale(987_654_321L, CURRENT_RUN)).isZero();
            assertThat(schemaInfoService.count()).isEqualTo(1);
        }

        /** This is why the cleanup has to delete stale tables before stale schemas. */
        @Test
        void failsWhileTheSchemaStillHasTables() {
            SchemaInfoDRO sales = schema(alpha, "sales", PREVIOUS_RUN);
            table(sales, "customer", PREVIOUS_RUN);

            assertThatThrownBy(() -> schemaInfoService.deleteStale(alpha.id(), CURRENT_RUN))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("fk_table_info__schema_info_id");
        }
    }
}
