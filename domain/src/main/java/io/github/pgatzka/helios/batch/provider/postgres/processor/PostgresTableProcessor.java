package io.github.pgatzka.helios.batch.provider.postgres.processor;

import io.github.pgatzka.helios.batch.row.TableRow;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dwo.TableInfoDWO;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.domain.service.TableInfoService;
import io.github.pgatzka.helios.exception.SchemaNotFoundException;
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
public class PostgresTableProcessor implements ItemProcessor<TableRow, TableInfoDWO>, StepExecutionListener {

    private final SchemaInfoService schemaInfoService;

    private final TableInfoService tableInfoService;

    private @Value("#{stepExecutionContext['infoSourceId']}") long infoSourceId;

    @Override
    public @Nullable TableInfoDWO process(@NonNull TableRow item) throws Exception {
        SchemaInfoDRO schema = schemaInfoService
                .findByInfoSourceIdAndName(infoSourceId, item.schemaName())
                .orElseThrow(() -> new SchemaNotFoundException(infoSourceId, item.schemaName()));
        return tableInfoService
                .findBySchemaInfoIdAndName(schema.id(), item.name())
                .map(TableInfoDWO::update)
                .orElseGet(() -> new TableInfoDWO(null, null, item.name(), schema.id()));
    }
}
