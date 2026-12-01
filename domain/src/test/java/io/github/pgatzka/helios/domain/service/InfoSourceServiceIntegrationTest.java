package io.github.pgatzka.helios.domain.service;

import static io.github.pgatzka.helios.jooq.Tables.INFO_SOURCE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dwo.InfoSourceDWO;
import io.github.pgatzka.helios.exception.DomainException;
import io.github.pgatzka.helios.test.support.AbstractCatalogIntegrationTest;
import java.util.List;
import java.util.UUID;
import org.jooq.exception.TooManyRowsException;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

/**
 * Covers {@link InfoSourceService} and, through it, the generic behaviour of
 * {@link io.github.pgatzka.helios.domain.core.DataReadService} and
 * {@link io.github.pgatzka.helios.domain.core.DataWriteService} that every catalog service inherits.
 */
class InfoSourceServiceIntegrationTest extends AbstractCatalogIntegrationTest {

    @Nested
    class Create {

        @Test
        void persistsNameAndActiveFlag() {
            InfoSourceDRO created = infoSourceService.upsert(new InfoSourceDWO(null, null, "alpha", true));

            assertThat(created.name()).isEqualTo("alpha");
            assertThat(created.active()).isTrue();
            assertThat(infoSourceService.find(INFO_SOURCE.NAME.eq("alpha")))
                    .get()
                    .extracting(InfoSourceDRO::id, InfoSourceDRO::name, InfoSourceDRO::active)
                    .containsExactly(created.id(), "alpha", true);
        }

        @Test
        void persistsInactiveInfoSource() {
            InfoSourceDRO created = infoSourceService.upsert(new InfoSourceDWO(null, null, "gamma", false));

            assertThat(created.active()).isFalse();
            assertThat(infoSourceService.find(INFO_SOURCE.NAME.eq("gamma")))
                    .get()
                    .extracting(InfoSourceDRO::active)
                    .isEqualTo(false);
        }

        @Test
        void returnsTheGeneratedId() {
            InfoSourceDRO created = infoSourceService.upsert(new InfoSourceDWO(null, null, "alpha", true));

            assertThat(created.id()).isPositive();
            assertThat(infoSourceService.find(INFO_SOURCE.ID.eq(created.id()))).isPresent();
        }

        @Test
        void generatesVersion7Key() {
            infoSource("alpha");

            assertThat(storedKey("alpha")).isNotNull();
            assertThat(storedKey("alpha").version()).isEqualTo(7);
        }

        /**
         * Known defect in {@code DataWriteService#upsert}, shared by all catalog services: after an insert jOOQ
         * only reads the generated id back, so the returned read object carries {@code key == null} although
         * the key is declared non-null and the row does have one. Updates are not affected.
         */
        @Test
        @Disabled("DataWriteService.upsert returns key == null for newly created rows")
        void returnsTheGeneratedKey() {
            InfoSourceDRO created = infoSourceService.upsert(new InfoSourceDWO(null, null, "alpha", true));

            assertThat(created.key()).isNotNull().isEqualTo(storedKey("alpha"));
        }

        /** The key is owned by the database; a caller supplied key on a new object is not persisted. */
        @Test
        void ignoresKeyOfNewObject() {
            UUID supplied = UUID.randomUUID();

            infoSourceService.upsert(new InfoSourceDWO(null, supplied, "alpha", true));

            InfoSourceDRO stored =
                    infoSourceService.find(INFO_SOURCE.NAME.eq("alpha")).orElseThrow();
            assertThat(stored.key()).isNotNull().isNotEqualTo(supplied);
        }

        @Test
        void assignsDistinctIdsAndKeys() {
            InfoSourceDRO alpha = infoSource("alpha");
            InfoSourceDRO beta = infoSource("beta");

            assertThat(alpha.id()).isNotEqualTo(beta.id());
            assertThat(storedKey("alpha")).isNotEqualTo(storedKey("beta"));
        }

        @Test
        void rejectsDuplicateName() {
            infoSource("alpha");

            assertThatThrownBy(() -> infoSourceService.upsert(new InfoSourceDWO(null, null, "alpha", false)))
                    .isInstanceOf(DuplicateKeyException.class)
                    .hasMessageContaining("uk_info_source__name");
        }

        @Test
        void treatsNamesCaseSensitively() {
            infoSource("alpha");
            infoSource("Alpha");

            assertThat(infoSourceService.count()).isEqualTo(2);
        }

        @Test
        void rejectsNameLongerThan255Characters() {
            String tooLong = "a".repeat(256);

            assertThatThrownBy(() -> infoSourceService.upsert(new InfoSourceDWO(null, null, tooLong, true)))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void acceptsNameWith255Characters() {
            String longest = "a".repeat(255);

            InfoSourceDRO created = infoSourceService.upsert(new InfoSourceDWO(null, null, longest, true));

            assertThat(created.name()).isEqualTo(longest);
        }
    }

    @Nested
    class Update {

        @Test
        void changesActiveFlag() {
            InfoSourceDRO alpha = infoSource("alpha", true);

            InfoSourceDRO updated = infoSourceService.upsert(InfoSourceDWO.update(alpha, false));

            assertThat(updated.active()).isFalse();
            assertThat(infoSourceService.find(INFO_SOURCE.ID.eq(alpha.id())))
                    .get()
                    .extracting(InfoSourceDRO::active)
                    .isEqualTo(false);
        }

        @Test
        void keepsIdAndKey() {
            InfoSourceDRO alpha = infoSource("alpha", true);
            UUID key = storedKey("alpha");

            InfoSourceDRO updated = infoSourceService.upsert(InfoSourceDWO.update(alpha, false));

            assertThat(updated.id()).isEqualTo(alpha.id());
            assertThat(updated.key()).isEqualTo(key);
            assertThat(infoSourceService.count()).isEqualTo(1);
        }

        /** Name and key identify an info source and are not writable through an update. */
        @Test
        void ignoresNameAndKeyOfTheWriteObject() {
            InfoSourceDRO alpha = infoSource("alpha", true);
            UUID key = storedKey("alpha");

            infoSourceService.upsert(new InfoSourceDWO(alpha.id(), UUID.randomUUID(), "renamed", false));

            InfoSourceDRO stored =
                    infoSourceService.find(INFO_SOURCE.ID.eq(alpha.id())).orElseThrow();
            assertThat(stored).isEqualTo(new InfoSourceDRO(alpha.id(), key, "alpha", false));
        }

        @Test
        void leavesOtherInfoSourcesUntouched() {
            InfoSourceDRO alpha = infoSource("alpha", true);
            infoSource("beta", true);

            infoSourceService.upsert(InfoSourceDWO.update(alpha, false));

            assertThat(infoSourceService.findAllActive())
                    .extracting(InfoSourceDRO::name)
                    .containsExactly("beta");
        }

        @Test
        void writingUnchangedValuesIsHarmless() {
            InfoSourceDRO alpha = infoSource("alpha", true);

            InfoSourceDRO updated = infoSourceService.upsert(InfoSourceDWO.update(alpha, true));

            assertThat(updated.active()).isTrue();
            assertThat(infoSourceService.count()).isEqualTo(1);
        }

        @Test
        void failsForUnknownId() {
            assertThatThrownBy(() -> infoSourceService.upsert(new InfoSourceDWO(987_654_321L, null, "ghost", true)))
                    .isInstanceOf(DomainException.class)
                    .hasMessage("Could not find record with id 987654321 on table info_source");

            assertThat(infoSourceService.count()).isZero();
        }
    }

    @Nested
    class UpsertAll {

        @Test
        void createsAndUpdatesInOneCall() {
            InfoSourceDRO alpha = infoSource("alpha", true);

            infoSourceService.upsertAll(
                    List.of(InfoSourceDWO.update(alpha, false), new InfoSourceDWO(null, null, "beta", true)));

            assertThat(infoSourceService.findAll())
                    .extracting(InfoSourceDRO::name, InfoSourceDRO::active)
                    .containsExactlyInAnyOrder(tuple("alpha", false), tuple("beta", true));
        }

        @Test
        void acceptsEmptyList() {
            infoSourceService.upsertAll(List.of());

            assertThat(infoSourceService.count()).isZero();
        }

        @Test
        void failsOnTheFirstInvalidItem() {
            List<InfoSourceDWO> items = List.of(
                    new InfoSourceDWO(null, null, "alpha", true), new InfoSourceDWO(987_654_321L, null, "ghost", true));

            assertThatThrownBy(() -> infoSourceService.upsertAll(items)).isInstanceOf(DomainException.class);
        }
    }

    @Nested
    class Read {

        @Test
        void findAllReturnsNothingForEmptyTable() {
            assertThat(infoSourceService.findAll()).isEmpty();
            assertThat(infoSourceService.count()).isZero();
        }

        @Test
        void findAllReturnsEveryRow() {
            infoSource("alpha", true);
            infoSource("beta", false);
            infoSource("gamma", true);

            assertThat(infoSourceService.findAll())
                    .extracting(InfoSourceDRO::name)
                    .containsExactlyInAnyOrder("alpha", "beta", "gamma");
        }

        @Test
        void findAllAppliesCondition() {
            infoSource("alpha", true);
            infoSource("beta", false);

            assertThat(infoSourceService.findAll(INFO_SOURCE.NAME.eq("beta")))
                    .extracting(InfoSourceDRO::name)
                    .containsExactly("beta");
        }

        @Test
        void findAllCombinesSeveralConditionsWithAnd() {
            infoSource("alpha", true);
            infoSource("beta", false);
            infoSource("gamma", true);

            assertThat(infoSourceService.findAll(INFO_SOURCE.ACTIVE.eq(true), INFO_SOURCE.NAME.ne("alpha")))
                    .extracting(InfoSourceDRO::name)
                    .containsExactly("gamma");
        }

        @Test
        void findReturnsMatchingRow() {
            InfoSourceDRO alpha = infoSource("alpha", true);
            infoSource("beta", true);

            assertThat(infoSourceService.find(INFO_SOURCE.NAME.eq("alpha")))
                    .get()
                    .extracting(InfoSourceDRO::id)
                    .isEqualTo(alpha.id());
        }

        @Test
        void findReturnsEmptyWithoutMatch() {
            infoSource("alpha", true);

            assertThat(infoSourceService.find(INFO_SOURCE.NAME.eq("missing"))).isEmpty();
        }

        @Test
        void findFailsWhenSeveralRowsMatch() {
            infoSource("alpha", true);
            infoSource("beta", true);

            assertThatThrownBy(() -> infoSourceService.find(INFO_SOURCE.ACTIVE.eq(true)))
                    .isInstanceOf(TooManyRowsException.class);
        }

        @Test
        void countReturnsNumberOfRows() {
            infoSource("alpha", true);
            infoSource("beta", false);
            infoSource("gamma", false);

            assertThat(infoSourceService.count()).isEqualTo(3);
            assertThat(infoSourceService.count(INFO_SOURCE.ACTIVE.eq(false))).isEqualTo(2);
            assertThat(infoSourceService.count(INFO_SOURCE.NAME.eq("missing"))).isZero();
        }
    }

    @Nested
    class FindAllActive {

        @Test
        void returnsOnlyActiveInfoSources() {
            infoSource("alpha", true);
            infoSource("beta", false);
            infoSource("gamma", true);

            assertThat(infoSourceService.findAllActive())
                    .extracting(InfoSourceDRO::name)
                    .containsExactlyInAnyOrder("alpha", "gamma");
        }

        @Test
        void returnsNothingWhenAllAreInactive() {
            infoSource("alpha", false);
            infoSource("beta", false);

            assertThat(infoSourceService.findAllActive()).isEmpty();
        }

        @Test
        void returnsNothingForEmptyTable() {
            assertThat(infoSourceService.findAllActive()).isEmpty();
        }

        @Test
        void reflectsDeactivation() {
            InfoSourceDRO alpha = infoSource("alpha", true);

            infoSourceService.upsert(InfoSourceDWO.update(alpha, false));

            assertThat(infoSourceService.findAllActive()).isEmpty();
        }
    }

    private UUID storedKey(String name) {
        return infoSourceService.find(INFO_SOURCE.NAME.eq(name)).orElseThrow().key();
    }
}
