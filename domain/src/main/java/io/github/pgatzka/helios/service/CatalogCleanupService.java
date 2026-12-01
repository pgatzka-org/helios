package io.github.pgatzka.helios.service;

import io.github.pgatzka.helios.domain.service.ColumnInfoService;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.domain.service.TableInfoService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CatalogCleanupService {

    private final SchemaInfoService schemaInfoService;

    private final TableInfoService tableInfoService;

    private final ColumnInfoService columnInfoService;

    @Transactional
    public void removeStale(long infoSourceId, @NonNull LocalDateTime timestamp) {
        int columns = columnInfoService.deleteStale(infoSourceId, timestamp);
        int tables = tableInfoService.deleteStale(infoSourceId, timestamp);
        int schemas = schemaInfoService.deleteStale(infoSourceId, timestamp);
        log.info(
                "Removed {} stale schemas, {} stale tables and {} stale columns of info source {}",
                schemas,
                tables,
                columns,
                infoSourceId);
    }
}
