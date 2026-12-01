package io.github.pgatzka.helios.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.pgatzka.helios.domain.service.ColumnInfoService;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.domain.service.TableInfoService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CatalogCleanupServiceTest {

    private static final LocalDateTime TIMESTAMP = LocalDateTime.of(2026, 1, 1, 12, 0);

    @Mock
    private SchemaInfoService schemaInfoService;

    @Mock
    private TableInfoService tableInfoService;

    @Mock
    private ColumnInfoService columnInfoService;

    @InjectMocks
    private CatalogCleanupService service;

    /** Children have to go before their parents, otherwise the foreign keys reject the delete. */
    @Test
    void deletesColumnsThenTablesThenSchemas() {
        service.removeStale(7, TIMESTAMP);

        InOrder order = inOrder(columnInfoService, tableInfoService, schemaInfoService);
        order.verify(columnInfoService).deleteStale(7, TIMESTAMP);
        order.verify(tableInfoService).deleteStale(7, TIMESTAMP);
        order.verify(schemaInfoService).deleteStale(7, TIMESTAMP);
        order.verifyNoMoreInteractions();
    }

    @Test
    void passesInfoSourceIdAndTimestampToEveryLevel() {
        LocalDateTime other = LocalDateTime.of(2030, 6, 15, 8, 30, 45, 123_456_000);

        service.removeStale(42, other);

        verify(columnInfoService).deleteStale(42, other);
        verify(tableInfoService).deleteStale(42, other);
        verify(schemaInfoService).deleteStale(42, other);
    }

    @Test
    void stopsWhenDeletingColumnsFails() {
        when(columnInfoService.deleteStale(7, TIMESTAMP)).thenThrow(new IllegalStateException("boom"));

        assertThatThrownBy(() -> service.removeStale(7, TIMESTAMP))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("boom");

        verifyNoInteractions(tableInfoService, schemaInfoService);
    }

    @Test
    void stopsWhenDeletingTablesFails() {
        when(tableInfoService.deleteStale(7, TIMESTAMP)).thenThrow(new IllegalStateException("boom"));

        assertThatThrownBy(() -> service.removeStale(7, TIMESTAMP)).isInstanceOf(IllegalStateException.class);

        verify(columnInfoService).deleteStale(7, TIMESTAMP);
        verifyNoInteractions(schemaInfoService);
    }
}
