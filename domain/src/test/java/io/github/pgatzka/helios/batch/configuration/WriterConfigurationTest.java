package io.github.pgatzka.helios.batch.configuration;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import io.github.pgatzka.helios.domain.dwo.ColumnInfoDWO;
import io.github.pgatzka.helios.domain.dwo.SchemaInfoDWO;
import io.github.pgatzka.helios.domain.dwo.TableInfoDWO;
import io.github.pgatzka.helios.domain.service.ColumnInfoService;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.domain.service.TableInfoService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.Chunk;

class WriterConfigurationTest {

    private static final LocalDateTime TIMESTAMP = LocalDateTime.of(2026, 1, 1, 12, 0);

    private final WriterConfiguration configuration = new WriterConfiguration();

    @Test
    void schemaWriterUpsertsTheWholeChunkInOrder() throws Exception {
        SchemaInfoService service = mock(SchemaInfoService.class);
        SchemaInfoDWO created = new SchemaInfoDWO(null, null, "sales", 1, TIMESTAMP);
        SchemaInfoDWO updated = new SchemaInfoDWO(5L, null, "archive", 1, TIMESTAMP);

        configuration.schemaWriter(service).write(new Chunk<>(List.of(created, updated)));

        verify(service).upsertAll(List.of(created, updated));
        verifyNoMoreInteractions(service);
    }

    @Test
    void tableWriterUpsertsTheWholeChunkInOrder() throws Exception {
        TableInfoService service = mock(TableInfoService.class);
        TableInfoDWO created = new TableInfoDWO(null, null, "customer", 1, TIMESTAMP);
        TableInfoDWO updated = new TableInfoDWO(5L, null, "invoice", 1, TIMESTAMP);

        configuration.tableWriter(service).write(new Chunk<>(List.of(created, updated)));

        verify(service).upsertAll(List.of(created, updated));
        verifyNoMoreInteractions(service);
    }

    @Test
    void columnWriterUpsertsTheWholeChunkInOrder() throws Exception {
        ColumnInfoService service = mock(ColumnInfoService.class);
        ColumnInfoDWO created = new ColumnInfoDWO(null, null, "id", 1, "bigint", false, 64, null, TIMESTAMP);
        ColumnInfoDWO updated = new ColumnInfoDWO(5L, null, "name", 1, "text", true, null, null, TIMESTAMP);

        configuration.columnWriter(service).write(new Chunk<>(List.of(created, updated)));

        verify(service).upsertAll(List.of(created, updated));
        verifyNoMoreInteractions(service);
    }

    @Test
    void writerPassesEmptyChunkOn() throws Exception {
        SchemaInfoService service = mock(SchemaInfoService.class);

        configuration.schemaWriter(service).write(new Chunk<>(List.of()));

        verify(service).upsertAll(List.of());
    }
}
