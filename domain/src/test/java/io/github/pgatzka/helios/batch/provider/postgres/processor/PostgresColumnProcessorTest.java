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

import io.github.pgatzka.helios.batch.row.ColumnRow;
import io.github.pgatzka.helios.domain.dro.ColumnInfoDRO;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import io.github.pgatzka.helios.domain.dwo.ColumnInfoDWO;
import io.github.pgatzka.helios.domain.service.ColumnInfoService;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.domain.service.TableInfoService;
import io.github.pgatzka.helios.exception.EntityNotFoundException;
import io.github.pgatzka.helios.exception.SchemaNotFoundException;
import io.github.pgatzka.helios.exception.TableNotFoundException;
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
class PostgresColumnProcessorTest {

    private static final long INFO_SOURCE_ID = 7;

    private static final long OTHER_INFO_SOURCE_ID = 8;

    private static final LocalDateTime PREVIOUS_RUN = LocalDateTime.of(2026, 1, 1, 12, 0);

    private static final LocalDateTime CURRENT_RUN = PREVIOUS_RUN.plusHours(1);

    @Mock
    private SchemaInfoService schemaInfoService;

    @Mock
    private TableInfoService tableInfoService;

    @Mock
    private ColumnInfoService columnInfoService;

    private PostgresColumnProcessor processor;

    @BeforeEach
    void setUp() {
        processor = new PostgresColumnProcessor(schemaInfoService, tableInfoService, columnInfoService);
        ReflectionTestUtils.setField(processor, "infoSourceId", INFO_SOURCE_ID);
        ReflectionTestUtils.setField(processor, "timestamp", CURRENT_RUN);
    }

    @Test
    void createsNewColumnInItsTable() throws Exception {
        loadCatalog(List.of(schema(11, "sales", INFO_SOURCE_ID)), List.of(table(21, "customer", 11)));
        when(columnInfoService.findByTableInfoIdAndName(21, "balance")).thenReturn(Optional.empty());

        ColumnInfoDWO result =
                processor.process(new ColumnRow("sales", "customer", "balance", "numeric", true, 12, null));

        assertThat(result)
                .isEqualTo(new ColumnInfoDWO(null, null, "balance", 21, "numeric", true, 12, null, CURRENT_RUN));
    }

    @Test
    void createsNewColumnWithLengthAndWithoutPrecision() throws Exception {
        loadCatalog(List.of(schema(11, "sales", INFO_SOURCE_ID)), List.of(table(21, "customer", 11)));
        when(columnInfoService.findByTableInfoIdAndName(21, "email")).thenReturn(Optional.empty());

        ColumnInfoDWO result =
                processor.process(new ColumnRow("sales", "customer", "email", "character varying", false, null, 255));

        assertThat(result)
                .isEqualTo(
                        new ColumnInfoDWO(null, null, "email", 21, "character varying", false, null, 255, CURRENT_RUN));
    }

    @Test
    void updatesKnownColumnWithTheSourceValuesAndKeepsItsIdentity() throws Exception {
        UUID key = UUID.randomUUID();
        loadCatalog(List.of(schema(11, "sales", INFO_SOURCE_ID)), List.of(table(21, "customer", 11)));
        when(columnInfoService.findByTableInfoIdAndName(21, "balance"))
                .thenReturn(Optional.of(
                        new ColumnInfoDRO(31, key, "balance", 21, "integer", false, 32, null, PREVIOUS_RUN)));

        ColumnInfoDWO result =
                processor.process(new ColumnRow("sales", "customer", "balance", "numeric", true, 12, null));

        assertThat(result)
                .isEqualTo(new ColumnInfoDWO(31L, key, "balance", 21, "numeric", true, 12, null, CURRENT_RUN));
    }

    @Test
    void clearsPrecisionAndLengthOfKnownColumnWhenTheSourceNoLongerHasThem() throws Exception {
        loadCatalog(List.of(schema(11, "sales", INFO_SOURCE_ID)), List.of(table(21, "customer", 11)));
        when(columnInfoService.findByTableInfoIdAndName(21, "note"))
                .thenReturn(Optional.of(new ColumnInfoDRO(
                        31, UUID.randomUUID(), "note", 21, "character varying", false, 5, 80, PREVIOUS_RUN)));

        ColumnInfoDWO result = processor.process(new ColumnRow("sales", "customer", "note", "text", true, null, null));

        assertThat(result.type()).isEqualTo("text");
        assertThat(result.precision()).isNull();
        assertThat(result.length()).isNull();
    }

    @Test
    void resolvesSchemaOfTheCurrentInfoSourceWhenAnotherSourceHasTheSameNames() throws Exception {
        loadCatalog(
                List.of(schema(11, "sales", OTHER_INFO_SOURCE_ID), schema(12, "sales", INFO_SOURCE_ID)),
                List.of(table(21, "customer", 11), table(22, "customer", 12)));
        when(columnInfoService.findByTableInfoIdAndName(22, "id")).thenReturn(Optional.empty());

        ColumnInfoDWO result = processor.process(new ColumnRow("sales", "customer", "id", "bigint", false, 64, null));

        assertThat(result.tableInfoId()).isEqualTo(22);
        verify(columnInfoService, never()).findByTableInfoIdAndName(21, "id");
    }

    @Test
    void keepsColumnsOfTablesWithTheSameNameInDifferentSchemasApart() throws Exception {
        loadCatalog(
                List.of(schema(11, "sales", INFO_SOURCE_ID), schema(12, "archive", INFO_SOURCE_ID)),
                List.of(table(21, "customer", 11), table(22, "customer", 12)));
        when(columnInfoService.findByTableInfoIdAndName(anyLong(), any())).thenReturn(Optional.empty());

        ColumnInfoDWO sales = processor.process(new ColumnRow("sales", "customer", "id", "bigint", false, 64, null));
        ColumnInfoDWO archive =
                processor.process(new ColumnRow("archive", "customer", "id", "bigint", false, 64, null));

        assertThat(sales.tableInfoId()).isEqualTo(21);
        assertThat(archive.tableInfoId()).isEqualTo(22);
    }

    @Test
    void failsWhenSchemaIsUnknown() {
        loadCatalog(List.of(schema(11, "sales", INFO_SOURCE_ID)), List.of(table(21, "customer", 11)));

        assertThatThrownBy(
                        () -> processor.process(new ColumnRow("archive", "customer", "id", "bigint", false, 64, null)))
                .isInstanceOf(SchemaNotFoundException.class)
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Could not find schema with name 'archive' from infoSource with id '7'");

        verify(columnInfoService, never()).findByTableInfoIdAndName(anyLong(), any());
    }

    @Test
    void failsWhenSchemaOnlyExistsInAnotherInfoSource() {
        loadCatalog(List.of(schema(11, "sales", OTHER_INFO_SOURCE_ID)), List.of(table(21, "customer", 11)));

        assertThatThrownBy(() -> processor.process(new ColumnRow("sales", "customer", "id", "bigint", false, 64, null)))
                .isInstanceOf(SchemaNotFoundException.class);
    }

    @Test
    void failsWhenTableIsUnknown() {
        loadCatalog(List.of(schema(11, "sales", INFO_SOURCE_ID)), List.of(table(21, "customer", 11)));

        assertThatThrownBy(() -> processor.process(new ColumnRow("sales", "invoice", "id", "bigint", false, 64, null)))
                .isInstanceOf(TableNotFoundException.class)
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Could not find table with name 'invoice' from schemaInfo with id '11'");

        verify(columnInfoService, never()).findByTableInfoIdAndName(anyLong(), any());
    }

    @Test
    void failsWhenTableOnlyExistsInAnotherSchema() {
        loadCatalog(
                List.of(schema(11, "sales", INFO_SOURCE_ID), schema(12, "archive", INFO_SOURCE_ID)),
                List.of(table(21, "customer", 12)));

        assertThatThrownBy(() -> processor.process(new ColumnRow("sales", "customer", "id", "bigint", false, 64, null)))
                .isInstanceOf(TableNotFoundException.class);
    }

    @Test
    void loadsSchemasAndTablesOncePerStepInsteadOfOncePerItem() throws Exception {
        loadCatalog(List.of(schema(11, "sales", INFO_SOURCE_ID)), List.of(table(21, "customer", 11)));
        when(columnInfoService.findByTableInfoIdAndName(anyLong(), any())).thenReturn(Optional.empty());

        processor.process(new ColumnRow("sales", "customer", "id", "bigint", false, 64, null));
        processor.process(new ColumnRow("sales", "customer", "name", "text", false, null, null));
        processor.process(new ColumnRow("sales", "customer", "email", "text", true, null, null));

        verify(schemaInfoService, times(1)).findAll();
        verify(tableInfoService, times(1)).findAll();
    }

    private void loadCatalog(List<SchemaInfoDRO> schemas, List<TableInfoDRO> tables) {
        when(schemaInfoService.findAll()).thenReturn(schemas);
        when(tableInfoService.findAll()).thenReturn(tables);
        processor.beforeStep(mock(StepExecution.class));
    }

    private static SchemaInfoDRO schema(long id, String name, long infoSourceId) {
        return new SchemaInfoDRO(id, UUID.randomUUID(), name, infoSourceId, PREVIOUS_RUN);
    }

    private static TableInfoDRO table(long id, String name, long schemaInfoId) {
        return new TableInfoDRO(id, UUID.randomUUID(), name, schemaInfoId, PREVIOUS_RUN);
    }
}
