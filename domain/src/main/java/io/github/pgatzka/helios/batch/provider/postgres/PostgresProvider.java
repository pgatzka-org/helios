package io.github.pgatzka.helios.batch.provider.postgres;

import io.github.pgatzka.helios.batch.core.InfoSourceProvider;
import io.github.pgatzka.helios.batch.listener.InfoSourceContextListener;
import io.github.pgatzka.helios.batch.row.SchemaRow;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dwo.SchemaDWO;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.batch.core.job.builder.FlowBuilder;
import org.springframework.batch.core.job.flow.Flow;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.ItemReader;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PostgresProvider implements InfoSourceProvider {

    private final JobRepository jobRepository;

    private final ItemReader<SchemaRow> postgresSchemaReader;
    private final ItemProcessor<SchemaRow, SchemaDWO> postgresSchemaProcessor;
    private final ItemWriter<SchemaDWO> postgresSchemaWriter;

    @Override
    public @NonNull String getDriverClassName() {
        return "org.postgresql.Driver";
    }

    @Override
    public Flow buildFlow(FlowBuilder<Flow> builder, InfoSourceDRO infoSource) {
        return builder.next(loadSchemasStep(infoSource)).build();
    }

    private Step loadSchemasStep(InfoSourceDRO infoSource) {
        return new StepBuilder("loadPostgresSchemas-" + infoSource.name(), jobRepository)
                .listener(new InfoSourceContextListener(infoSource))
                .<SchemaRow, SchemaDWO>chunk(500)
                .reader(postgresSchemaReader)
                .processor(postgresSchemaProcessor)
                .writer(postgresSchemaWriter)
                .build();
    }
}
