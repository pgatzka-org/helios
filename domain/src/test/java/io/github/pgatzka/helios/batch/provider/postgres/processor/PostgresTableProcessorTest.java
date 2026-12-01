package io.github.pgatzka.helios.batch.provider.postgres.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.pgatzka.helios.batch.row.TableRow;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import io.github.pgatzka.helios.domain.dwo.TableInfoDWO;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.domain.service.TableInfoService;
import io.github.pgatzka.helios.exception.EntityNotFoundException;
import io.github.pgatzka.helios.exception.SchemaNotFoundException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PostgresTableProcessorTest {

    private static final long INFO_SOURCE_ID = 7;

    private static final long OTHER_INFO_SOURCE_ID = 8;

    private static final LocalDateTime PREVIOUS_RUN = LocalDateTime.of(2026, 1, 1, 12, 0);

    private static final LocalDateTime CURRENT_RUN = PREVIOUS_RUN.plusHours(1);

    @Mock
    private SchemaInfoService schemaInfoService;

    @Mock
    private TableInfoService tableInfoService;

    private PostgresTableProcessor processor;

    @BeforeEach
    void setUp() {
        processor = new PostgresTableProcessor(schemaInfoService, tableInfoService);
        ReflectionTestUtils.setField(processor, "infoSourceId", INFO_SOURCE_ID);
        ReflectionTestUtils.setField(processor, "timestamp", CURRENT_RUN);
    }

    @Test
    void createsNewTableInItsSchema() throws Exception {
        loadSchemas(schema(11, "sales", INFO_SOURCE_ID));
        when(tableInfoService.findBySchemaInfoIdAndName(11, "customer")).thenReturn(Optional.empty());

        TableInfoDWO result = processor.process(new TableRow("sales", "customer"));

        assertThat(result).isEqualTo(new TableInfoDWO(null, null, "customer", 11, CURRENT_RUN));
    }

    @Test
    void refreshesTimestampOfKnownTableAndKeepsItsIdentity() throws Exception {
        UUID key = UUID.randomUUID();
        loadSchemas(schema(11, "sales", INFO_SOURCE_ID));
        when(tableInfoService.findBySchemaInfoIdAndName(11, "customer"))
                .thenReturn(Optional.of(new TableInfoDRO(21, key, "customer", 11, PREVIOUS_RUN)));

        TableInfoDWO result = processor.process(new TableRow("sales", "customer"));

        assertThat(result).isEqualTo(new TableInfoDWO(21L, key, "customer", 11, CURRENT_RUN));
    }

    @Test
    void resolvesSchemaOfTheCurrentInfoSourceWhenAnotherSourceHasTheSameSchemaName() throws Exception {
        loadSchemas(schema(11, "sales", OTHER_INFO_SOURCE_ID), schema(12, "sales", INFO_SOURCE_ID));
        when(tableInfoService.findBySchemaInfoIdAndName(12, "customer")).thenReturn(Optional.empty());

        TableInfoDWO result = processor.process(new TableRow("sales", "customer"));

        assertThat(result.schemaInfoId()).isEqualTo(12);
        verify(tableInfoService, never()).findBySchemaInfoIdAndName(11, "customer");
    }

    @Test
    void keepsTablesWithTheSameNameInDifferentSchemasApart() throws Exception {
        loadSchemas(schema(11, "sales", INFO_SOURCE_ID), schema(12, "archive", INFO_SOURCE_ID));
        when(tableInfoService.findBySchemaInfoIdAndName(anyLong(), any())).thenReturn(Optional.empty());

        TableInfoDWO sales = processor.process(new TableRow("sales", "customer"));
        TableInfoDWO archive = processor.process(new TableRow("archive", "customer"));

        assertThat(sales.schemaInfoId()).isEqualTo(11);
        assertThat(archive.schemaInfoId()).isEqualTo(12);
    }

    @Test
    void failsWhenSchemaIsUnknown() {
        loadSchemas(schema(11, "sales", INFO_SOURCE_ID));

        assertThatThrownBy(() -> processor.process(new TableRow("archive", "customer")))
                .isInstanceOf(SchemaNotFoundException.class)
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Could not find schema with name 'archive' from infoSource with id '7'");

        verify(tableInfoService, never()).findBySchemaInfoIdAndName(anyLong(), any());
    }

    @Test
    void failsWhenSchemaOnlyExistsInAnotherInfoSource() {
        loadSchemas(schema(11, "sales", OTHER_INFO_SOURCE_ID));

        assertThatThrownBy(() -> processor.process(new TableRow("sales", "customer")))
                .isInstanceOf(SchemaNotFoundException.class);
    }

    @Test
    void matchesSchemaNameCaseSensitively() {
        loadSchemas(schema(11, "sales", INFO_SOURCE_ID));

        assertThatThrownBy(() -> processor.process(new TableRow("Sales", "customer")))
                .isInstanceOf(SchemaNotFoundException.class);
    }

    @Test
    void loadsSchemasOncePerStepInsteadOfOncePerItem() throws Exception {
        loadSchemas(schema(11, "sales", INFO_SOURCE_ID));
        when(tableInfoService.findBySchemaInfoIdAndName(anyLong(), any())).thenReturn(Optional.empty());

        processor.process(new TableRow("sales", "customer"));
        processor.process(new TableRow("sales", "invoice"));
        processor.process(new TableRow("sales", "product"));

        verify(schemaInfoService, times(1)).findAll();
    }

    private void loadSchemas(SchemaInfoDRO... schemas) {
        when(schemaInfoService.findAll()).thenReturn(List.of(schemas));
        processor.beforeStep(mock(StepExecution.class));
    }

    private static SchemaInfoDRO schema(long id, String name, long infoSourceId) {
        return new SchemaInfoDRO(id, UUID.randomUUID(), name, infoSourceId, PREVIOUS_RUN);
    }
}
