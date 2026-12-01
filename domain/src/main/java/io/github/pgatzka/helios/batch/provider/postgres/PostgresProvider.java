package io.github.pgatzka.helios.batch.provider.postgres;

import io.github.pgatzka.helios.batch.core.InfoSourceProvider;
import io.github.pgatzka.helios.batch.listener.InfoSourceContextListener;
import io.github.pgatzka.helios.batch.row.ColumnRow;
import io.github.pgatzka.helios.batch.row.SchemaRow;
import io.github.pgatzka.helios.batch.row.TableRow;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dwo.ColumnInfoDWO;
import io.github.pgatzka.helios.domain.dwo.SchemaInfoDWO;
import io.github.pgatzka.helios.domain.dwo.TableInfoDWO;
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

    private final ItemReader<TableRow> postgresTableReader;

    private final ItemReader<ColumnRow> postgresColumnReader;

    private final ItemProcessor<SchemaRow, SchemaInfoDWO> postgresSchemaProcessor;

    private final ItemProcessor<TableRow, TableInfoDWO> postgresTableProcessor;

    private final ItemProcessor<ColumnRow, ColumnInfoDWO> postgresColumnProcessor;

    private final ItemWriter<SchemaInfoDWO> schemaWriter;

    private final ItemWriter<TableInfoDWO> tableWriter;

    private final ItemWriter<ColumnInfoDWO> columnWriter;

    @Override
    public @NonNull String getDriverClassName() {
        return "org.postgresql.Driver";
    }

    @Override
    public Flow buildFlow(FlowBuilder<Flow> builder, InfoSourceDRO infoSource) {
        return builder
                .next(loadSchemasStep(infoSource))
                .next(loadTablesStep(infoSource))
                .next(loadColumnsStep(infoSource))
                .build();
    }

    private Step loadSchemasStep(InfoSourceDRO infoSource) {
        return new StepBuilder("loadPostgresSchemas-" + infoSource.name(), jobRepository)
                .listener(new InfoSourceContextListener(infoSource))
                .<SchemaRow, SchemaInfoDWO>chunk(500)
                .reader(postgresSchemaReader)
                .processor(postgresSchemaProcessor)
                .writer(schemaWriter)
                .build();
    }

    private Step loadTablesStep(InfoSourceDRO infoSource) {
        return new StepBuilder("loadPostgresTables-" + infoSource.name(), jobRepository)
                .listener(new InfoSourceContextListener(infoSource))
                .<TableRow, TableInfoDWO>chunk(500)
                .reader(postgresTableReader)
                .processor(postgresTableProcessor)
                .writer(tableWriter)
                .build();
    }

    private Step loadColumnsStep(InfoSourceDRO infoSource) {
        return new StepBuilder("loadPostgresColumns-" + infoSource.name(), jobRepository)
                .listener(new InfoSourceContextListener(infoSource))
                .<ColumnRow, ColumnInfoDWO>chunk(500)
                .reader(postgresColumnReader)
                .processor(postgresColumnProcessor)
                .writer(columnWriter)
                .build();
    }

}
