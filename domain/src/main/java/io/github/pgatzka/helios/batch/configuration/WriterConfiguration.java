package io.github.pgatzka.helios.batch.configuration;

import io.github.pgatzka.helios.domain.dwo.ColumnInfoDWO;
import io.github.pgatzka.helios.domain.dwo.SchemaInfoDWO;
import io.github.pgatzka.helios.domain.dwo.TableInfoDWO;
import io.github.pgatzka.helios.domain.service.ColumnInfoService;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.domain.service.TableInfoService;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class WriterConfiguration {

    @Bean
    ItemWriter<SchemaInfoDWO> schemaWriter(SchemaInfoService schemaInfoService) {
        return chunk -> schemaInfoService.upsertAll(chunk.getItems());
    }

    @Bean
    ItemWriter<TableInfoDWO> tableWriter(TableInfoService tableInfoService) {
        return chunk -> tableInfoService.upsertAll(chunk.getItems());
    }

    @Bean
    ItemWriter<ColumnInfoDWO> columnWriter(ColumnInfoService columnInfoService) {
        return chunk -> columnInfoService.upsertAll(chunk.getItems());
    }

}
