package io.github.pgatzka.helios.batch.provider.postgres;

import com.zaxxer.hikari.HikariDataSource;
import io.github.pgatzka.helios.DataSourceRegistry;
import io.github.pgatzka.helios.batch.row.ColumnRow;
import io.github.pgatzka.helios.batch.row.SchemaRow;
import io.github.pgatzka.helios.batch.row.TableRow;
import io.github.pgatzka.helios.batch.row.mapper.ColumnRowMapper;
import io.github.pgatzka.helios.batch.row.mapper.SchemaRowMapper;
import io.github.pgatzka.helios.batch.row.mapper.TableRowMapper;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.database.JdbcCursorItemReader;
import org.springframework.batch.infrastructure.item.database.builder.JdbcCursorItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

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
    @StepScope
    JdbcCursorItemReader<TableRow> postgresTableReader(
            @Value("#{stepExecutionContext['infoSourceName']}") String infoSourceName,
            TableRowMapper tableRowMapper,
            @Value("classpath:queries/postgresql/tables.sql") Resource queryFile,
            DataSourceRegistry dataSourceRegistry)
            throws IOException {
        HikariDataSource dataSource = dataSourceRegistry.get(infoSourceName);
        String query = queryFile.getContentAsString(StandardCharsets.UTF_8);
        return new JdbcCursorItemReaderBuilder<TableRow>()
                .name("postgresTableReader-" + infoSourceName)
                .sql(query)
                .rowMapper(tableRowMapper)
                .fetchSize(500)
                .dataSource(dataSource)
                .build();
    }

    @Bean
    @StepScope
    JdbcCursorItemReader<ColumnRow> postgresColumnReader(
            @Value("#{stepExecutionContext['infoSourceName']}") String infoSourceName,
            ColumnRowMapper columnRowMapper,
            @Value("classpath:queries/postgresql/columns.sql") Resource queryFile,
            DataSourceRegistry dataSourceRegistry)
            throws IOException {
        HikariDataSource dataSource = dataSourceRegistry.get(infoSourceName);
        String query = queryFile.getContentAsString(StandardCharsets.UTF_8);
        return new JdbcCursorItemReaderBuilder<ColumnRow>()
                .name("postgresColumnReader-" + infoSourceName)
                .sql(query)
                .rowMapper(columnRowMapper)
                .fetchSize(500)
                .dataSource(dataSource)
                .build();
    }


}
