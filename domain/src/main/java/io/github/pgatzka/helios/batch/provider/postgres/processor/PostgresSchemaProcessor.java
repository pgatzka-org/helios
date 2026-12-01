package io.github.pgatzka.helios.batch.provider.postgres.processor;

import io.github.pgatzka.helios.batch.row.SchemaRow;
import io.github.pgatzka.helios.domain.dwo.SchemaInfoDWO;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.listener.StepExecutionListener;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@StepScope
@RequiredArgsConstructor
public class PostgresSchemaProcessor implements ItemProcessor<SchemaRow, SchemaInfoDWO>, StepExecutionListener {

    private final SchemaInfoService schemaInfoService;

    private @Value("#{stepExecutionContext['infoSourceId']}") long infoSourceId;

    @Override
    public @Nullable SchemaInfoDWO process(@NonNull SchemaRow item) throws Exception {
        return schemaInfoService
                .findByInfoSourceIdAndName(infoSourceId, item.name())
                .map(SchemaInfoDWO::update)
                .orElseGet(() -> new SchemaInfoDWO(null, null, item.name(), infoSourceId));
    }
}
