package io.github.pgatzka.helios.batch.provider.postgres;

import com.zaxxer.hikari.HikariDataSource;
import io.github.pgatzka.helios.DataSourceRegistry;
import io.github.pgatzka.helios.batch.row.SchemaRow;
import io.github.pgatzka.helios.batch.row.mapper.SchemaRowMapper;
import io.github.pgatzka.helios.domain.dwo.SchemaDWO;
import io.github.pgatzka.helios.domain.service.SchemaService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.database.JdbcCursorItemReader;
import org.springframework.batch.infrastructure.item.database.builder.JdbcCursorItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
public class PostgresProviderConfiguration {

    @Bean
    @StepScope
    JdbcCursorItemReader<SchemaRow> postgresSchemaReader(
            @Value("#{stepExecutionContext['infoSourceName']}") String infoSourceName,
            SchemaRowMapper schemaRowMapper,
            @Value("classpath:queries/postgresql/schemas.sql") Resource queryFile,
            DataSourceRegistry dataSourceRegistry)
            throws IOException {
        HikariDataSource dataSource = dataSourceRegistry.get(infoSourceName);
        String query = queryFile.getContentAsString(StandardCharsets.UTF_8);
        return new JdbcCursorItemReaderBuilder<SchemaRow>()
                .name("postgresSchemaReader-" + infoSourceName)
                .sql(query)
                .rowMapper(schemaRowMapper)
                .fetchSize(500)
                .dataSource(dataSource)
                .build();
    }

    @Bean
    ItemWriter<SchemaDWO> postgresSchemaWriter(SchemaService schemaService) {
        return chunk -> schemaService.upsertAll(chunk.getItems());
    }
}
