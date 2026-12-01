package io.github.pgatzka.helios.domain.dwo;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.pgatzka.helios.domain.dro.ColumnInfoDRO;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The {@code update} factories must carry over the identity of the read object and only swap the mutable values. */
class DataWriteObjectTest {

    private static final UUID KEY = UUID.fromString("0197f2a0-0000-7000-8000-000000000001");

    private static final LocalDateTime PREVIOUS_RUN = LocalDateTime.of(2026, 1, 1, 12, 0);

    private static final LocalDateTime CURRENT_RUN = PREVIOUS_RUN.plusHours(1);

    @ParameterizedTest
    @CsvSource({"true,false", "false,true", "true,true", "false,false"})
    void infoSourceUpdateKeepsIdentityAndSetsActive(boolean before, boolean after) {
        InfoSourceDWO dwo = InfoSourceDWO.update(new InfoSourceDRO(7, KEY, "alpha", before), after);

        assertThat(dwo).isEqualTo(new InfoSourceDWO(7L, KEY, "alpha", after));
    }

    @Test
    void schemaInfoUpdateKeepsIdentityAndSetsTimestamp() {
        SchemaInfoDWO dwo = SchemaInfoDWO.update(new SchemaInfoDRO(11, KEY, "sales", 7, PREVIOUS_RUN), CURRENT_RUN);

        assertThat(dwo).isEqualTo(new SchemaInfoDWO(11L, KEY, "sales", 7, CURRENT_RUN));
    }

    @Test
    void tableInfoUpdateKeepsIdentityAndSetsTimestamp() {
        TableInfoDWO dwo = TableInfoDWO.update(new TableInfoDRO(21, KEY, "customer", 11, PREVIOUS_RUN), CURRENT_RUN);

        assertThat(dwo).isEqualTo(new TableInfoDWO(21L, KEY, "customer", 11, CURRENT_RUN));
    }

    @Test
    void columnInfoUpdateKeepsIdentityAndSetsDescriptiveValues() {
        ColumnInfoDRO dro = new ColumnInfoDRO(31, KEY, "balance", 21, "integer", false, 32, null, PREVIOUS_RUN);

        ColumnInfoDWO dwo = ColumnInfoDWO.update(dro, "character varying", true, null, 80, CURRENT_RUN);

        assertThat(dwo)
                .isEqualTo(
                        new ColumnInfoDWO(31L, KEY, "balance", 21, "character varying", true, null, 80, CURRENT_RUN));
    }

    @Test
    void columnInfoUpdateCanClearPrecisionAndLength() {
        ColumnInfoDRO dro = new ColumnInfoDRO(31, KEY, "note", 21, "character varying", false, 5, 80, PREVIOUS_RUN);

        ColumnInfoDWO dwo = ColumnInfoDWO.update(dro, "text", false, null, null, CURRENT_RUN);

        assertThat(dwo.precision()).isNull();
        assertThat(dwo.length()).isNull();
    }
}
