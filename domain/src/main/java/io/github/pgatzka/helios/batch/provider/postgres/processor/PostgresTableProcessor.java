package io.github.pgatzka.helios.batch.provider.postgres.processor;

import io.github.pgatzka.helios.batch.row.TableRow;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dwo.TableInfoDWO;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.domain.service.TableInfoService;
import io.github.pgatzka.helios.exception.SchemaNotFoundException;
import io.github.pgatzka.helios.util.Pair;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.listener.StepExecutionListener;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@StepScope
@RequiredArgsConstructor
public class PostgresTableProcessor implements ItemProcessor<TableRow, TableInfoDWO>, StepExecutionListener {

    private final SchemaInfoService schemaInfoService;

    private final TableInfoService tableInfoService;

    private @Value("#{stepExecutionContext['infoSourceId']}") long infoSourceId;

    private @Value("#{jobParameters['timestamp']}") LocalDateTime timestamp;

    private Map<Pair<Long, String>, SchemaInfoDRO> schemas;

    @Override
    public void beforeStep(@NonNull StepExecution stepExecution) {
        schemas = schemaInfoService.findAll().stream()
                .collect(Collectors.toMap(si -> new Pair<>(si.infoSourceId(), si.name()), Function.identity()));
    }

    @Override
    public @Nullable TableInfoDWO process(@NonNull TableRow item) throws Exception {
        SchemaInfoDRO schema = schemas.get(new Pair<>(infoSourceId, item.schemaName()));
        if (schema == null) {
            throw new SchemaNotFoundException(infoSourceId, item.schemaName());
        }
        return tableInfoService
                .findBySchemaInfoIdAndName(schema.id(), item.name())
                .map(dro -> TableInfoDWO.update(dro, timestamp))
                .orElseGet(() -> new TableInfoDWO(null, null, item.name(), schema.id(), timestamp));
    }
}
