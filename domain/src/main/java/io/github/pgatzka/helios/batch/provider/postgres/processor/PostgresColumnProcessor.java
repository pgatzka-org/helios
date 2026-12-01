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
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.listener.StepExecutionListener;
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

    @Override
    public @Nullable ColumnInfoDWO process(@NonNull ColumnRow item) throws Exception {
        SchemaInfoDRO schema = schemaInfoService
                .findByInfoSourceIdAndName(infoSourceId, item.schemaName())
                .orElseThrow(() -> new SchemaNotFoundException(infoSourceId, item.schemaName()));
        TableInfoDRO table = tableInfoService
                .findBySchemaInfoIdAndName(schema.id(), item.tableName())
                .orElseThrow(() -> new TableNotFoundException(schema.id(), item.tableName()));
        return columnInfoService
                .findByTableInfoIdAndName(schema.id(), item.name())
                .map(dro -> ColumnInfoDWO.update(dro, item.type(), item.nullable(), item.precision(), item.length()))
                .orElseGet(() -> new ColumnInfoDWO(
                        null,
                        null,
                        item.name(),
                        table.id(),
                        item.type(),
                        item.nullable(),
                        item.precision(),
                        item.length()));
    }
}
