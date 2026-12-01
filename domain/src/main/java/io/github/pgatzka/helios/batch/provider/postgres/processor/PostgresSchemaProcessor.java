package io.github.pgatzka.helios.batch.provider.postgres.processor;

import io.github.pgatzka.helios.batch.row.SchemaRow;
import io.github.pgatzka.helios.domain.dwo.SchemaInfoDWO;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@StepScope
@RequiredArgsConstructor
public class PostgresSchemaProcessor implements ItemProcessor<SchemaRow, SchemaInfoDWO> {

    private final SchemaInfoService schemaInfoService;

    private @Value("#{stepExecutionContext['infoSourceId']}") long infoSourceId;

    private @Value("#{jobParameters['timestamp']}") LocalDateTime timestamp;

    @Override
    public @Nullable SchemaInfoDWO process(@NonNull SchemaRow item) throws Exception {
        return schemaInfoService
                .findByInfoSourceIdAndName(infoSourceId, item.name())
                .map(dro -> SchemaInfoDWO.update(dro, timestamp))
                .orElseGet(() -> new SchemaInfoDWO(null, null, item.name(), infoSourceId, timestamp));
    }
}
