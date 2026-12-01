package io.github.pgatzka.helios.batch.provider.postgres.processor;

import io.github.pgatzka.helios.batch.row.ColumnRow;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import io.github.pgatzka.helios.domain.dwo.ColumnInfoDWO;
import io.github.pgatzka.helios.domain.service.ColumnInfoService;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.domain.service.TableInfoService;
import io.github.pgatzka.helios.exception.SchemaNotFoundException;
import io.github.pgatzka.helios.exception.TableNotFoundException;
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
public class PostgresColumnProcessor implements ItemProcessor<ColumnRow, ColumnInfoDWO>, StepExecutionListener {

    private final SchemaInfoService schemaInfoService;

    private final TableInfoService tableInfoService;

    private final ColumnInfoService columnInfoService;

    private @Value("#{stepExecutionContext['infoSourceId']}") long infoSourceId;

    private @Value("#{jobParameters['timestamp']}") LocalDateTime timestamp;

    private Map<Pair<Long, String>, SchemaInfoDRO> schemas;

    private Map<Pair<Long, String>, TableInfoDRO> tables;

    @Override
    public void beforeStep(@NonNull StepExecution stepExecution) {
        schemas = schemaInfoService.findAll().stream()
                .collect(Collectors.toMap(si -> new Pair<>(si.infoSourceId(), si.name()), Function.identity()));
        tables = tableInfoService.findAll().stream()
                .collect(Collectors.toMap(ti -> new Pair<>(ti.schemaInfoId(), ti.name()), Function.identity()));
    }

    @Override
    public @Nullable ColumnInfoDWO process(@NonNull ColumnRow item) throws Exception {
        SchemaInfoDRO schema = schemas.get(new Pair<>(infoSourceId, item.schemaName()));
        if (schema == null) {
            throw new SchemaNotFoundException(infoSourceId, item.schemaName());
        }
        TableInfoDRO table = tables.get(new Pair<>(schema.id(), item.tableName()));
        if (table == null) {
            throw new TableNotFoundException(schema.id(), item.tableName());
        }
        return columnInfoService
                .findByTableInfoIdAndName(table.id(), item.name())
                .map(dro -> ColumnInfoDWO.update(
                        dro, item.type(), item.nullable(), item.precision(), item.length(), timestamp))
                .orElseGet(() -> new ColumnInfoDWO(
                        null,
                        null,
                        item.name(),
                        table.id(),
                        item.type(),
                        item.nullable(),
                        item.precision(),
                        item.length(),
                        timestamp));
    }
}
