package io.github.pgatzka.helios.batch.provider.postgres.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import io.github.pgatzka.helios.batch.row.SchemaRow;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dwo.SchemaInfoDWO;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PostgresSchemaProcessorTest {

    private static final long INFO_SOURCE_ID = 7;

    private static final LocalDateTime PREVIOUS_RUN = LocalDateTime.of(2026, 1, 1, 12, 0);

    private static final LocalDateTime CURRENT_RUN = PREVIOUS_RUN.plusHours(1);

    @Mock
    private SchemaInfoService schemaInfoService;

    private PostgresSchemaProcessor processor;

    @BeforeEach
    void setUp() {
        processor = new PostgresSchemaProcessor(schemaInfoService);
        ReflectionTestUtils.setField(processor, "infoSourceId", INFO_SOURCE_ID);
        ReflectionTestUtils.setField(processor, "timestamp", CURRENT_RUN);
    }

    @Test
    void createsNewSchemaForUnknownName() throws Exception {
        when(schemaInfoService.findByInfoSourceIdAndName(INFO_SOURCE_ID, "sales"))
                .thenReturn(Optional.empty());

        SchemaInfoDWO result = processor.process(new SchemaRow("sales"));

        assertThat(result).isEqualTo(new SchemaInfoDWO(null, null, "sales", INFO_SOURCE_ID, CURRENT_RUN));
    }

    @Test
    void refreshesTimestampOfKnownSchemaAndKeepsItsIdentity() throws Exception {
        UUID key = UUID.randomUUID();
        when(schemaInfoService.findByInfoSourceIdAndName(INFO_SOURCE_ID, "sales"))
                .thenReturn(Optional.of(new SchemaInfoDRO(11, key, "sales", INFO_SOURCE_ID, PREVIOUS_RUN)));

        SchemaInfoDWO result = processor.process(new SchemaRow("sales"));

        assertThat(result).isEqualTo(new SchemaInfoDWO(11L, key, "sales", INFO_SOURCE_ID, CURRENT_RUN));
    }

    @Test
    void looksUpSchemaOnlyWithinItsOwnInfoSource() throws Exception {
        when(schemaInfoService.findByInfoSourceIdAndName(INFO_SOURCE_ID, "sales"))
                .thenReturn(Optional.empty());

        processor.process(new SchemaRow("sales"));

        verify(schemaInfoService).findByInfoSourceIdAndName(INFO_SOURCE_ID, "sales");
        verifyNoMoreInteractions(schemaInfoService);
    }

    @Test
    void neverFiltersAnItem() throws Exception {
        when(schemaInfoService.findByInfoSourceIdAndName(INFO_SOURCE_ID, "pg_catalog"))
                .thenReturn(Optional.empty());

        assertThat(processor.process(new SchemaRow("pg_catalog"))).isNotNull();
    }
}
