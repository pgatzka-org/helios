package io.github.pgatzka.helios.batch.provider.postgres;

import io.github.pgatzka.helios.batch.row.SchemaRow;
import io.github.pgatzka.helios.domain.dwo.SchemaDWO;
import io.github.pgatzka.helios.domain.service.SchemaService;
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
public class PostgresSchemaProcessor implements ItemProcessor<SchemaRow, SchemaDWO>, StepExecutionListener {

    private final SchemaService schemaService;

    private @Value("#{stepExecutionContext['infoSourceId']}") long infoSourceId;

    @Override
    public @Nullable SchemaDWO process(@NonNull SchemaRow item) throws Exception {
        return schemaService
                .findByNameAndInfoSourceId(item.name(), infoSourceId)
                .map(SchemaDWO::update)
                .orElseGet(() -> new SchemaDWO(null, null, item.name(), infoSourceId));
    }
}
